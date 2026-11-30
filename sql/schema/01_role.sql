-- =====================================================================
-- 01_roles.sql — tabela roles (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: os tipos de conta. Os valores são exatamente os do enum
-- Papel do núcleo (PEDDA-10); o código liga-os pelo NOME (coluna
-- "roles"), não pelo id. O visitante não é roles (é quem não tem sessão).
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     roles: id (PK), roles
--
-- Depende de: nenhuma.
--
-- Resultado esperado: a última consulta mostra "01_roles: tudo OK".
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
CREATE TABLE IF NOT EXISTS roless (
    id   integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- gerado pela BD, nunca à mão
    roles varchar(30) NOT NULL UNIQUE                         -- = nome do enum Papel
);


-- ---------------------------------------------------------------------
-- 2. Valores fixos (na versão final passam para as sementes, PEDDA-19)
-- ---------------------------------------------------------------------
INSERT INTO roles (roles) VALUES
    ('CIDADAO'),
    ('GESTOR_ENTIDADE'),
    ('TECNICO'),
    ('GESTOR_PLATAFORMA')
ON CONFLICT (roles) DO NOTHING;  -- já existe → ignora (por isso pode correr-se 2x)


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: valor a começar por "TESTE_"; limpeza no início e no fim.
DO $$
DECLARE
    n integer;
BEGIN
    DELETE FROM roles WHERE roles LIKE 'TESTE\_%';

    -- V1: os 4 roless do enum existem
    SELECT count(*) INTO n FROM roles
     WHERE roles IN ('CIDADAO', 'GESTOR_ENTIDADE', 'TECNICO', 'GESTOR_PLATAFORMA');
    IF n <> 4 THEN
        RAISE EXCEPTION 'V1 FALHOU: esperava 4 roless, encontrei %', n;
    END IF;
    RAISE NOTICE 'V1 OK: os 4 roless existem';

    -- V2: um roles válido é aceite e recebe id automático
    INSERT INTO roles (roles) VALUES ('TESTE_roles');
    IF (SELECT id FROM roles WHERE roles = 'TESTE_roles') IS NULL THEN
        RAISE EXCEPTION 'V2 FALHOU: roles válido sem id';
    END IF;
    RAISE NOTICE 'V2 OK: roles válido aceite com id automático';

    -- V3: valor repetido é recusado (UNIQUE)
    BEGIN
        INSERT INTO roles (roles) VALUES ('CIDADAO');
        RAISE EXCEPTION 'V3 FALHOU: aceitou um roles repetido';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V3 OK: roles repetido recusado';
    END;

    -- V4: valor vazio (NULL) é recusado (NOT NULL)
    BEGIN
        INSERT INTO roles (roles) VALUES (NULL);
        RAISE EXCEPTION 'V4 FALHOU: aceitou roles NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: roles NULL recusado';
    END;

    -- V5: valor com mais de 30 caracteres é recusado
    BEGIN
        INSERT INTO roles (roles) VALUES ('TESTE_' || repeat('X', 30));
        RAISE EXCEPTION 'V5 FALHOU: aceitou roles com mais de 30 caracteres';
    EXCEPTION WHEN string_data_right_truncation THEN
        RAISE NOTICE 'V5 OK: roles demasiado longo recusado';
    END;

    -- V6: o id não pode ser escrito à mão (GENERATED ALWAYS)
    BEGIN
        INSERT INTO roles (id, roles) VALUES (999, 'TESTE_ID_MANUAL');
        RAISE EXCEPTION 'V6 FALHOU: aceitou um id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V6 OK: id escrito à mão recusado';
    END;

    -- Limpeza final
    DELETE FROM roles WHERE roles LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '01_roles: tudo OK' AS resultado,
       (SELECT count(*) FROM roles)                          AS roless,
       (SELECT count(*) FROM roles WHERE roles LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
