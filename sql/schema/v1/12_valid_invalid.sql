-- =====================================================================
-- 12_valid_invalid.sql — tabelas valid e invalid (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que são: quem está perto de uma ocorrência confirma que ela existe
-- (valid) ou diz que não existe (invalid). Vão juntas porque partilham
-- uma regra (decisão I da PEDDA-73):
--     o mesmo utilizador NÃO pode estar nas duas para a mesma ocorrência.
-- Para "mudar de ideias", a procedure apaga de uma e insere na outra.
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     valid:   id (PK), incident_id (FK), user_id (FK)
--     invalid: id (PK), incident_id (FK), user_id (FK)
-- id próprio (diagrama) + UNIQUE no par: cada um valida/invalida a mesma
-- ocorrência só 1 vez.
-- (A tabela "interaction" do diagrama, com as mesmas colunas, ainda não
-- tem significado decidido — decisão C da PEDDA-73 — e fica fora daqui.)
--
-- Fora da BD (procedures/servidor): estar dentro do raio da categoria;
-- quem pode validar; limite de invalidações (PEDDA-22).
--
-- Cascatas: apagar a ocorrência ou o utilizador apaga as suas linhas.
--
-- Depende de: incident (07), users (03).
--
-- Resultado esperado: a última consulta mostra "12_valid_invalid: tudo OK".
-- Se uma validação falhar, o script para com "Vn FALHOU: ..." e nada
-- do que a validação fez fica na BD (o bloco DO é desfeito inteiro).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema: tudo o que este script cria/usa fica no schema dev
-- ---------------------------------------------------------------------
-- (criado pelo 00_schema_dev.sql; correr esse primeiro)
SET search_path TO dev;


-- ---------------------------------------------------------------------
-- 1. Criar as tabelas (iguais na forma)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS valid (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    user_id     integer NOT NULL REFERENCES users (id)   ON DELETE CASCADE,
    CONSTRAINT uq_valid UNIQUE (incident_id, user_id)
);

CREATE TABLE IF NOT EXISTS invalid (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    user_id     integer NOT NULL REFERENCES users (id)   ON DELETE CASCADE,
    CONSTRAINT uq_invalid UNIQUE (incident_id, user_id)
);

-- O UNIQUE serve "quem validou esta ocorrência" (e as contagens do
-- feed). Para "o que é que eu validei":
CREATE INDEX IF NOT EXISTS ix_valid_user   ON valid   (user_id);
CREATE INDEX IF NOT EXISTS ix_invalid_user ON invalid (user_id);


-- ---------------------------------------------------------------------
-- 1b. Regra: não estar nas duas (decisão I)
-- ---------------------------------------------------------------------
-- Uma só função para as duas tabelas: vê em que tabela está a inserir
-- (TG_TABLE_NAME) e procura o mesmo par na OUTRA.
CREATE OR REPLACE FUNCTION fn_valid_exclusive()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_exists boolean;
BEGIN
    IF TG_TABLE_NAME = 'valid' THEN
        SELECT EXISTS (SELECT 1 FROM invalid
                        WHERE incident_id = NEW.incident_id
                          AND user_id     = NEW.user_id) INTO v_exists;
    ELSE
        SELECT EXISTS (SELECT 1 FROM valid
                        WHERE incident_id = NEW.incident_id
                          AND user_id     = NEW.user_id) INTO v_exists;
    END IF;

    IF v_exists THEN
        RAISE EXCEPTION 'O utilizador % já tem a posição contrária na ocorrência % (tem de a retirar primeiro)',
            NEW.user_id, NEW.incident_id
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS tg_valid_exclusive ON valid;
CREATE TRIGGER tg_valid_exclusive
    BEFORE INSERT OR UPDATE ON valid
    FOR EACH ROW EXECUTE FUNCTION fn_valid_exclusive();

DROP TRIGGER IF EXISTS tg_invalid_exclusive ON invalid;
CREATE TRIGGER tg_invalid_exclusive
    BEFORE INSERT OR UPDATE ON invalid
    FOR EACH ROW EXECUTE FUNCTION fn_valid_exclusive();


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 3 cidadãos "TESTE_…" (autor, Ana, Rui) e 1 ocorrência
-- "TESTE_…". As linhas desaparecem com eles (cascata).
DO $$
DECLARE
    v_reportada integer;
    v_cidadao   integer;
    v_autor     integer;
    v_ana       integer;
    v_rui       integer;
    v_inc       integer;
    n           integer;
BEGIN
    -- Limpeza inicial
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';
    DELETE FROM users   WHERE name  LIKE 'TESTE\_%';

    -- Preparar
    SELECT id INTO v_reportada FROM state WHERE state = 'REPORTADA';
    SELECT id INTO v_cidadao   FROM roles  WHERE role  = 'CIDADAO';
    IF v_reportada IS NULL OR v_cidadao IS NULL THEN
        RAISE EXCEPTION 'V0 FALHOU: faltam estados ou roles — correr primeiro 01 a 07';
    END IF;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Autor', 'autor@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_autor;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Ana', 'ana@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_ana;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Rui', 'rui@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_rui;
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Ocorrencia', -8.444, 40.574, v_reportada, v_autor) RETURNING id INTO v_inc;
    RAISE NOTICE 'V0 OK: dados de apoio criados (ocorrência %; Ana %, Rui %)', v_inc, v_ana, v_rui;

    -- V1: a Ana valida, o Rui invalida — os dois aceites
    INSERT INTO valid   (incident_id, user_id) VALUES (v_inc, v_ana);
    INSERT INTO invalid (incident_id, user_id) VALUES (v_inc, v_rui);
    RAISE NOTICE 'V1 OK: validação e invalidação de pessoas diferentes aceites';

    -- V2: a Ana validar outra vez é recusado (UNIQUE)
    BEGIN
        INSERT INTO valid (incident_id, user_id) VALUES (v_inc, v_ana);
        RAISE EXCEPTION 'V2 FALHOU: aceitou validar 2x';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V2 OK: validar 2x recusado';
    END;

    -- V3: o Rui invalidar outra vez é recusado (UNIQUE)
    BEGIN
        INSERT INTO invalid (incident_id, user_id) VALUES (v_inc, v_rui);
        RAISE EXCEPTION 'V3 FALHOU: aceitou invalidar 2x';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V3 OK: invalidar 2x recusado';
    END;

    -- V4: a Ana (que validou) invalidar é recusado (trigger, decisão I)
    BEGIN
        INSERT INTO invalid (incident_id, user_id) VALUES (v_inc, v_ana);
        RAISE EXCEPTION 'V4 FALHOU: aceitou validar e invalidar a mesma ocorrência';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V4 OK: quem validou não pode invalidar';
    END;

    -- V5: o Rui (que invalidou) validar é recusado (trigger, decisão I)
    BEGIN
        INSERT INTO valid (incident_id, user_id) VALUES (v_inc, v_rui);
        RAISE EXCEPTION 'V5 FALHOU: aceitou invalidar e validar a mesma ocorrência';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V5 OK: quem invalidou não pode validar';
    END;

    -- V6: mudar de ideias (retirar a validação e depois invalidar) é aceite
    DELETE FROM valid WHERE incident_id = v_inc AND user_id = v_ana;
    INSERT INTO invalid (incident_id, user_id) VALUES (v_inc, v_ana);
    SELECT count(*) INTO n FROM invalid WHERE incident_id = v_inc;
    IF n <> 2 THEN
        RAISE EXCEPTION 'V6 FALHOU: esperava 2 invalidações, há %', n;
    END IF;
    RAISE NOTICE 'V6 OK: retirar a validação e invalidar aceite';

    -- V7: campos obrigatórios (NOT NULL)
    BEGIN
        INSERT INTO valid (incident_id, user_id) VALUES (NULL, v_autor);
        RAISE EXCEPTION 'V7 FALHOU: aceitou incident_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V7 OK: incident_id NULL recusado';
    END;
    BEGIN
        INSERT INTO invalid (incident_id, user_id) VALUES (v_inc, NULL);
        RAISE EXCEPTION 'V7 FALHOU: aceitou user_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V7 OK: user_id NULL recusado';
    END;

    -- V8: ocorrência ou utilizador que não existe é recusado (chave estrangeira)
    BEGIN
        INSERT INTO valid (incident_id, user_id) VALUES (-1, v_autor);
        RAISE EXCEPTION 'V8 FALHOU: aceitou incident_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V8 OK: incident_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO invalid (incident_id, user_id) VALUES (v_inc, -1);
        RAISE EXCEPTION 'V8 FALHOU: aceitou user_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V8 OK: user_id inexistente recusado';
    END;

    -- V9: apagar o utilizador apaga as suas invalidações (cascata)
    DELETE FROM users WHERE id = v_rui;
    SELECT count(*) INTO n FROM invalid WHERE user_id = v_rui;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V9 FALHOU: ficaram % invalidações de um utilizador apagado', n;
    END IF;
    RAISE NOTICE 'V9 OK: apagar o utilizador apagou as suas invalidações';

    -- V10: apagar a ocorrência apaga as suas validações/invalidações (cascata)
    INSERT INTO valid (incident_id, user_id) VALUES (v_inc, v_autor);
    DELETE FROM incident WHERE id = v_inc;
    SELECT (SELECT count(*) FROM valid   WHERE incident_id = v_inc)
         + (SELECT count(*) FROM invalid WHERE incident_id = v_inc) INTO n;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V10 FALHOU: ficaram % linhas de uma ocorrência apagada', n;
    END IF;
    RAISE NOTICE 'V10 OK: apagar a ocorrência apagou as suas validações/invalidações';

    -- Limpeza final
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';
    DELETE FROM users   WHERE name  LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '12_valid_invalid: tudo OK' AS resultado,
       (SELECT count(*) FROM valid)                               AS validacoes,
       (SELECT count(*) FROM invalid)                             AS invalidacoes,
       (SELECT count(*) FROM incident WHERE title LIKE 'TESTE\_%')
     + (SELECT count(*) FROM users   WHERE name  LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
