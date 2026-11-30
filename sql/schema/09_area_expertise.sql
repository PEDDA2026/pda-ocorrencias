-- =====================================================================
-- 09_area_expertise.sql — tabela area_expertise (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: tabela de ligação "a entidade trata destas categorias"
-- (área de competência). Junto com area_operation (10, freguesias),
-- decide quem é competente por uma ocorrência:
--     competente = categoria da ocorrência ∩ freguesia da ocorrência.
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     area_expertise: id (PK), entity_id (FK), category_id (FK)
-- id próprio (diagrama) + UNIQUE no par, para não haver repetidos.
--
-- Cascatas (as duas): se a entidade ou a categoria desaparecer, a linha
-- deixa de fazer sentido. (Uma categoria só se consegue apagar se
-- nenhuma ocorrência a usar — 08.)
--
-- Depende de: entity (02), category (05).
--
-- Resultado esperado: a última consulta mostra "09_area_expertise: tudo OK".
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
CREATE TABLE IF NOT EXISTS area_expertise (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entity_id   integer NOT NULL REFERENCES entity (id)   ON DELETE CASCADE,
    category_id integer NOT NULL REFERENCES category (id) ON DELETE CASCADE,
    CONSTRAINT uq_area_expertise UNIQUE (entity_id, category_id)   -- o par não se repete
);

-- O UNIQUE serve "categorias desta entidade". Para o encaminhamento
-- ("que entidades tratam desta categoria?"):
CREATE INDEX IF NOT EXISTS ix_area_expertise_category
    ON area_expertise (category_id);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum (escolhidas pelo gestor ao criar a entidade)
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 2 entidades e 2 categorias "TESTE_…". As linhas desta
-- tabela desaparecem sozinhas quando se apagam (cascata).
DO $$
DECLARE
    v_entA integer;
    v_entB integer;
    v_catA integer;
    v_catB integer;
    n      integer;
BEGIN
    -- Limpeza inicial
    DELETE FROM entity   WHERE name     LIKE 'TESTE\_%';
    DELETE FROM category WHERE category LIKE 'TESTE\_%';

    -- Preparar
    INSERT INTO entity   (name) VALUES ('TESTE_EntidadeA') RETURNING id INTO v_entA;
    INSERT INTO entity   (name) VALUES ('TESTE_EntidadeB') RETURNING id INTO v_entB;
    INSERT INTO category (category, radius) VALUES ('TESTE_CatA', 1000) RETURNING id INTO v_catA;
    INSERT INTO category (category, radius) VALUES ('TESTE_CatB', 5000) RETURNING id INTO v_catB;
    RAISE NOTICE 'V0 OK: dados de apoio criados (entidades %, %; categorias %, %)',
        v_entA, v_entB, v_catA, v_catB;

    -- V1: dar uma categoria a uma entidade é aceite
    INSERT INTO area_expertise (entity_id, category_id) VALUES (v_entA, v_catA);
    RAISE NOTICE 'V1 OK: competência criada';

    -- V2: várias categorias por entidade e várias entidades por categoria
    INSERT INTO area_expertise (entity_id, category_id) VALUES (v_entA, v_catB);
    INSERT INTO area_expertise (entity_id, category_id) VALUES (v_entB, v_catA);
    SELECT count(*) INTO n FROM area_expertise WHERE category_id = v_catA;
    IF n <> 2 THEN
        RAISE EXCEPTION 'V2 FALHOU: esperava 2 entidades na categoria A, há %', n;
    END IF;
    RAISE NOTICE 'V2 OK: várias categorias por entidade e várias entidades por categoria';

    -- V3: o mesmo par 2x é recusado (UNIQUE)
    BEGIN
        INSERT INTO area_expertise (entity_id, category_id) VALUES (v_entA, v_catA);
        RAISE EXCEPTION 'V3 FALHOU: aceitou a mesma competência 2x';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V3 OK: competência repetida recusada';
    END;

    -- V4: campos vazios são recusados (NOT NULL)
    BEGIN
        INSERT INTO area_expertise (entity_id, category_id) VALUES (NULL, v_catA);
        RAISE EXCEPTION 'V4 FALHOU: aceitou entity_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: entity_id NULL recusado';
    END;
    BEGIN
        INSERT INTO area_expertise (entity_id, category_id) VALUES (v_entA, NULL);
        RAISE EXCEPTION 'V4 FALHOU: aceitou category_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: category_id NULL recusado';
    END;

    -- V5: entidade ou categoria que não existe é recusada (chave estrangeira)
    BEGIN
        INSERT INTO area_expertise (entity_id, category_id) VALUES (-1, v_catA);
        RAISE EXCEPTION 'V5 FALHOU: aceitou entity_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: entity_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO area_expertise (entity_id, category_id) VALUES (v_entA, -1);
        RAISE EXCEPTION 'V5 FALHOU: aceitou category_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: category_id inexistente recusado';
    END;

    -- V6: apagar a categoria apaga as suas competências (cascata)
    DELETE FROM category WHERE id = v_catB;
    SELECT count(*) INTO n FROM area_expertise WHERE category_id = v_catB;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V6 FALHOU: ficaram % competências de uma categoria apagada', n;
    END IF;
    RAISE NOTICE 'V6 OK: apagar a categoria apagou as suas competências';

    -- V7: apagar a entidade apaga as suas competências (cascata)
    DELETE FROM entity WHERE id = v_entA;
    SELECT count(*) INTO n FROM area_expertise WHERE entity_id = v_entA;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V7 FALHOU: ficaram % competências de uma entidade apagada', n;
    END IF;
    RAISE NOTICE 'V7 OK: apagar a entidade apagou as suas competências';

    -- Limpeza final
    DELETE FROM entity   WHERE name     LIKE 'TESTE\_%';
    DELETE FROM category WHERE category LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '09_area_expertise: tudo OK' AS resultado,
       (SELECT count(*) FROM area_expertise)                          AS competencias,
       (SELECT count(*) FROM entity   WHERE name     LIKE 'TESTE\_%')
     + (SELECT count(*) FROM category WHERE category LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
