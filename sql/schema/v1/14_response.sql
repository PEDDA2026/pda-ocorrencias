-- =====================================================================
-- 14_response.sql — tabelas response e response_foto (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que são:
--   - response: uma resposta escrita sobre uma ocorrência, dada pela
--     entidade ou pelo técnico, com texto e data;
--   - response_foto: as fotos dessa resposta — só a REFERÊNCIA ao
--     ficheiro, nunca a imagem (PEDDA-71), como em incident_foto.
-- Vão juntas porque response_foto só existe com response.
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51,
-- confirmado 30/11):
--     response:      id (PK), incident_id (FK), user_id (FK), description, date
--     response_foto: id (PK), response_id (FK), foto
-- Relações: incident 1 — 0..N response; users 1 — 0..N response;
--           response 1 — 0..N response_foto.
--
-- Decisões F e G (PEDDA-73, 30/11): há um só termo, "resposta" (não
-- existe relatório à parte); as respostas são ILIMITADAS e responder
-- NÃO muda o estado da ocorrência (quem fecha é a entidade, pela
-- máquina de estados). Por isso não há coluna de resolução.
-- Fora da BD (regras do servidor, PEDDA-23/88): só a entidade
-- responsável e o técnico atribuído respondem, e no máximo 6 fotos por
-- resposta. Aqui não há regra de papel nem limite de fotos.
--
-- Cascatas:
--   - apagar a ocorrência apaga as suas respostas, e estas as suas fotos;
--   - apagar um utilizador com respostas é RECUSADO (contas marcam-se
--     is_deleted; a resposta não pode perder o autor).
-- Os FICHEIROS das fotos no disco são apagados pelo servidor, não pela BD.
--
-- Depende de: incident (07), users (03).
--
-- Resultado esperado: a última consulta mostra "14_response: tudo OK".
-- Se uma validação falhar, o script para com "Vn FALHOU: ..." e nada
-- do que a validação fez fica na BD (o bloco DO é desfeito inteiro).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema: tudo o que este script cria/usa fica no schema dev
-- ---------------------------------------------------------------------
SET search_path TO dev;


-- ---------------------------------------------------------------------
-- 1. Criar as tabelas
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS response (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    user_id     integer NOT NULL REFERENCES users (id),       -- autor; sem cascata
    description text NOT NULL
                    CHECK (btrim(description) <> ''),          -- resposta sem texto não serve
    date        timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ix_response_incident ON response (incident_id, date);  -- respostas da ocorrência, por ordem
CREATE INDEX IF NOT EXISTS ix_response_user     ON response (user_id);

CREATE TABLE IF NOT EXISTS response_foto (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    response_id integer NOT NULL REFERENCES response (id) ON DELETE CASCADE,
    foto        varchar(500) NOT NULL UNIQUE                  -- caminho do ficheiro
                    CHECK (btrim(foto) <> '')
);

CREATE INDEX IF NOT EXISTS ix_response_foto_response ON response_foto (response_id);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 1 entidade, 1 cidadão, 1 técnico e 1 ocorrência
-- "TESTE_…"; fotos com caminho "TESTE_…". Respostas e fotos desaparecem
-- com a ocorrência (cascata). Limpeza: incident → users → entity.
DO $$
DECLARE
    v_reportada integer;
    v_cidadao   integer;
    v_tecnico   integer;
    v_entity    integer;
    v_autor     integer;
    v_tec       integer;
    v_inc       integer;
    r           response%ROWTYPE;
    n           integer;
BEGIN
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';
    DELETE FROM users    WHERE name  LIKE 'TESTE\_%';
    DELETE FROM entity   WHERE name  LIKE 'TESTE\_%';

    SELECT id INTO v_reportada FROM state WHERE state = 'REPORTADA';
    SELECT id INTO v_cidadao   FROM roles WHERE role  = 'CIDADAO';
    SELECT id INTO v_tecnico   FROM roles WHERE role  = 'TECNICO';
    IF v_reportada IS NULL OR v_cidadao IS NULL OR v_tecnico IS NULL THEN
        RAISE EXCEPTION 'V0 FALHOU: faltam estados ou roles — correr primeiro 01 a 07';
    END IF;
    INSERT INTO entity (name) VALUES ('TESTE_Entidade') RETURNING id INTO v_entity;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Autor', 'autor@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_autor;
    INSERT INTO users (name, email, password, role_id, entity_id)
    VALUES ('TESTE_Tecnico', 'tecnico@teste.invalid', 'hash', v_tecnico, v_entity) RETURNING id INTO v_tec;
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Ocorrencia', -8.444, 40.574, v_reportada, v_autor) RETURNING id INTO v_inc;
    RAISE NOTICE 'V0 OK: dados de apoio criados (ocorrência %, técnico %)', v_inc, v_tec;

    -- V1: resposta válida é aceite, com id e data automáticos
    INSERT INTO response (incident_id, user_id, description)
    VALUES (v_inc, v_tec, 'TESTE_ buraco tapado')
    RETURNING * INTO r;
    IF r.id IS NULL OR r.date IS NULL THEN
        RAISE EXCEPTION 'V1 FALHOU: valores por omissão errados (%)', r;
    END IF;
    RAISE NOTICE 'V1 OK: resposta válida aceite (id %)', r.id;

    -- V2: várias respostas na mesma ocorrência são aceites
    INSERT INTO response (incident_id, user_id, description) VALUES (v_inc, v_tec, 'TESTE_ 2.ª visita');
    RAISE NOTICE 'V2 OK: 2.ª resposta na mesma ocorrência aceite';

    -- V3: resposta só com espaços é recusada (CHECK) e sem texto (NOT NULL)
    BEGIN
        INSERT INTO response (incident_id, user_id, description) VALUES (v_inc, v_tec, '   ');
        RAISE EXCEPTION 'V3 FALHOU: aceitou description vazia';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V3 OK: description vazia recusada';
    END;
    BEGIN
        INSERT INTO response (incident_id, user_id, description) VALUES (v_inc, v_tec, NULL);
        RAISE EXCEPTION 'V3 FALHOU: aceitou description NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V3 OK: description NULL recusada';
    END;

    -- V4: ocorrência ou autor que não existe é recusado (chave estrangeira)
    BEGIN
        INSERT INTO response (incident_id, user_id, description) VALUES (-1, v_tec, 'x');
        RAISE EXCEPTION 'V4 FALHOU: aceitou incident_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V4 OK: incident_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO response (incident_id, user_id, description) VALUES (v_inc, -1, 'x');
        RAISE EXCEPTION 'V4 FALHOU: aceitou user_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V4 OK: user_id inexistente recusado';
    END;

    -- V5: foto da resposta é aceite; foto repetida, vazia ou de resposta inexistente é recusada
    INSERT INTO response_foto (response_id, foto) VALUES (r.id, 'TESTE_fotos/resp1.jpg');
    RAISE NOTICE 'V5 OK: foto da resposta aceite';
    BEGIN
        INSERT INTO response_foto (response_id, foto) VALUES (r.id, 'TESTE_fotos/resp1.jpg');
        RAISE EXCEPTION 'V5 FALHOU: aceitou foto repetida';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V5 OK: foto repetida recusada';
    END;
    BEGIN
        INSERT INTO response_foto (response_id, foto) VALUES (r.id, ' ');
        RAISE EXCEPTION 'V5 FALHOU: aceitou foto vazia';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V5 OK: foto vazia recusada';
    END;
    BEGIN
        INSERT INTO response_foto (response_id, foto) VALUES (-1, 'TESTE_fotos/orfa.jpg');
        RAISE EXCEPTION 'V5 FALHOU: aceitou response_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: response_id inexistente recusado';
    END;

    -- V6: apagar o autor de uma resposta é recusado (sem cascata)
    BEGIN
        DELETE FROM users WHERE id = v_tec;
        RAISE EXCEPTION 'V6 FALHOU: deixou apagar o autor de uma resposta';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V6 OK: apagar o autor de uma resposta recusado';
    END;

    -- V7: o id não pode ser escrito à mão
    BEGIN
        INSERT INTO response (id, incident_id, user_id, description) VALUES (999, v_inc, v_tec, 'x');
        RAISE EXCEPTION 'V7 FALHOU: aceitou id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V7 OK: id escrito à mão recusado';
    END;

    -- V8: apagar a ocorrência apaga as respostas e as fotos delas (cascata)
    DELETE FROM incident WHERE id = v_inc;
    SELECT (SELECT count(*) FROM response      WHERE incident_id = v_inc)
         + (SELECT count(*) FROM response_foto WHERE response_id = r.id) INTO n;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V8 FALHOU: ficaram % respostas/fotos de uma ocorrência apagada', n;
    END IF;
    RAISE NOTICE 'V8 OK: apagar a ocorrência apagou respostas e fotos';

    -- Limpeza final, pela ordem das chaves estrangeiras
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';
    DELETE FROM users    WHERE name  LIKE 'TESTE\_%';
    DELETE FROM entity   WHERE name  LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '14_response: tudo OK' AS resultado,
       (SELECT count(*) FROM response)                                 AS respostas,
       (SELECT count(*) FROM response_foto)                            AS fotos,
       (SELECT count(*) FROM response_foto WHERE foto  LIKE 'TESTE\_%')
     + (SELECT count(*) FROM incident      WHERE title LIKE 'TESTE\_%')
     + (SELECT count(*) FROM users         WHERE name  LIKE 'TESTE\_%')
     + (SELECT count(*) FROM entity        WHERE name  LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
