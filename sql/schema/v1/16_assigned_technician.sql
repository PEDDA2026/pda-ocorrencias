-- =====================================================================
-- 16_assigned_technician.sql — tabela assignedTechnician (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: o técnico que a entidade envia para uma ocorrência
-- (PEDDA-23: atribuir técnico). Substitui a coluna tecnico_id que a
-- PEDDA-18 tinha na ocorrência.
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51,
-- confirmado 30/11):
--     assignedTechnician: id (PK), assigned_technician_id (FK), incident_id (FK)
--
-- ATENÇÃO — o diagrama não tem setas nesta tabela. Assumido aqui (pelos
-- nomes das colunas), para levar ao David:
--   - assigned_technician_id → users.id   (o técnico)
--   - incident_id            → incident.id
--   - uma ocorrência pode ter VÁRIOS técnicos (decisão do grupo, 30/11):
--     uma linha por técnico; o mesmo técnico não entra 2x na mesma
--     ocorrência (UNIQUE no par).
--
-- Nome: escrito sem aspas, assignedTechnician funciona em todo o lado;
-- o PostgreSQL guarda-o em minúsculas (assignedtechnician). Não usar
-- aspas ("assignedTechnician"), senão passa a ser obrigatório usá-las
-- sempre (o mesmo problema do "user").
--
-- Regra (trigger): o utilizador atribuído tem de ter o role TECNICO.
-- Fica fora da BD: o técnico ser da entidade competente pela ocorrência
-- (o diagrama não guarda a entidade responsável na ocorrência).
--
-- Cascatas: apagar a ocorrência apaga a atribuição; apagar um técnico
-- com atribuições é RECUSADO (contas marcam-se is_deleted).
--
-- Depende de: incident (07), users (03), roles (01).
--
-- Resultado esperado: a última consulta mostra "16_assigned_technician: tudo OK".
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
CREATE TABLE IF NOT EXISTS assignedTechnician (
    id                     integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    assigned_technician_id integer NOT NULL REFERENCES users (id),       -- o técnico; sem cascata
    incident_id            integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    CONSTRAINT uq_assignedtechnician UNIQUE (incident_id, assigned_technician_id)  -- o mesmo técnico 1x por ocorrência
);

-- Se a tabela já tinha sido criada com a versão antiga (1 técnico por
-- ocorrência), trocar a regra. Pode correr-se 2x.
ALTER TABLE assignedTechnician DROP CONSTRAINT IF EXISTS uq_assignedtechnician_incident;
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                    WHERE conname = 'uq_assignedtechnician'
                      AND conrelid = 'assignedtechnician'::regclass) THEN
        ALTER TABLE assignedTechnician
            ADD CONSTRAINT uq_assignedtechnician UNIQUE (incident_id, assigned_technician_id);
    END IF;
END $$;

-- Para "as minhas ocorrências" do técnico.
CREATE INDEX IF NOT EXISTS ix_assignedtechnician_technician
    ON assignedTechnician (assigned_technician_id);


-- ---------------------------------------------------------------------
-- 1b. Regra: só utilizadores com role TECNICO
-- ---------------------------------------------------------------------
CREATE OR REPLACE FUNCTION fn_assigned_technician_check_role()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_role varchar(30);
BEGIN
    SELECT r.role INTO v_role
      FROM users u JOIN roles r ON r.id = u.role_id
     WHERE u.id = NEW.assigned_technician_id;
    -- utilizador inexistente → v_role fica NULL e quem recusa é a chave estrangeira

    IF v_role IS NOT NULL AND v_role <> 'TECNICO' THEN
        RAISE EXCEPTION 'O utilizador % não é técnico (é %)', NEW.assigned_technician_id, v_role
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS tg_assigned_technician_check_role ON assignedTechnician;
CREATE TRIGGER tg_assigned_technician_check_role
    BEFORE INSERT OR UPDATE OF assigned_technician_id ON assignedTechnician
    FOR EACH ROW EXECUTE FUNCTION fn_assigned_technician_check_role();


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 1 entidade, 1 cidadão, 2 técnicos e 2 ocorrências
-- "TESTE_…". Limpeza: incident (leva as atribuições) → users → entity.
DO $$
DECLARE
    v_reportada integer;
    v_cidadao   integer;
    v_tecnico   integer;
    v_entity    integer;
    v_autor     integer;
    v_tec1      integer;
    v_tec2      integer;
    v_inc1      integer;
    v_inc2      integer;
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
    VALUES ('TESTE_Tec1', 'tec1@teste.invalid', 'hash', v_tecnico, v_entity) RETURNING id INTO v_tec1;
    INSERT INTO users (name, email, password, role_id, entity_id)
    VALUES ('TESTE_Tec2', 'tec2@teste.invalid', 'hash', v_tecnico, v_entity) RETURNING id INTO v_tec2;
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Inc1', -8.444, 40.574, v_reportada, v_autor) RETURNING id INTO v_inc1;
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Inc2', -8.444, 40.574, v_reportada, v_autor) RETURNING id INTO v_inc2;
    RAISE NOTICE 'V0 OK: dados de apoio criados (técnicos %, %; ocorrências %, %)', v_tec1, v_tec2, v_inc1, v_inc2;

    -- V1: atribuir um técnico a uma ocorrência é aceite
    INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (v_tec1, v_inc1);
    RAISE NOTICE 'V1 OK: técnico atribuído';

    -- V2: o mesmo técnico em várias ocorrências é aceite
    INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (v_tec1, v_inc2);
    RAISE NOTICE 'V2 OK: o mesmo técnico em 2 ocorrências aceite';

    -- V3: um 2.º técnico (diferente) na mesma ocorrência é aceite
    INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (v_tec2, v_inc1);
    SELECT count(*) INTO n FROM assignedTechnician WHERE incident_id = v_inc1;
    IF n <> 2 THEN
        RAISE EXCEPTION 'V3 FALHOU: esperava 2 técnicos na ocorrência, há %', n;
    END IF;
    RAISE NOTICE 'V3 OK: 2 técnicos na mesma ocorrência aceites';

    -- V4: o MESMO técnico 2x na mesma ocorrência é recusado (UNIQUE)
    BEGIN
        INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (v_tec1, v_inc1);
        RAISE EXCEPTION 'V4 FALHOU: aceitou o mesmo técnico 2x na mesma ocorrência';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V4 OK: mesmo técnico repetido na ocorrência recusado';
    END;

    -- V5: atribuir quem não é técnico é recusado (trigger), no INSERT e no UPDATE
    DELETE FROM assignedTechnician WHERE incident_id = v_inc2;
    BEGIN
        INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (v_autor, v_inc2);
        RAISE EXCEPTION 'V5 FALHOU: aceitou um cidadão como técnico';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V5 OK: cidadão como técnico recusado';
    END;
    BEGIN
        UPDATE assignedTechnician SET assigned_technician_id = v_autor
         WHERE incident_id = v_inc1 AND assigned_technician_id = v_tec2;
        RAISE EXCEPTION 'V5 FALHOU: aceitou trocar para um cidadão';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V5 OK: trocar para um cidadão recusado';
    END;

    -- V6: campos obrigatórios (NOT NULL)
    BEGIN
        INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (NULL, v_inc2);
        RAISE EXCEPTION 'V6 FALHOU: aceitou assigned_technician_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: assigned_technician_id NULL recusado';
    END;
    BEGIN
        INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (v_tec1, NULL);
        RAISE EXCEPTION 'V6 FALHOU: aceitou incident_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: incident_id NULL recusado';
    END;

    -- V7: técnico ou ocorrência que não existe é recusado (chave estrangeira)
    BEGIN
        INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (-1, v_inc2);
        RAISE EXCEPTION 'V7 FALHOU: aceitou assigned_technician_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V7 OK: assigned_technician_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO assignedTechnician (assigned_technician_id, incident_id) VALUES (v_tec1, -1);
        RAISE EXCEPTION 'V7 FALHOU: aceitou incident_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V7 OK: incident_id inexistente recusado';
    END;

    -- V8: apagar um técnico com atribuições é recusado (sem cascata)
    BEGIN
        DELETE FROM users WHERE id = v_tec2;
        RAISE EXCEPTION 'V8 FALHOU: deixou apagar um técnico atribuído';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V8 OK: apagar técnico atribuído recusado';
    END;

    -- V9: apagar a ocorrência apaga as atribuições (cascata)
    DELETE FROM incident WHERE id = v_inc1;
    SELECT count(*) INTO n FROM assignedTechnician WHERE incident_id = v_inc1;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V9 FALHOU: ficaram % atribuições de uma ocorrência apagada', n;
    END IF;
    RAISE NOTICE 'V9 OK: apagar a ocorrência apagou as atribuições';

    -- Limpeza final, pela ordem das chaves estrangeiras
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';
    DELETE FROM users    WHERE name  LIKE 'TESTE\_%';
    DELETE FROM entity   WHERE name  LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '16_assigned_technician: tudo OK' AS resultado,
       (SELECT count(*) FROM assignedTechnician)                    AS atribuicoes,
       (SELECT count(*) FROM incident WHERE title LIKE 'TESTE\_%')
     + (SELECT count(*) FROM users    WHERE name  LIKE 'TESTE\_%')
     + (SELECT count(*) FROM entity   WHERE name  LIKE 'TESTE\_%')  AS restos_de_teste;  -- tem de ser 0
