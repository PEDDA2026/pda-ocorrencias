-- =====================================================================
-- v2/05_area_operation.sql — tabela area_operation (diagrama de BD; PEDDA-18)
-- =====================================================================
-- VERSÃO 2 — só para VALIDAR depois do v2/01 e v2/02: as tabelas já
-- existem (v1 + migração), por isso o CREATE TABLE IF NOT EXISTS não faz
-- nada; o que conta são os testes, agora com códigos DICOFRE em texto.
-- O CREATE fica aqui para mostrar como a tabela está na versão 2.
--
-- O que é: tabela de ligação "a entidade atua nestas freguesias" (área
-- de atuação). Junto com area_expertise (09, categorias), decide quem
-- é competente por uma ocorrência.
-- No Figma o gestor escolhe distrito/concelho/freguesia, mas guardam-se
-- sempre FREGUESIAS (escolher um concelho = todas as suas freguesias).
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     area_operation: id (PK), freguesia_id (FK), entity_id (FK)
-- id próprio (diagrama) + UNIQUE no par, para não haver repetidos.
--
-- Cascatas:
--   - apagar a entidade apaga as suas áreas;
--   - freguesias não se apagam (sem cascata; ver 06).
--
-- Depende de: entity (02), freguesia (06).
--
-- Resultado esperado: a última consulta mostra "v2/05_area_operation: tudo OK".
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
CREATE TABLE IF NOT EXISTS area_operation (
    id           integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    freguesia_id varchar(6) NOT NULL REFERENCES freguesia (id),   -- código DICOFRE
    entity_id    integer NOT NULL REFERENCES entity (id) ON DELETE CASCADE,
    CONSTRAINT uq_area_operation UNIQUE (entity_id, freguesia_id)   -- o par não se repete
);

-- O UNIQUE serve "freguesias desta entidade". Para o encaminhamento
-- ("que entidades atuam nesta freguesia?"):
CREATE INDEX IF NOT EXISTS ix_area_operation_freguesia
    ON area_operation (freguesia_id);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum (escolhidas pelo gestor ao criar a entidade)
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 2 entidades "TESTE_…" e 2 freguesias de teste
-- (ids 999901/999902). Limpeza: entidades (leva as áreas por cascata)
-- → freguesia → concelho → distrito.
DO $$
DECLARE
    v_entA integer;
    v_entB integer;
    n      integer;
BEGIN
    -- Limpeza inicial
    DELETE FROM entity    WHERE name LIKE 'TESTE\_%';
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';

    -- Preparar
    INSERT INTO entity (name) VALUES ('TESTE_EntidadeA') RETURNING id INTO v_entA;
    INSERT INTO entity (name) VALUES ('TESTE_EntidadeB') RETURNING id INTO v_entB;
    -- códigos DICOFRE de teste (não existem em Portugal); o pai é calculado
    INSERT INTO distrito  (id, name) VALUES ('99',   'TESTE_Distrito');
    INSERT INTO concelho  (id, name) VALUES ('9999', 'TESTE_Concelho');
    INSERT INTO freguesia (id, name) VALUES ('999901', 'TESTE_Freguesia1'),
                                            ('999902', 'TESTE_Freguesia2');
    RAISE NOTICE 'V0 OK: dados de apoio criados (entidades %, %; freguesias 999901, 999902)',
        v_entA, v_entB;

    -- V1: dar uma freguesia a uma entidade é aceite
    INSERT INTO area_operation (entity_id, freguesia_id) VALUES (v_entA, '999901');
    RAISE NOTICE 'V1 OK: área de atuação criada';

    -- V2: várias freguesias por entidade e várias entidades por freguesia
    INSERT INTO area_operation (entity_id, freguesia_id) VALUES (v_entA, '999902');
    INSERT INTO area_operation (entity_id, freguesia_id) VALUES (v_entB, '999901');
    SELECT count(*) INTO n FROM area_operation WHERE freguesia_id = '999901';
    IF n <> 2 THEN
        RAISE EXCEPTION 'V2 FALHOU: esperava 2 entidades na freguesia 999901, há %', n;
    END IF;
    RAISE NOTICE 'V2 OK: várias freguesias por entidade e várias entidades por freguesia';

    -- V3: o mesmo par 2x é recusado (UNIQUE)
    BEGIN
        INSERT INTO area_operation (entity_id, freguesia_id) VALUES (v_entA, '999901');
        RAISE EXCEPTION 'V3 FALHOU: aceitou a mesma freguesia 2x na mesma entidade';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V3 OK: freguesia repetida na mesma entidade recusada';
    END;

    -- V4: campos vazios são recusados (NOT NULL)
    BEGIN
        INSERT INTO area_operation (entity_id, freguesia_id) VALUES (NULL, '999901');
        RAISE EXCEPTION 'V4 FALHOU: aceitou entity_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: entity_id NULL recusado';
    END;
    BEGIN
        INSERT INTO area_operation (entity_id, freguesia_id) VALUES (v_entA, NULL);
        RAISE EXCEPTION 'V4 FALHOU: aceitou freguesia_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: freguesia_id NULL recusado';
    END;

    -- V5: entidade ou freguesia que não existe é recusada (chave estrangeira)
    BEGIN
        INSERT INTO area_operation (entity_id, freguesia_id) VALUES (-1, '999901');
        RAISE EXCEPTION 'V5 FALHOU: aceitou entity_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: entity_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO area_operation (entity_id, freguesia_id) VALUES (v_entA, '999999');
        RAISE EXCEPTION 'V5 FALHOU: aceitou freguesia_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: freguesia_id inexistente recusado';
    END;

    -- V6: apagar uma freguesia usada numa área é recusado (sem cascata)
    BEGIN
        DELETE FROM freguesia WHERE id = '999902';
        RAISE EXCEPTION 'V6 FALHOU: deixou apagar uma freguesia em uso';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V6 OK: apagar freguesia em uso recusado';
    END;

    -- V7: apagar a entidade apaga as suas áreas (cascata)
    DELETE FROM entity WHERE id = v_entA;
    SELECT count(*) INTO n FROM area_operation WHERE entity_id = v_entA;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V7 FALHOU: ficaram % áreas de uma entidade apagada', n;
    END IF;
    RAISE NOTICE 'V7 OK: apagar a entidade apagou as suas áreas';

    -- Limpeza final
    DELETE FROM entity    WHERE name LIKE 'TESTE\_%';
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT 'v2/05_area_operation: tudo OK' AS resultado,
       (SELECT count(*) FROM area_operation)                         AS areas,
       (SELECT count(*) FROM entity    WHERE name LIKE 'TESTE\_%')
     + (SELECT count(*) FROM freguesia WHERE name LIKE 'TESTE\_%')   AS restos_de_teste;  -- tem de ser 0
