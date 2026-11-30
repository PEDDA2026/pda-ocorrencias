-- =====================================================================
-- 08_incident_category.sql — tabela incident_category (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: tabela de ligação "uma ocorrência tem uma ou mais
-- categorias". Cada linha = (ocorrência, categoria).
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     incident_category: id (PK), category_id (FK), incident_id (FK)
-- O diagrama dá um id próprio à ligação; para a mesma categoria não
-- entrar 2x na mesma ocorrência (teste pedido na PEDDA-18) há um
-- UNIQUE no par (incident_id, category_id).
--
-- Cascatas:
--   - apagar a ocorrência apaga as suas linhas aqui (cascata);
--   - apagar uma categoria que ainda está em ocorrências é RECUSADO
--     (perdia-se a informação de que tipo era a ocorrência).
--
-- Fora da tabela (procedure de criar ocorrência): "toda a ocorrência
-- tem pelo menos uma categoria" (diagrama 1..*). A ocorrência é
-- inserida antes das suas categorias, por isso a BD não o verifica.
--
-- Depende de: incident (07), category (05).
--
-- Resultado esperado: a última consulta mostra "08_incident_category: tudo OK".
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
CREATE TABLE IF NOT EXISTS incident_category (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_id integer NOT NULL REFERENCES category (id),                    -- sem cascata
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    CONSTRAINT uq_incident_category UNIQUE (incident_id, category_id)         -- o par não se repete
);

-- O UNIQUE já serve "categorias desta ocorrência" (incident_id é a 1.ª
-- coluna). Para "ocorrências desta categoria" (filtro do feed):
CREATE INDEX IF NOT EXISTS ix_incident_category_category
    ON incident_category (category_id);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 1 cidadão, 2 categorias e 1 ocorrência "TESTE_…".
-- As linhas desta tabela desaparecem com a ocorrência (cascata).
DO $$
DECLARE
    v_reportada integer;
    v_cidadao   integer;
    v_autor     integer;
    v_catA      integer;
    v_catB      integer;
    v_inc       integer;
    n           integer;
BEGIN
    -- Limpeza inicial (restos de uma execução anterior)
    DELETE FROM incident WHERE title    LIKE 'TESTE\_%';   -- leva as ligações por cascata
    DELETE FROM category WHERE category LIKE 'TESTE\_%';
    DELETE FROM users   WHERE name     LIKE 'TESTE\_%';

    -- Preparar
    SELECT id INTO v_reportada FROM state WHERE state = 'REPORTADA';
    SELECT id INTO v_cidadao   FROM roles  WHERE role  = 'CIDADAO';
    IF v_reportada IS NULL OR v_cidadao IS NULL THEN
        RAISE EXCEPTION 'V0 FALHOU: faltam estados ou roles — correr primeiro 01 a 07';
    END IF;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Autor', 'autor@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_autor;
    INSERT INTO category (category, radius) VALUES ('TESTE_CatA', 1000) RETURNING id INTO v_catA;
    INSERT INTO category (category, radius) VALUES ('TESTE_CatB', 5000) RETURNING id INTO v_catB;
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Ocorrencia', -8.444, 40.574, v_reportada, v_autor) RETURNING id INTO v_inc;
    RAISE NOTICE 'V0 OK: dados de apoio criados (ocorrência %, categorias %, %)', v_inc, v_catA, v_catB;

    -- V1: ligar uma categoria à ocorrência é aceite (com id próprio)
    INSERT INTO incident_category (incident_id, category_id) VALUES (v_inc, v_catA);
    RAISE NOTICE 'V1 OK: categoria ligada à ocorrência';

    -- V2: uma 2.ª categoria diferente na mesma ocorrência é aceite
    INSERT INTO incident_category (incident_id, category_id) VALUES (v_inc, v_catB);
    SELECT count(*) INTO n FROM incident_category WHERE incident_id = v_inc;
    IF n <> 2 THEN
        RAISE EXCEPTION 'V2 FALHOU: esperava 2 categorias na ocorrência, há %', n;
    END IF;
    RAISE NOTICE 'V2 OK: ocorrência com 2 categorias';

    -- V3: a mesma categoria 2x na mesma ocorrência é recusada (UNIQUE) — teste da PEDDA-18
    BEGIN
        INSERT INTO incident_category (incident_id, category_id) VALUES (v_inc, v_catA);
        RAISE EXCEPTION 'V3 FALHOU: aceitou a mesma categoria 2x na mesma ocorrência';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V3 OK: categoria repetida na mesma ocorrência recusada';
    END;

    -- V4: campos vazios são recusados (NOT NULL)
    BEGIN
        INSERT INTO incident_category (incident_id, category_id) VALUES (NULL, v_catA);
        RAISE EXCEPTION 'V4 FALHOU: aceitou incident_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: incident_id NULL recusado';
    END;
    BEGIN
        INSERT INTO incident_category (incident_id, category_id) VALUES (v_inc, NULL);
        RAISE EXCEPTION 'V4 FALHOU: aceitou category_id NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: category_id NULL recusado';
    END;

    -- V5: ocorrência ou categoria que não existe é recusada (chave estrangeira)
    BEGIN
        INSERT INTO incident_category (incident_id, category_id) VALUES (-1, v_catA);
        RAISE EXCEPTION 'V5 FALHOU: aceitou incident_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: incident_id inexistente recusado';
    END;
    BEGIN
        INSERT INTO incident_category (incident_id, category_id) VALUES (v_inc, -1);
        RAISE EXCEPTION 'V5 FALHOU: aceitou category_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: category_id inexistente recusado';
    END;

    -- V6: apagar uma categoria em uso é recusado (sem cascata)
    BEGIN
        DELETE FROM category WHERE id = v_catA;
        RAISE EXCEPTION 'V6 FALHOU: deixou apagar uma categoria em uso';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V6 OK: apagar categoria em uso recusado';
    END;

    -- V7: apagar a ocorrência apaga as suas ligações (cascata)
    DELETE FROM incident WHERE id = v_inc;
    SELECT count(*) INTO n FROM incident_category WHERE incident_id = v_inc;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V7 FALHOU: ficaram % ligações de uma ocorrência apagada', n;
    END IF;
    RAISE NOTICE 'V7 OK: apagar a ocorrência apagou as suas categorias';

    -- Limpeza final, pela ordem das chaves estrangeiras
    DELETE FROM incident WHERE title    LIKE 'TESTE\_%';
    DELETE FROM category WHERE category LIKE 'TESTE\_%';
    DELETE FROM users   WHERE name     LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '08_incident_category: tudo OK' AS resultado,
       (SELECT count(*) FROM incident_category)                      AS ligacoes,
       (SELECT count(*) FROM incident WHERE title    LIKE 'TESTE\_%')
     + (SELECT count(*) FROM category WHERE category LIKE 'TESTE\_%')
     + (SELECT count(*) FROM users   WHERE name     LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
