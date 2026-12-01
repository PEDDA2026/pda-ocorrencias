-- =====================================================================
-- v2/03_distrito_concelho_freguesia.sql — limites administrativos
-- (diagrama de BD; PEDDA-14 / PEDDA-18)
-- =====================================================================
-- VERSÃO 2 — só para VALIDAR depois do v2/01 e v2/02: as tabelas já
-- existem (v1 + migração), por isso o CREATE TABLE IF NOT EXISTS não faz
-- nada; o que conta são os testes, agora com códigos DICOFRE em texto.
-- O CREATE fica aqui para mostrar como a tabela está na versão 2.
--
-- O que é: distritos → concelhos → freguesias de Portugal. A ocorrência
-- (incident), a área de atuação da entidade (area_operation) e as áreas
-- de alerta do cidadão (notification_place) apontam para freguesia.
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     distrito:  id (PK), name
--     concelho:  id (PK), name, distrito_id (FK)
--     freguesia: id (PK), name, concelho_id (FK)
--
-- Este script só CRIA as tabelas. Os dados reais (todas as freguesias,
-- vindas do OpenStreetMap) são carregados pelo v2/02_dados_osm.sql.
--
-- Chave = código oficial DICOFRE, em TEXTO (o diagrama não fixa tipos):
--     distrito  'DD'      ex.: '03'      Braga        (ou ilha: 31-32, 41-49)
--     concelho  'DDCC'    ex.: '0302'    Barcelos
--     freguesia 'DDCCFF'  ex.: '030265'  Rio Covo (Santa Eugénia)
-- Texto e não integer porque: (1) as freguesias recriadas em 2025 têm
-- códigos oficiais com letras ('0302FA'); (2) não se perde o zero à
-- esquerda ('01' Aveiro).
--
-- O pai sai do próprio código: concelho.distrito_id = 2 primeiros
-- caracteres do id; freguesia.concelho_id = 4 primeiros. São colunas
-- GERADAS (a BD calcula-as, não se escrevem), por isso uma freguesia
-- nunca fica no concelho errado. Para inserir basta (id, name).
--
-- Cascatas: NENHUMA. Os limites administrativos não se apagam; se
-- alguém tentar apagar um distrito com concelhos (ou um concelho com
-- freguesias), a BD recusa.
--
-- Depende de: nenhuma.
--
-- Resultado esperado: a última consulta mostra
-- "v2/03_distrito_concelho_freguesia: tudo OK".
-- Se uma validação falhar, o script para com "Vn FALHOU: ..." e nada
-- do que a validação fez fica na BD (o bloco DO é desfeito inteiro).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema: tudo o que este script cria/usa fica no schema dev
-- ---------------------------------------------------------------------
-- (criado pelo 00_schema_dev.sql; correr esse primeiro)
SET search_path TO dev;

-- Se as tabelas já existem na versão antiga (id integer), o CREATE TABLE
-- IF NOT EXISTS abaixo não as muda e as validações falham com erros
-- estranhos (ex.: "null value in column distrito_id"). Parar já, com
-- uma mensagem clara.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
                WHERE table_schema = 'dev' AND table_name = 'freguesia'
                  AND column_name = 'id' AND data_type = 'integer') THEN
        RAISE EXCEPTION 'As tabelas distrito/concelho/freguesia ainda são da versão antiga (id integer): correr primeiro o v2/01_migrar_para_dicofre.sql';
    END IF;
END $$;


-- ---------------------------------------------------------------------
-- 1. Criar as tabelas (de cima para baixo)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS distrito (
    id   char(2)      PRIMARY KEY,          -- código DICOFRE do distrito/ilha
    name varchar(100) NOT NULL,
    CONSTRAINT ck_distrito_id CHECK (id ~ '^[0-9]{2}$')
);

CREATE TABLE IF NOT EXISTS concelho (
    id          char(4)      PRIMARY KEY,   -- código DICOFRE do concelho
    name        varchar(100) NOT NULL,
    -- calculado a partir do id; não se escreve
    distrito_id char(2)      GENERATED ALWAYS AS (left(id, 2)::char(2)) STORED
                             NOT NULL REFERENCES distrito (id),
    CONSTRAINT ck_concelho_id CHECK (id ~ '^[0-9]{4}$')
);

CREATE TABLE IF NOT EXISTS freguesia (
    id          varchar(6)   PRIMARY KEY,   -- código DICOFRE da freguesia
    name        varchar(150) NOT NULL,      -- há nomes longos ("União das freguesias de …")
    -- calculado a partir do id; não se escreve
    concelho_id char(4)      GENERATED ALWAYS AS (left(id, 4)::char(4)) STORED
                             NOT NULL REFERENCES concelho (id),
    -- 4 dígitos do concelho + 2 dígitos, ou 2 letras maiúsculas (códigos de 2025)
    CONSTRAINT ck_freguesia_id CHECK (id ~ '^[0-9]{4}([0-9]{2}|[A-Z]{2})$')
);

-- Para os seletores em cascata (distrito → concelhos → freguesias).
CREATE INDEX IF NOT EXISTS ix_concelho_distrito  ON concelho  (distrito_id);
CREATE INDEX IF NOT EXISTS ix_freguesia_concelho ON freguesia (concelho_id);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: carregados pelo v2/02_dados_osm.sql (não por este script)
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: códigos que não existem em Portugal ('99', '9999',
-- '9999xx') e name a começar por "TESTE_". Limpeza de baixo para cima
-- (freguesia → concelho → distrito), no início e no fim.
DO $$
DECLARE
    v_pai char(4);
BEGIN
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';

    -- V1: distrito → concelho → freguesia válidos são aceites e o pai
    --     é calculado sozinho a partir do código (também com letras)
    INSERT INTO distrito  (id, name) VALUES ('99',     'TESTE_Distrito');
    INSERT INTO concelho  (id, name) VALUES ('9999',   'TESTE_Concelho');
    INSERT INTO freguesia (id, name) VALUES ('999901', 'TESTE_Freguesia');
    INSERT INTO freguesia (id, name) VALUES ('9999ZZ', 'TESTE_FreguesiaLetras');
    SELECT concelho_id INTO v_pai FROM freguesia WHERE id = '9999ZZ';
    IF v_pai IS DISTINCT FROM '9999' THEN
        RAISE EXCEPTION 'V1 FALHOU: concelho_id calculado = %, esperado 9999', v_pai;
    END IF;
    RAISE NOTICE 'V1 OK: válidos aceites, concelho_id calculado = %', v_pai;

    -- V2: código repetido é recusado (chave primária)
    BEGIN
        INSERT INTO freguesia (id, name) VALUES ('999901', 'TESTE_Outra');
        RAISE EXCEPTION 'V2 FALHOU: aceitou código de freguesia repetido';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V2 OK: código repetido recusado';
    END;

    -- V3: concelho de um distrito que não existe é recusado (chave estrangeira)
    BEGIN
        INSERT INTO concelho (id, name) VALUES ('9801', 'TESTE_ConcX');
        RAISE EXCEPTION 'V3 FALHOU: aceitou concelho de distrito inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V3 OK: concelho de distrito inexistente recusado';
    END;

    -- V4: freguesia de um concelho que não existe é recusada (chave estrangeira)
    BEGIN
        INSERT INTO freguesia (id, name) VALUES ('999801', 'TESTE_FregX');
        RAISE EXCEPTION 'V4 FALHOU: aceitou freguesia de concelho inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V4 OK: freguesia de concelho inexistente recusada';
    END;

    -- V5: campos obrigatórios (NOT NULL)
    BEGIN
        INSERT INTO freguesia (id, name) VALUES ('999902', NULL);
        RAISE EXCEPTION 'V5 FALHOU: aceitou name NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V5 OK: name NULL recusado';
    END;

    -- V6: apagar um concelho com freguesias é recusado (sem cascata)
    BEGIN
        DELETE FROM concelho WHERE id = '9999';
        RAISE EXCEPTION 'V6 FALHOU: deixou apagar um concelho com freguesias';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V6 OK: apagar concelho com freguesias recusado';
    END;

    -- V7: códigos mal formados são recusados (CHECK)
    BEGIN
        INSERT INTO distrito (id, name) VALUES ('9', 'TESTE_Curto');
        RAISE EXCEPTION 'V7 FALHOU: aceitou distrito com 1 dígito';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V7 OK: distrito com 1 dígito recusado';
    END;
    BEGIN
        INSERT INTO concelho (id, name) VALUES ('99A9', 'TESTE_Letras');
        RAISE EXCEPTION 'V7 FALHOU: aceitou concelho com letras';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V7 OK: concelho com letras recusado';
    END;
    BEGIN
        INSERT INTO freguesia (id, name) VALUES ('99999', 'TESTE_Curta');
        RAISE EXCEPTION 'V7 FALHOU: aceitou freguesia com 5 caracteres';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V7 OK: freguesia com 5 caracteres recusada';
    END;
    BEGIN
        INSERT INTO freguesia (id, name) VALUES ('9999zz', 'TESTE_Minusculas');
        RAISE EXCEPTION 'V7 FALHOU: aceitou freguesia com minúsculas';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V7 OK: freguesia com minúsculas recusada';
    END;
    BEGIN
        INSERT INTO freguesia (id, name) VALUES ('9999A1', 'TESTE_Misto');
        RAISE EXCEPTION 'V7 FALHOU: aceitou letra e dígito misturados';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V7 OK: letra e dígito misturados recusados';
    END;

    -- V8: o pai não se escreve à mão (coluna gerada)
    BEGIN
        INSERT INTO freguesia (id, name, concelho_id) VALUES ('999903', 'TESTE_PaiManual', '9999');
        RAISE EXCEPTION 'V8 FALHOU: deixou escrever concelho_id à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V8 OK: concelho_id escrito à mão recusado';
    END;

    -- Limpeza final (de baixo para cima)
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT 'v2/03_distrito_concelho_freguesia: tudo OK' AS resultado,
       (SELECT count(*) FROM distrito)  AS distritos,
       (SELECT count(*) FROM concelho)  AS concelhos,
       (SELECT count(*) FROM freguesia) AS freguesias,
       (SELECT count(*) FROM distrito  WHERE name LIKE 'TESTE\_%')
     + (SELECT count(*) FROM concelho  WHERE name LIKE 'TESTE\_%')
     + (SELECT count(*) FROM freguesia WHERE name LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
