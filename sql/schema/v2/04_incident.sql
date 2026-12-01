-- =====================================================================
-- v2/04_incident.sql — tabela incident (diagrama de BD; PEDDA-18)
-- =====================================================================
-- VERSÃO 2 — só para VALIDAR depois do v2/01 e v2/02: as tabelas já
-- existem (v1 + migração), por isso o CREATE TABLE IF NOT EXISTS não faz
-- nada; o que conta são os testes, agora com códigos DICOFRE em texto.
-- O CREATE fica aqui para mostrar como a tabela está na versão 2.
--
-- O que é: a ocorrência que o cidadão reporta na estrada (título,
-- descrição, local, data), o estado em que está e quem a reportou.
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     incident: id (PK), title, description, x, y, date,
--               state_id (FK), reporter_user_id (FK),
--               freguesia_id (FK), is_hidden
--
-- Localização: x = LONGITUDE, y = LATITUDE (graus, WGS84 — o que o GPS
-- do telemóvel dá). A coluna PostGIS só entra depois da decisão A da
-- PEDDA-73.
-- freguesia_id: opcional (diagrama 0..1) — pode não se saber a
-- freguesia quando a ocorrência é criada.
-- As categorias ficam em incident_category (08); o técnico atribuído
-- fica em assignedTechnician (script próprio, mais à frente).
--
-- Chaves estrangeiras SEM cascata: as contas nunca se apagam (marca-se
-- is_deleted), por isso uma ocorrência nunca perde o autor. Apagar um
-- utilizador, estado ou freguesia com ocorrências é recusado.
--
-- Depende de: state (04), users (03), freguesia (06).
--
-- Resultado esperado: a última consulta mostra "v2/04_incident: tudo OK".
-- Se uma validação falhar, o script para com "Vn FALHOU: ..." e nada
-- do que a validação fez fica na BD (o bloco DO é desfeito inteiro).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema: tudo o que este script cria/usa fica no schema dev
-- ---------------------------------------------------------------------
-- (criado pelo 00_schema_dev.sql; correr esse primeiro)
SET search_path TO dev;


-- ---------------------------------------------------------------------
-- 1. Criar a tabela
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS incident (
    id               integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title            varchar(150) NOT NULL
                         CHECK (btrim(title) <> ''),         -- não pode ser só espaços
    description      text NOT NULL DEFAULT '',
    x                double precision NOT NULL
                         CHECK (x BETWEEN -180 AND 180),      -- longitude
    y                double precision NOT NULL
                         CHECK (y BETWEEN -90 AND 90),        -- latitude
    date             timestamptz NOT NULL DEFAULT now(),      -- quando foi reportada
    state_id         integer NOT NULL REFERENCES state (id),
    reporter_user_id integer NOT NULL REFERENCES users (id), -- quem reportou
    freguesia_id     varchar(6) REFERENCES freguesia (id),   -- opcional (0..1); código DICOFRE
    is_hidden        boolean NOT NULL DEFAULT false           -- ocultada pelo gestor
);

-- Índices nas chaves estrangeiras (o Postgres não os cria sozinho) e na
-- data (o feed ordena por data).
CREATE INDEX IF NOT EXISTS ix_incident_state     ON incident (state_id);
CREATE INDEX IF NOT EXISTS ix_incident_reporter  ON incident (reporter_user_id);
CREATE INDEX IF NOT EXISTS ix_incident_freguesia ON incident (freguesia_id);
CREATE INDEX IF NOT EXISTS ix_incident_date      ON incident (date DESC);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: incident.title, user.name e nomes geográficos a
-- começar por "TESTE_"; freguesia de teste com id 999901.
-- Limpeza pela ordem das chaves estrangeiras (no início e no fim):
-- incident → user → freguesia → concelho → distrito.
DO $$
DECLARE
    v_reportada integer;
    v_cidadao   integer;
    v_autor     integer;
    i           incident%ROWTYPE;
BEGIN
    -- Limpeza inicial (restos de uma execução anterior)
    DELETE FROM incident  WHERE title LIKE 'TESTE\_%';
    DELETE FROM users    WHERE name  LIKE 'TESTE\_%';
    DELETE FROM freguesia WHERE name  LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name  LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name  LIKE 'TESTE\_%';

    -- Preparar: estado, role, autor e uma freguesia de teste
    SELECT id INTO v_reportada FROM state WHERE state = 'REPORTADA';
    SELECT id INTO v_cidadao   FROM roles  WHERE role  = 'CIDADAO';
    IF v_reportada IS NULL OR v_cidadao IS NULL THEN
        RAISE EXCEPTION 'V0 FALHOU: faltam estados ou roles — correr primeiro 01 a 06';
    END IF;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Autor', 'autor@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_autor;
    -- códigos DICOFRE de teste (não existem em Portugal); o pai é calculado
    INSERT INTO distrito  (id, name) VALUES ('99',   'TESTE_Distrito');
    INSERT INTO concelho  (id, name) VALUES ('9999', 'TESTE_Concelho');
    INSERT INTO freguesia (id, name) VALUES ('999901', 'TESTE_Freguesia');
    RAISE NOTICE 'V0 OK: dados de apoio criados (autor %, freguesia 999901)', v_autor;

    -- V1: ocorrência válida (sem freguesia) é aceite, com os valores por omissão
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Buraco', -8.444, 40.574, v_reportada, v_autor)   -- Águeda
    RETURNING * INTO i;
    IF i.id IS NULL OR i.is_hidden OR i.description <> '' OR i.date IS NULL
       OR i.freguesia_id IS NOT NULL THEN
        RAISE EXCEPTION 'V1 FALHOU: valores por omissão errados (%)', i;
    END IF;
    RAISE NOTICE 'V1 OK: ocorrência válida aceite (id %)', i.id;

    -- V2: ocorrência com freguesia é aceite
    INSERT INTO incident (title, x, y, state_id, reporter_user_id, freguesia_id)
    VALUES ('TESTE_ComFreguesia', -8.444, 40.574, v_reportada, v_autor, '999901');
    RAISE NOTICE 'V2 OK: ocorrência com freguesia aceite';

    -- V3: x (longitude) e y (latitude) fora do mundo são recusados (CHECK)
    BEGIN
        INSERT INTO incident (title, x, y, state_id, reporter_user_id)
        VALUES ('TESTE_XMau', -181, 40.5, v_reportada, v_autor);
        RAISE EXCEPTION 'V3 FALHOU: aceitou x = -181';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V3 OK: x = -181 recusado';
    END;
    BEGIN
        INSERT INTO incident (title, x, y, state_id, reporter_user_id)
        VALUES ('TESTE_YMau', -8.4, 91, v_reportada, v_autor);
        RAISE EXCEPTION 'V3 FALHOU: aceitou y = 91';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V3 OK: y = 91 recusado';
    END;

    -- V4: título só com espaços é recusado (CHECK)
    BEGIN
        INSERT INTO incident (title, x, y, state_id, reporter_user_id)
        VALUES ('   ', -8.4, 40.5, v_reportada, v_autor);
        RAISE EXCEPTION 'V4 FALHOU: aceitou título vazio';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V4 OK: título vazio recusado';
    END;

    -- V5: ocultar é aceite
    UPDATE incident SET is_hidden = true WHERE id = i.id;
    RAISE NOTICE 'V5 OK: ocultar aceite';

    -- V6: campos obrigatórios (NOT NULL): title, x, state_id, reporter_user_id
    BEGIN
        INSERT INTO incident (title, x, y, state_id, reporter_user_id)
        VALUES (NULL, -8.4, 40.5, v_reportada, v_autor);
        RAISE EXCEPTION 'V6 FALHOU: aceitou title NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: title NULL recusado';
    END;
    BEGIN
        INSERT INTO incident (title, y, state_id, reporter_user_id)
        VALUES ('TESTE_SemX', 40.5, v_reportada, v_autor);
        RAISE EXCEPTION 'V6 FALHOU: aceitou ocorrência sem x';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: x em falta recusado';
    END;
    BEGIN
        INSERT INTO incident (title, x, y, reporter_user_id)
        VALUES ('TESTE_SemEstado', -8.4, 40.5, v_autor);
        RAISE EXCEPTION 'V6 FALHOU: aceitou ocorrência sem estado';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: estado em falta recusado';
    END;
    BEGIN
        INSERT INTO incident (title, x, y, state_id)
        VALUES ('TESTE_SemAutor', -8.4, 40.5, v_reportada);
        RAISE EXCEPTION 'V6 FALHOU: aceitou ocorrência sem autor';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: autor em falta recusado';
    END;

    -- V7: estado, autor e freguesia que não existem são recusados (chave estrangeira)
    BEGIN
        INSERT INTO incident (title, x, y, state_id, reporter_user_id)
        VALUES ('TESTE_EstadoX', -8.4, 40.5, -1, v_autor);
        RAISE EXCEPTION 'V7 FALHOU: aceitou state_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V7 OK: state_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO incident (title, x, y, state_id, reporter_user_id)
        VALUES ('TESTE_AutorX', -8.4, 40.5, v_reportada, -1);
        RAISE EXCEPTION 'V7 FALHOU: aceitou reporter_user_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V7 OK: reporter_user_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO incident (title, x, y, state_id, reporter_user_id, freguesia_id)
        VALUES ('TESTE_FregX', -8.4, 40.5, v_reportada, v_autor, '999999');
        RAISE EXCEPTION 'V7 FALHOU: aceitou freguesia_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V7 OK: freguesia_id inexistente recusado';
    END;

    -- V8: apagar o autor de uma ocorrência é recusado (sem cascata)
    BEGIN
        DELETE FROM users WHERE id = v_autor;
        RAISE EXCEPTION 'V8 FALHOU: deixou apagar o autor de uma ocorrência';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V8 OK: apagar o autor de uma ocorrência recusado';
    END;

    -- V9: o id não pode ser escrito à mão
    BEGIN
        INSERT INTO incident (id, title, x, y, state_id, reporter_user_id)
        VALUES (999, 'TESTE_Id', -8.4, 40.5, v_reportada, v_autor);
        RAISE EXCEPTION 'V9 FALHOU: aceitou id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V9 OK: id escrito à mão recusado';
    END;

    -- Limpeza final, pela ordem das chaves estrangeiras
    DELETE FROM incident  WHERE title LIKE 'TESTE\_%';
    DELETE FROM users    WHERE name  LIKE 'TESTE\_%';
    DELETE FROM freguesia WHERE name  LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name  LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name  LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT 'v2/04_incident: tudo OK' AS resultado,
       (SELECT count(*) FROM incident)                              AS ocorrencias,
       (SELECT count(*) FROM incident  WHERE title LIKE 'TESTE\_%')
     + (SELECT count(*) FROM users    WHERE name  LIKE 'TESTE\_%')
     + (SELECT count(*) FROM freguesia WHERE name  LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
