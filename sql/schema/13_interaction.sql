-- =====================================================================
-- 13_interaction.sql — tabela interaction (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: o "Relevante" — um upvote. Um utilizador marca uma
-- ocorrência como relevante; cada linha = (ocorrência, utilizador).
-- Cada pessoa marca a mesma ocorrência no máximo 1 vez (UNIQUE no par);
-- tirar o "Relevante" = apagar a linha. O número de "Relevante" de uma
-- ocorrência = count(*) das suas linhas. (Decisão C da PEDDA-73
-- fechada pelo grupo a 30/11: interaction = upvote "Relevante".)
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51,
-- confirmado 30/11):
--     interaction: id (PK), incident_id (FK), user_id (FK)
-- Relações: incident 1 — 0..N interaction; user 1 — 0..N interaction.
--
-- Cascatas: apagar a ocorrência ou o utilizador apaga as suas linhas.
--
-- Depende de: incident (07), users (03).
--
-- Resultado esperado: a última consulta mostra "13_interaction: tudo OK".
-- Se uma validação falhar, o script para com "Vn FALHOU: ..." e nada
-- do que a validação fez fica na BD (o bloco DO é desfeito inteiro).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema: tudo o que este script cria/usa fica no schema dev
-- ---------------------------------------------------------------------
SET search_path TO dev;


-- ---------------------------------------------------------------------
-- 1. Criar a tabela
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS interaction (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    user_id     integer NOT NULL REFERENCES users (id)    ON DELETE CASCADE,
    CONSTRAINT uq_interaction UNIQUE (incident_id, user_id)   -- 1 "Relevante" por pessoa e ocorrência
);

-- Se a tabela já tinha sido criada sem o UNIQUE, acrescentá-lo.
-- (Falha se já houver linhas repetidas: apagar as repetidas primeiro.)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'uq_interaction'
                      AND conrelid = 'interaction'::regclass) THEN
        ALTER TABLE interaction ADD CONSTRAINT uq_interaction UNIQUE (incident_id, user_id);
    END IF;
END $$;

-- O UNIQUE serve "quantos Relevante tem esta ocorrência" (incident_id é
-- a 1.ª coluna). Para "o que é que eu marquei":
DROP INDEX IF EXISTS ix_interaction_incident;   -- da versão antiga; o UNIQUE já o cobre
CREATE INDEX IF NOT EXISTS ix_interaction_user ON interaction (user_id);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 1 cidadão e 1 ocorrência "TESTE_…" (as linhas desta
-- tabela desaparecem com eles, por cascata).
DO $$
DECLARE
    v_reportada integer;
    v_cidadao   integer;
    v_autor     integer;
    v_inc       integer;
    n           integer;
BEGIN
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';
    DELETE FROM users    WHERE name  LIKE 'TESTE\_%';

    SELECT id INTO v_reportada FROM state WHERE state = 'REPORTADA';
    SELECT id INTO v_cidadao   FROM roles WHERE role  = 'CIDADAO';
    IF v_reportada IS NULL OR v_cidadao IS NULL THEN
        RAISE EXCEPTION 'V0 FALHOU: faltam estados ou roles — correr primeiro 01 a 07';
    END IF;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Autor', 'autor@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_autor;
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Ocorrencia', -8.444, 40.574, v_reportada, v_autor) RETURNING id INTO v_inc;
    RAISE NOTICE 'V0 OK: dados de apoio criados (ocorrência %, utilizador %)', v_inc, v_autor;

    -- V1: marcar como "Relevante" é aceite
    INSERT INTO interaction (incident_id, user_id) VALUES (v_inc, v_autor);
    RAISE NOTICE 'V1 OK: Relevante aceite';

    -- V1b: a mesma pessoa marcar 2x a mesma ocorrência é recusado (UNIQUE)
    BEGIN
        INSERT INTO interaction (incident_id, user_id) VALUES (v_inc, v_autor);
        RAISE EXCEPTION 'V1b FALHOU: aceitou Relevante 2x da mesma pessoa';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V1b OK: Relevante repetido recusado';
    END;

    -- V1c: tirar o Relevante (apagar) e voltar a marcar é aceite
    DELETE FROM interaction WHERE incident_id = v_inc AND user_id = v_autor;
    INSERT INTO interaction (incident_id, user_id) VALUES (v_inc, v_autor);
    RAISE NOTICE 'V1c OK: tirar e voltar a marcar Relevante aceite';

    -- V2: campos obrigatórios (NOT NULL)
    BEGIN
        INSERT INTO interaction (incident_id, user_id) VALUES (NULL, v_autor);
        RAISE EXCEPTION 'V2 FALHOU: aceitou incident_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V2 OK: incident_id NULL recusado';
    END;
    BEGIN
        INSERT INTO interaction (incident_id, user_id) VALUES (v_inc, NULL);
        RAISE EXCEPTION 'V2 FALHOU: aceitou user_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V2 OK: user_id NULL recusado';
    END;

    -- V3: ocorrência ou utilizador que não existe é recusado (chave estrangeira)
    BEGIN
        INSERT INTO interaction (incident_id, user_id) VALUES (-1, v_autor);
        RAISE EXCEPTION 'V3 FALHOU: aceitou incident_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V3 OK: incident_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO interaction (incident_id, user_id) VALUES (v_inc, -1);
        RAISE EXCEPTION 'V3 FALHOU: aceitou user_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V3 OK: user_id inexistente recusado';
    END;

    -- V4: o id não pode ser escrito à mão
    BEGIN
        INSERT INTO interaction (id, incident_id, user_id) VALUES (999, v_inc, -1);
        RAISE EXCEPTION 'V4 FALHOU: aceitou id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V4 OK: id escrito à mão recusado';
    END;

    -- V5: apagar a ocorrência apaga as suas interações (cascata)
    DELETE FROM incident WHERE id = v_inc;
    SELECT count(*) INTO n FROM interaction WHERE incident_id = v_inc;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V5 FALHOU: ficaram % interações de uma ocorrência apagada', n;
    END IF;
    RAISE NOTICE 'V5 OK: apagar a ocorrência apagou as suas interações';

    -- Limpeza final
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';
    DELETE FROM users    WHERE name  LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '13_interaction: tudo OK' AS resultado,
       (SELECT count(*) FROM interaction)                          AS interacoes,
       (SELECT count(*) FROM incident WHERE title LIKE 'TESTE\_%')
     + (SELECT count(*) FROM users    WHERE name  LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
