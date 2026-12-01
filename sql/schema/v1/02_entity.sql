-- =====================================================================
-- 02_entity.sql — tabela entity (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: a organização que trata das ocorrências (ex.: uma câmara).
-- Não tem conta própria: quem entra são os gestores de entidade e os
-- técnicos, na tabela users (users.entity_id → aqui).
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     entity: id (PK), name, is_blocked
--
-- Depende de: nenhuma.
--
-- Resultado esperado: a última consulta mostra "02_entity: tudo OK".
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
CREATE TABLE IF NOT EXISTS entity (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- gerado pela BD
    name       varchar(150) NOT NULL,                              -- não é UNIQUE (nada o pede)
    is_blocked boolean NOT NULL DEFAULT false                      -- bloqueada pelo gestor da plataforma
);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum (as entidades são criadas pelo gestor)
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: name começa por "TESTE_"; limpeza no início e no fim.
DO $$
DECLARE
    e entity%ROWTYPE;
BEGIN
    DELETE FROM entity WHERE name LIKE 'TESTE\_%';

    -- V1: entidade válida é aceite, com id automático e is_blocked = false
    INSERT INTO entity (name) VALUES ('TESTE_Câmara Municipal')
    RETURNING * INTO e;
    IF e.id IS NULL OR e.is_blocked IS DISTINCT FROM false THEN
        RAISE EXCEPTION 'V1 FALHOU: esperava id automático e is_blocked = false, veio id=% is_blocked=%',
            e.id, e.is_blocked;
    END IF;
    RAISE NOTICE 'V1 OK: entidade válida aceite (id %, is_blocked = false por omissão)', e.id;

    -- V2: dá para bloquear
    UPDATE entity SET is_blocked = true WHERE id = e.id;
    IF NOT (SELECT is_blocked FROM entity WHERE id = e.id) THEN
        RAISE EXCEPTION 'V2 FALHOU: não ficou bloqueada';
    END IF;
    RAISE NOTICE 'V2 OK: entidade bloqueada';

    -- V3: nome repetido é ACEITE (não há UNIQUE) — muda isto se decidirem o contrário
    INSERT INTO entity (name) VALUES ('TESTE_Câmara Municipal');
    RAISE NOTICE 'V3 OK: nome repetido aceite (name não é único)';

    -- V4: name NULL é recusado
    BEGIN
        INSERT INTO entity (name) VALUES (NULL);
        RAISE EXCEPTION 'V4 FALHOU: aceitou name NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: name NULL recusado';
    END;

    -- V5: is_blocked NULL é recusado
    BEGIN
        INSERT INTO entity (name, is_blocked) VALUES ('TESTE_SemEstado', NULL);
        RAISE EXCEPTION 'V5 FALHOU: aceitou is_blocked NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V5 OK: is_blocked NULL recusado';
    END;

    -- V6: name com mais de 150 caracteres é recusado
    BEGIN
        INSERT INTO entity (name) VALUES ('TESTE_' || repeat('X', 150));
        RAISE EXCEPTION 'V6 FALHOU: aceitou name com mais de 150 caracteres';
    EXCEPTION WHEN string_data_right_truncation THEN
        RAISE NOTICE 'V6 OK: name demasiado longo recusado';
    END;

    -- V7: o id não pode ser escrito à mão
    BEGIN
        INSERT INTO entity (id, name) VALUES (999, 'TESTE_ID_MANUAL');
        RAISE EXCEPTION 'V7 FALHOU: aceitou um id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V7 OK: id escrito à mão recusado';
    END;

    -- Limpeza final
    DELETE FROM entity WHERE name LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '02_entity: tudo OK' AS resultado,
       (SELECT count(*) FROM entity)                          AS entidades,
       (SELECT count(*) FROM entity WHERE name LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
