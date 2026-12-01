-- =====================================================================
-- 03_users.sql — tabela users (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: todas as contas da plataforma (cidadão, gestor de entidade,
-- técnico, gestor da plataforma). O visitante não tem conta.
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     user: id (PK), name, password, email, entity_id (FK),
--           role_id (FK), is_blocked, is_deleted
--
-- NOME: no diagrama a tabela chama-se `user`, mas `user` é palavra
-- reservada no PostgreSQL (sem aspas devolve o utilizador da ligação à
-- BD). Por isso a tabela chama-se USERS. As colunas são as do diagrama.
--
-- password: guarda o HASH da password (bcrypt/argon2), nunca o texto.
--
-- Depende de: role (01), entity (02).
--
-- Resultado esperado: a última consulta mostra "03_users: tudo OK".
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
CREATE TABLE IF NOT EXISTS users (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- gerado pela BD
    name       varchar(100) NOT NULL,
    password   text NOT NULL,                     -- só o hash, nunca a password em texto
    email      varchar(254) NOT NULL UNIQUE,      -- é o login; 254 = máximo de um email
    entity_id  integer REFERENCES entity (id)
                   ON DELETE CASCADE,             -- só técnico e gestor de entidade (ver regra abaixo)
    role_id    integer NOT NULL REFERENCES roles (id),  -- sem cascata: não se apaga um role com contas
    is_blocked boolean NOT NULL DEFAULT false,    -- bloqueado pelo gestor
    is_deleted boolean NOT NULL DEFAULT false     -- conta apagada: marca-se, não se apaga a linha
);


-- ---------------------------------------------------------------------
-- 1b. Regra role ↔ entity
-- ---------------------------------------------------------------------
-- "Técnico e gestor de entidade têm entity_id; cidadão e gestor da
-- plataforma não" (PEDDA-18). Um CHECK não consegue ler a tabela roles,
-- por isso é um trigger que vai buscar o NOME do role.
-- O erro tem o código check_violation, como se fosse um CHECK.
CREATE OR REPLACE FUNCTION fn_user_check_entity()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_role varchar(30);
BEGIN
    SELECT role INTO v_role FROM roles WHERE id = NEW.role_id;
    -- role inexistente → v_role fica NULL e quem recusa é a chave estrangeira

    IF v_role IN ('TECNICO', 'GESTOR_ENTIDADE') AND NEW.entity_id IS NULL THEN
        RAISE EXCEPTION 'Um utilizador com role % tem de pertencer a uma entidade', v_role
            USING ERRCODE = 'check_violation';
    END IF;

    IF v_role IN ('CIDADAO', 'GESTOR_PLATAFORMA') AND NEW.entity_id IS NOT NULL THEN
        RAISE EXCEPTION 'Um utilizador com role % não pode pertencer a uma entidade', v_role
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS tg_user_check_entity ON users;
CREATE TRIGGER tg_user_check_entity
    BEFORE INSERT OR UPDATE OF role_id, entity_id ON users  -- só quando estes mudam
    FOR EACH ROW EXECUTE FUNCTION fn_user_check_entity();


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------
-- O 1.º gestor da plataforma vem das sementes (PEDDA-19).


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: name começa por "TESTE_" e email acaba em
-- "@teste.invalid". Também cria uma entidade "TESTE_Entidade"; é
-- apagada no fim (depois dos utilizadores).
DO $$
DECLARE
    v_cidadao integer;
    v_gent    integer;   -- GESTOR_ENTIDADE
    v_tecnico integer;
    v_gplat   integer;   -- GESTOR_PLATAFORMA
    v_entity  integer;
    u         users%ROWTYPE;
BEGIN
    -- Limpeza inicial (restos de uma execução anterior)
    DELETE FROM users WHERE name LIKE 'TESTE\_%';
    DELETE FROM entity WHERE name LIKE 'TESTE\_%';

    -- Preparar: ids dos roles e uma entidade de teste
    SELECT id INTO v_cidadao FROM roles WHERE role = 'CIDADAO';
    SELECT id INTO v_gent    FROM roles WHERE role = 'GESTOR_ENTIDADE';
    SELECT id INTO v_tecnico FROM roles WHERE role = 'TECNICO';
    SELECT id INTO v_gplat   FROM roles WHERE role = 'GESTOR_PLATAFORMA';
    IF v_cidadao IS NULL OR v_gent IS NULL OR v_tecnico IS NULL OR v_gplat IS NULL THEN
        RAISE EXCEPTION 'V0 FALHOU: faltam roles — correr primeiro o 01_roles.sql';
    END IF;
    INSERT INTO entity (name) VALUES ('TESTE_Entidade') RETURNING id INTO v_entity;
    RAISE NOTICE 'V0 OK: roles encontrados e entidade de teste criada (id %)', v_entity;

    -- V1: cidadão sem entidade é aceite, com os valores por omissão
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Cidadao', 'cidadao@teste.invalid', 'hash', v_cidadao)
    RETURNING * INTO u;
    IF u.id IS NULL OR u.is_blocked OR u.is_deleted THEN
        RAISE EXCEPTION 'V1 FALHOU: valores por omissão errados (%)', u;
    END IF;
    RAISE NOTICE 'V1 OK: cidadão aceite (id %, is_blocked/is_deleted = false)', u.id;

    -- V2: técnico com entidade é aceite
    INSERT INTO users (name, email, password, role_id, entity_id)
    VALUES ('TESTE_Tecnico', 'tecnico@teste.invalid', 'hash', v_tecnico, v_entity);
    RAISE NOTICE 'V2 OK: técnico com entidade aceite';

    -- V3: gestor de entidade com entidade é aceite
    INSERT INTO users (name, email, password, role_id, entity_id)
    VALUES ('TESTE_GestorEnt', 'gestor.ent@teste.invalid', 'hash', v_gent, v_entity);
    RAISE NOTICE 'V3 OK: gestor de entidade com entidade aceite';

    -- V4: gestor da plataforma sem entidade é aceite
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_GestorPlat', 'gestor.plat@teste.invalid', 'hash', v_gplat);
    RAISE NOTICE 'V4 OK: gestor da plataforma sem entidade aceite';

    -- V5: técnico SEM entidade é recusado (trigger)
    BEGIN
        INSERT INTO users (name, email, password, role_id)
        VALUES ('TESTE_TecSemEnt', 'tec.sem@teste.invalid', 'hash', v_tecnico);
        RAISE EXCEPTION 'V5 FALHOU: aceitou técnico sem entidade';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V5 OK: técnico sem entidade recusado';
    END;

    -- V6: gestor de entidade SEM entidade é recusado (trigger)
    BEGIN
        INSERT INTO users (name, email, password, role_id)
        VALUES ('TESTE_GentSemEnt', 'gent.sem@teste.invalid', 'hash', v_gent);
        RAISE EXCEPTION 'V6 FALHOU: aceitou gestor de entidade sem entidade';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V6 OK: gestor de entidade sem entidade recusado';
    END;

    -- V7: cidadão COM entidade é recusado (trigger)
    BEGIN
        INSERT INTO users (name, email, password, role_id, entity_id)
        VALUES ('TESTE_CidComEnt', 'cid.com@teste.invalid', 'hash', v_cidadao, v_entity);
        RAISE EXCEPTION 'V7 FALHOU: aceitou cidadão com entidade';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V7 OK: cidadão com entidade recusado';
    END;

    -- V8: gestor da plataforma COM entidade é recusado (trigger)
    BEGIN
        INSERT INTO users (name, email, password, role_id, entity_id)
        VALUES ('TESTE_GplatComEnt', 'gplat.com@teste.invalid', 'hash', v_gplat, v_entity);
        RAISE EXCEPTION 'V8 FALHOU: aceitou gestor da plataforma com entidade';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V8 OK: gestor da plataforma com entidade recusado';
    END;

    -- V9: passar um cidadão a técnico sem lhe dar entidade é recusado (trigger no UPDATE)
    BEGIN
        UPDATE users SET role_id = v_tecnico WHERE email = 'cidadao@teste.invalid';
        RAISE EXCEPTION 'V9 FALHOU: aceitou passar a técnico sem entidade';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V9 OK: passar a técnico sem entidade recusado';
    END;

    -- V10: email repetido é recusado (UNIQUE)
    BEGIN
        INSERT INTO users (name, email, password, role_id)
        VALUES ('TESTE_Repetido', 'cidadao@teste.invalid', 'hash', v_cidadao);
        RAISE EXCEPTION 'V10 FALHOU: aceitou email repetido';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V10 OK: email repetido recusado';
    END;

    -- V11: campos obrigatórios (NOT NULL): email e password
    BEGIN
        INSERT INTO users (name, email, password, role_id)
        VALUES ('TESTE_SemEmail', NULL, 'hash', v_cidadao);
        RAISE EXCEPTION 'V11 FALHOU: aceitou email NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V11 OK: email NULL recusado';
    END;
    BEGIN
        INSERT INTO users (name, email, password, role_id)
        VALUES ('TESTE_SemPass', 'sem.pass@teste.invalid', NULL, v_cidadao);
        RAISE EXCEPTION 'V11 FALHOU: aceitou password NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V11 OK: password NULL recusada';
    END;

    -- V12: role que não existe é recusado (chave estrangeira)
    BEGIN
        INSERT INTO users (name, email, password, role_id)
        VALUES ('TESTE_RoleX', 'role.x@teste.invalid', 'hash', -1);
        RAISE EXCEPTION 'V12 FALHOU: aceitou role_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V12 OK: role_id inexistente recusado';
    END;

    -- V13: entidade que não existe é recusada (chave estrangeira)
    BEGIN
        INSERT INTO users (name, email, password, role_id, entity_id)
        VALUES ('TESTE_EntX', 'ent.x@teste.invalid', 'hash', v_tecnico, -1);
        RAISE EXCEPTION 'V13 FALHOU: aceitou entity_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V13 OK: entity_id inexistente recusado';
    END;

    -- V14: o id não pode ser escrito à mão
    BEGIN
        INSERT INTO users (id, name, email, password, role_id)
        VALUES (999, 'TESTE_Id', 'id@teste.invalid', 'hash', v_cidadao);
        RAISE EXCEPTION 'V14 FALHOU: aceitou id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V14 OK: id escrito à mão recusado';
    END;

    -- V15: apagar a entidade apaga os seus técnicos/gestores (ON DELETE CASCADE)
    DELETE FROM entity WHERE id = v_entity;
    IF EXISTS (SELECT 1 FROM users WHERE entity_id = v_entity) THEN
        RAISE EXCEPTION 'V15 FALHOU: ficaram utilizadores de uma entidade apagada';
    END IF;
    RAISE NOTICE 'V15 OK: apagar a entidade apagou os seus utilizadores';

    -- Limpeza final: utilizadores primeiro, depois a entidade de teste
    DELETE FROM users WHERE name LIKE 'TESTE\_%';
    DELETE FROM entity WHERE name LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '03_users: tudo OK' AS resultado,
       (SELECT count(*) FROM users)                            AS utilizadores,
       (SELECT count(*) FROM users WHERE name LIKE 'TESTE\_%')
     + (SELECT count(*) FROM entity WHERE name LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
