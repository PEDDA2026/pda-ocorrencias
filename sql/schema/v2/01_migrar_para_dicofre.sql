-- =====================================================================
-- v2/01_migrar_para_dicofre.sql — passar distrito/concelho/freguesia de
-- id integer para código DICOFRE em texto, numa BD que JÁ TEM as tabelas
-- =====================================================================
-- VERSÃO 2 do esquema (primeiro script da pasta v2/).
-- Quando correr: UMA vez, depois da v1 (que cria estas tabelas com id
-- integer). Vale para a BD do servidor e para uma BD nova (v1 → v2).
-- Se já estiver migrado, não faz nada (avisa e sai).
--
-- O que muda (as colunas e as ligações do diagrama ficam iguais):
--   distrito.id               integer → char(2)
--   concelho.id               integer → char(4)
--   concelho.distrito_id      integer → char(2), GERADA = left(id, 2)
--   freguesia.id              integer → varchar(6)
--   freguesia.concelho_id     integer → char(4), GERADA = left(id, 4)
--   incident.freguesia_id     integer → varchar(6)
--   area_operation.freguesia_id integer → varchar(6)
--   notification_place.freguesia integer → varchar(6)
--   + CHECK no formato dos códigos (iguais aos do 06)
--
-- Dados que já lá estejam: os números são convertidos para o código com
-- zeros à esquerda (1 → '01', 101 → '0101', 10101 → '010101'). Se houver
-- algum id que não caiba (ex.: restos de teste 900001), o script PARA e
-- não muda nada — apagar esses restos primeiro.
--
-- Tudo corre dentro de um bloco DO: se alguma coisa falhar, NADA fica
-- alterado (o bloco é desfeito inteiro).
--
-- Depois disto: correr o v2/02_dados_osm.sql para carregar os dados.
--
-- Resultado esperado: a última consulta mostra
-- "v2/01_migrar_para_dicofre: tudo OK".
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema
-- ---------------------------------------------------------------------
SET search_path TO dev;


-- ---------------------------------------------------------------------
-- 1. Migrar
-- ---------------------------------------------------------------------
DO $$
DECLARE
    v_tipo text;
    r      record;
BEGIN
    SELECT data_type INTO v_tipo
      FROM information_schema.columns
     WHERE table_schema = 'dev' AND table_name = 'freguesia' AND column_name = 'id';

    IF v_tipo IS NULL THEN
        RAISE EXCEPTION 'A tabela dev.freguesia não existe: correr primeiro os scripts da v1';
    ELSIF v_tipo <> 'integer' THEN
        RAISE NOTICE 'Já migrado (freguesia.id é %): nada a fazer', v_tipo;
        RETURN;
    END IF;

    -- 1.1 Restos de teste antigos (ids 900001…) não cabem no código novo
    IF to_regclass('dev.notification_place') IS NOT NULL THEN
        DELETE FROM notification_place WHERE freguesia IN (SELECT id FROM freguesia WHERE name LIKE 'TESTE\_%');
    END IF;
    IF to_regclass('dev.area_operation') IS NOT NULL THEN
        DELETE FROM area_operation WHERE freguesia_id IN (SELECT id FROM freguesia WHERE name LIKE 'TESTE\_%');
    END IF;
    IF to_regclass('dev.incident') IS NOT NULL THEN
        UPDATE incident SET freguesia_id = NULL
         WHERE freguesia_id IN (SELECT id FROM freguesia WHERE name LIKE 'TESTE\_%');
    END IF;
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';

    -- 1.2 Parar se houver ids que não cabem no código DICOFRE
    IF EXISTS (SELECT 1 FROM distrito  WHERE id NOT BETWEEN 1 AND 99)
    OR EXISTS (SELECT 1 FROM concelho  WHERE id NOT BETWEEN 1 AND 9999)
    OR EXISTS (SELECT 1 FROM freguesia WHERE id NOT BETWEEN 1 AND 999999) THEN
        RAISE EXCEPTION 'Há ids que não são códigos DICOFRE (fora de 2/4/6 dígitos): ver e apagar antes de migrar';
    END IF;

    -- 1.3 Tirar TODAS as chaves estrangeiras que apontam para as 3 tabelas
    --     (nomes lidos do catálogo, não adivinhados)
    FOR r IN
        SELECT c.conrelid::regclass AS tabela, c.conname
          FROM pg_constraint c
         WHERE c.contype = 'f'
           AND c.confrelid IN ('dev.distrito'::regclass, 'dev.concelho'::regclass, 'dev.freguesia'::regclass)
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', r.tabela, r.conname);
        RAISE NOTICE 'FK retirada: %.%', r.tabela, r.conname;
    END LOOP;

    -- 1.4 Mudar os tipos das chaves (número → código com zeros à esquerda)
    ALTER TABLE distrito  ALTER COLUMN id TYPE char(2)    USING lpad(id::text, 2, '0');
    ALTER TABLE concelho  ALTER COLUMN id TYPE char(4)    USING lpad(id::text, 4, '0');
    ALTER TABLE freguesia ALTER COLUMN id TYPE varchar(6) USING lpad(id::text, 6, '0');

    -- 1.5 O pai passa a ser calculado a partir do código (coluna gerada).
    --     Não dá para transformar uma coluna normal em gerada: apaga-se e
    --     cria-se de novo (o índice antigo vai com ela e é recriado).
    ALTER TABLE concelho DROP COLUMN distrito_id;
    ALTER TABLE concelho ADD COLUMN distrito_id char(2)
        GENERATED ALWAYS AS (left(id, 2)::char(2)) STORED NOT NULL;
    ALTER TABLE freguesia DROP COLUMN concelho_id;
    ALTER TABLE freguesia ADD COLUMN concelho_id char(4)
        GENERATED ALWAYS AS (left(id, 4)::char(4)) STORED NOT NULL;

    -- 1.6 Colunas das outras tabelas que apontam para freguesia
    IF to_regclass('dev.incident') IS NOT NULL THEN
        ALTER TABLE incident ALTER COLUMN freguesia_id TYPE varchar(6)
            USING lpad(freguesia_id::text, 6, '0');            -- NULL continua NULL
    END IF;
    IF to_regclass('dev.area_operation') IS NOT NULL THEN
        ALTER TABLE area_operation ALTER COLUMN freguesia_id TYPE varchar(6)
            USING lpad(freguesia_id::text, 6, '0');
    END IF;
    IF to_regclass('dev.notification_place') IS NOT NULL THEN
        ALTER TABLE notification_place ALTER COLUMN freguesia TYPE varchar(6)
            USING lpad(freguesia::text, 6, '0');
    END IF;

    -- 1.7 Regras do formato (iguais às do 06)
    ALTER TABLE distrito  ADD CONSTRAINT ck_distrito_id  CHECK (id ~ '^[0-9]{2}$');
    ALTER TABLE concelho  ADD CONSTRAINT ck_concelho_id  CHECK (id ~ '^[0-9]{4}$');
    ALTER TABLE freguesia ADD CONSTRAINT ck_freguesia_id CHECK (id ~ '^[0-9]{4}([0-9]{2}|[A-Z]{2})$');

    -- 1.8 Voltar a pôr as chaves estrangeiras (mesmos nomes que o
    --     PostgreSQL dá quando as tabelas são criadas pelos scripts)
    ALTER TABLE concelho  ADD CONSTRAINT concelho_distrito_id_fkey
        FOREIGN KEY (distrito_id) REFERENCES distrito (id);
    ALTER TABLE freguesia ADD CONSTRAINT freguesia_concelho_id_fkey
        FOREIGN KEY (concelho_id) REFERENCES concelho (id);
    IF to_regclass('dev.incident') IS NOT NULL THEN
        ALTER TABLE incident ADD CONSTRAINT incident_freguesia_id_fkey
            FOREIGN KEY (freguesia_id) REFERENCES freguesia (id);
    END IF;
    IF to_regclass('dev.area_operation') IS NOT NULL THEN
        ALTER TABLE area_operation ADD CONSTRAINT area_operation_freguesia_id_fkey
            FOREIGN KEY (freguesia_id) REFERENCES freguesia (id);
    END IF;
    IF to_regclass('dev.notification_place') IS NOT NULL THEN
        ALTER TABLE notification_place ADD CONSTRAINT notification_place_freguesia_fkey
            FOREIGN KEY (freguesia) REFERENCES freguesia (id);
    END IF;

    -- 1.9 Índices dos seletores em cascata (foram com as colunas antigas)
    CREATE INDEX IF NOT EXISTS ix_concelho_distrito  ON concelho  (distrito_id);
    CREATE INDEX IF NOT EXISTS ix_freguesia_concelho ON freguesia (concelho_id);

    RAISE NOTICE 'Migração feita: distrito/concelho/freguesia com código DICOFRE em texto';
END $$;


-- ---------------------------------------------------------------------
-- 2. Confirmação final
-- ---------------------------------------------------------------------
-- Mostra o tipo de cada coluna; tudo tem de ser character/varchar e as
-- colunas do pai têm de estar como geradas (is_generated = ALWAYS).
SELECT table_name, column_name, data_type, character_maximum_length AS tam, is_generated
  FROM information_schema.columns
 WHERE table_schema = 'dev'
   AND (   (table_name IN ('distrito', 'concelho', 'freguesia')
            AND column_name IN ('id', 'distrito_id', 'concelho_id'))
        OR (table_name IN ('incident', 'area_operation') AND column_name = 'freguesia_id')
        OR (table_name = 'notification_place' AND column_name = 'freguesia'))
 ORDER BY table_name, column_name;

SELECT CASE WHEN count(*) FILTER (WHERE data_type = 'integer') = 0
            THEN 'v2/01_migrar_para_dicofre: tudo OK'
            ELSE 'v2/01_migrar_para_dicofre: AINDA HÁ COLUNAS integer'
       END AS resultado
  FROM information_schema.columns
 WHERE table_schema = 'dev'
   AND (   (table_name IN ('distrito', 'concelho', 'freguesia')
            AND column_name IN ('id', 'distrito_id', 'concelho_id'))
        OR (table_name IN ('incident', 'area_operation') AND column_name = 'freguesia_id')
        OR (table_name = 'notification_place' AND column_name = 'freguesia'));


-- ---------------------------------------------------------------------
-- Versão do esquema: regista a versão 2 (ver v1/17_schema_version.sql).
-- ON CONFLICT: correr outra vez não muda nada.
-- ---------------------------------------------------------------------
INSERT INTO schema_version (version) VALUES (2) ON CONFLICT (version) DO NOTHING;
SELECT max(version) AS versao_atual FROM schema_version;   -- tem de ser 2
