-- =====================================================================
-- 05_category.sql — tabela category (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: os tipos de ocorrência (acidente, incêndio, buraco…). Cada
-- categoria tem um RAIO de validação (radius, em metros): só quem está
-- a essa distância da ocorrência a pode validar/invalidar.
-- Não é um enum: o gestor da plataforma pode mudá-las. As 14 do
-- Anexo A entram pelas sementes (PEDDA-19).
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     category: id (PK), category, radius
-- (O diagrama não tem ícone nem descrição; se forem precisos para as
-- apps, têm de entrar primeiro no diagrama.)
--
-- Depende de: nenhuma.
--
-- Resultado esperado: a última consulta mostra "05_category: tudo OK".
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
CREATE TABLE IF NOT EXISTS category (
    id       integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- gerado pela BD
    category varchar(100) NOT NULL,                  -- nome; não é UNIQUE (nada o pede)
    radius   integer NOT NULL
                 CHECK (radius BETWEEN 100 AND 100000)  -- metros: 100 m a 100 km (PEDDA-18)
);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum (as do Anexo A vêm das sementes, PEDDA-19)
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: category começa por "TESTE_"; limpeza no início e no fim.
DO $$
DECLARE
    c category%ROWTYPE;
BEGIN
    DELETE FROM category WHERE category LIKE 'TESTE\_%';

    -- V1: categoria válida é aceite, com id automático
    INSERT INTO category (category, radius) VALUES ('TESTE_Acidente', 1000)
    RETURNING * INTO c;
    IF c.id IS NULL THEN
        RAISE EXCEPTION 'V1 FALHOU: categoria válida sem id';
    END IF;
    RAISE NOTICE 'V1 OK: categoria válida aceite (id %)', c.id;

    -- V2: os limites do raio são aceites (100 m e 100 000 m)
    INSERT INTO category (category, radius) VALUES ('TESTE_RaioMin', 100);
    INSERT INTO category (category, radius) VALUES ('TESTE_RaioMax', 100000);
    RAISE NOTICE 'V2 OK: radius = 100 e radius = 100000 aceites';

    -- V3: raio abaixo do mínimo é recusado (CHECK)
    BEGIN
        INSERT INTO category (category, radius) VALUES ('TESTE_RaioBaixo', 99);
        RAISE EXCEPTION 'V3 FALHOU: aceitou radius = 99';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V3 OK: radius = 99 recusado';
    END;

    -- V4: raio acima do máximo é recusado (CHECK)
    BEGIN
        INSERT INTO category (category, radius) VALUES ('TESTE_RaioAlto', 100001);
        RAISE EXCEPTION 'V4 FALHOU: aceitou radius = 100001';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V4 OK: radius = 100001 recusado';
    END;

    -- V5: nome repetido é ACEITE (não há UNIQUE) — muda isto se decidirem o contrário
    INSERT INTO category (category, radius) VALUES ('TESTE_Acidente', 1000);
    RAISE NOTICE 'V5 OK: nome repetido aceite (category não é único)';

    -- V6: campos obrigatórios (NOT NULL): category, radius
    BEGIN
        INSERT INTO category (category, radius) VALUES (NULL, 1000);
        RAISE EXCEPTION 'V6 FALHOU: aceitou category NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: category NULL recusado';
    END;
    BEGIN
        INSERT INTO category (category) VALUES ('TESTE_SemRaio');
        RAISE EXCEPTION 'V6 FALHOU: aceitou categoria sem radius';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: radius em falta recusado';
    END;

    -- V7: nome com mais de 100 caracteres é recusado
    BEGIN
        INSERT INTO category (category, radius) VALUES ('TESTE_' || repeat('X', 100), 1000);
        RAISE EXCEPTION 'V7 FALHOU: aceitou category com mais de 100 caracteres';
    EXCEPTION WHEN string_data_right_truncation THEN
        RAISE NOTICE 'V7 OK: category demasiado longo recusado';
    END;

    -- V8: o id não pode ser escrito à mão
    BEGIN
        INSERT INTO category (id, category, radius) VALUES (999, 'TESTE_Id', 1000);
        RAISE EXCEPTION 'V8 FALHOU: aceitou id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V8 OK: id escrito à mão recusado';
    END;

    -- Limpeza final
    DELETE FROM category WHERE category LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '05_category: tudo OK' AS resultado,
       (SELECT count(*) FROM category)                              AS categorias,
       (SELECT count(*) FROM category WHERE category LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
