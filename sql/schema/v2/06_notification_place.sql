-- =====================================================================
-- v2/06_notification_place.sql — tabela notification_place (diagrama de BD; PEDDA-18)
-- =====================================================================
-- VERSÃO 2 — só para VALIDAR depois do v2/01 e v2/02: as tabelas já
-- existem (v1 + migração), por isso o CREATE TABLE IF NOT EXISTS não faz
-- nada; o que conta são os testes, agora com códigos DICOFRE em texto.
-- O CREATE fica aqui para mostrar como a tabela está na versão 2.
--
-- O que é: as áreas de alerta do cidadão — as freguesias que ele segue.
-- Quando aparece uma ocorrência numa dessas freguesias, recebe alerta
-- (Figma V2: alertas por áreas seguidas, escolhidas em cascata
-- distrito → concelho → freguesia; guardam-se sempre freguesias).
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51,
-- confirmado 30/11):
--     notification_place: id (PK), user_id (FK), freguesia (FK)
-- ATENÇÃO: a coluna chama-se "freguesia" (sem _id), tal como no
-- diagrama — mas guarda o ID da freguesia.
-- id próprio (diagrama) + UNIQUE no par, para não seguir a mesma
-- freguesia 2x.
--
-- Cascatas: apagar o utilizador apaga as suas áreas; freguesias não se
-- apagam (sem cascata; ver 06).
--
-- Depende de: users (03), freguesia (06).
--
-- Resultado esperado: a última consulta mostra "v2/06_notification_place: tudo OK".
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
CREATE TABLE IF NOT EXISTS notification_place (
    id        integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id   integer NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    freguesia varchar(6) NOT NULL REFERENCES freguesia (id),   -- id da freguesia (nome do diagrama)
    CONSTRAINT uq_notification_place UNIQUE (user_id, freguesia)
);

-- O UNIQUE serve "freguesias que eu sigo". Para os alertas ("quem
-- segue esta freguesia?") é preciso o índice pela freguesia.
CREATE INDEX IF NOT EXISTS ix_notification_place_freguesia
    ON notification_place (freguesia);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 2 cidadãos "TESTE_…" e 2 freguesias de teste
-- (999901/999902). Limpeza: users (leva as áreas) → freguesia →
-- concelho → distrito.
DO $$
DECLARE
    v_cidadao integer;
    v_ana     integer;
    v_rui     integer;
    n         integer;
BEGIN
    DELETE FROM users     WHERE name LIKE 'TESTE\_%';
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';

    SELECT id INTO v_cidadao FROM roles WHERE role = 'CIDADAO';
    IF v_cidadao IS NULL THEN
        RAISE EXCEPTION 'V0 FALHOU: faltam roles — correr primeiro 01 a 06';
    END IF;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Ana', 'ana@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_ana;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Rui', 'rui@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_rui;
    -- códigos DICOFRE de teste (não existem em Portugal); o pai é calculado
    INSERT INTO distrito  (id, name) VALUES ('99',   'TESTE_Distrito');
    INSERT INTO concelho  (id, name) VALUES ('9999', 'TESTE_Concelho');
    INSERT INTO freguesia (id, name) VALUES ('999901', 'TESTE_Freguesia1'),
                                            ('999902', 'TESTE_Freguesia2');
    RAISE NOTICE 'V0 OK: dados de apoio criados (Ana %, Rui %; freguesias 999901, 999902)', v_ana, v_rui;

    -- V1: seguir uma freguesia é aceite
    INSERT INTO notification_place (user_id, freguesia) VALUES (v_ana, '999901');
    RAISE NOTICE 'V1 OK: área de alerta criada';

    -- V2: várias freguesias por pessoa e várias pessoas por freguesia
    INSERT INTO notification_place (user_id, freguesia) VALUES (v_ana, '999902');
    INSERT INTO notification_place (user_id, freguesia) VALUES (v_rui, '999901');
    SELECT count(*) INTO n FROM notification_place WHERE freguesia = '999901';
    IF n <> 2 THEN
        RAISE EXCEPTION 'V2 FALHOU: esperava 2 pessoas a seguir a freguesia 999901, há %', n;
    END IF;
    RAISE NOTICE 'V2 OK: várias freguesias por pessoa e várias pessoas por freguesia';

    -- V3: seguir a mesma freguesia 2x é recusado (UNIQUE)
    BEGIN
        INSERT INTO notification_place (user_id, freguesia) VALUES (v_ana, '999901');
        RAISE EXCEPTION 'V3 FALHOU: aceitou seguir a mesma freguesia 2x';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V3 OK: freguesia repetida recusada';
    END;

    -- V4: campos obrigatórios (NOT NULL)
    BEGIN
        INSERT INTO notification_place (user_id, freguesia) VALUES (NULL, '999901');
        RAISE EXCEPTION 'V4 FALHOU: aceitou user_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: user_id NULL recusado';
    END;
    BEGIN
        INSERT INTO notification_place (user_id, freguesia) VALUES (v_ana, NULL);
        RAISE EXCEPTION 'V4 FALHOU: aceitou freguesia NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: freguesia NULL recusada';
    END;

    -- V5: utilizador ou freguesia que não existe é recusado (chave estrangeira)
    BEGIN
        INSERT INTO notification_place (user_id, freguesia) VALUES (-1, '999901');
        RAISE EXCEPTION 'V5 FALHOU: aceitou user_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: user_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO notification_place (user_id, freguesia) VALUES (v_ana, '999999');
        RAISE EXCEPTION 'V5 FALHOU: aceitou freguesia inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: freguesia inexistente recusada';
    END;

    -- V6: apagar o utilizador apaga as suas áreas (cascata)
    DELETE FROM users WHERE id = v_ana;
    SELECT count(*) INTO n FROM notification_place WHERE user_id = v_ana;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V6 FALHOU: ficaram % áreas de um utilizador apagado', n;
    END IF;
    RAISE NOTICE 'V6 OK: apagar o utilizador apagou as suas áreas';

    -- Limpeza final
    DELETE FROM users     WHERE name LIKE 'TESTE\_%';
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT 'v2/06_notification_place: tudo OK' AS resultado,
       (SELECT count(*) FROM notification_place)                    AS areas_alerta,
       (SELECT count(*) FROM users     WHERE name LIKE 'TESTE\_%')
     + (SELECT count(*) FROM freguesia WHERE name LIKE 'TESTE\_%')  AS restos_de_teste;  -- tem de ser 0
