-- =====================================================================
-- V2__migrar_para_dicofre.sql — migrar distrito/concelho/freguesia de
-- integer para códigos oficiais DICOFRE em texto
-- =====================================================================
-- Adaptado de sql/schema/v2/01_migrar_para_dicofre.sql para Flyway.
-- Sem schema fixo: usa current_schema() para funcionar em dev, teste e demo.
--
-- Alterações aplicadas:
--   distrito.id                  integer -> char(2)
--   concelho.id                  integer -> char(4)
--   concelho.distrito_id         integer -> char(2) GENERATED ALWAYS AS (left(id, 2)::char(2)) STORED
--   freguesia.id                 integer -> varchar(6)
--   freguesia.concelho_id        integer -> char(4) GENERATED ALWAYS AS (left(id, 4)::char(4)) STORED
--   incident.freguesia_id        integer -> varchar(6)
--   area_operation.freguesia_id  integer -> varchar(6)
--   notification_place.freguesia integer -> varchar(6)
--   + CHECKs de formato DICOFRE, FKs e índices em cascata
-- =====================================================================

DO $$
DECLARE
    v_schema text := current_schema();
    v_tipo   text;
    r        record;
BEGIN
    SELECT data_type INTO v_tipo
      FROM information_schema.columns
     WHERE table_schema = v_schema
       AND table_name = 'freguesia'
       AND column_name = 'id';

    IF v_tipo IS NULL THEN
        RAISE EXCEPTION 'A tabela %.freguesia não existe: aplicar primeiro a V1', v_schema;
    ELSIF v_tipo <> 'integer' THEN
        RAISE NOTICE 'Já migrado (%.freguesia.id é %): nada a fazer', v_schema, v_tipo;
        RETURN;
    END IF;

    -- 1. Limpar restos de teste antigos (ids 900001...) que não cabem no código DICOFRE
    IF to_regclass(format('%I.notification_place', v_schema)) IS NOT NULL THEN
        DELETE FROM notification_place WHERE freguesia IN (SELECT id FROM freguesia WHERE name LIKE 'TESTE\_%');
    END IF;
    IF to_regclass(format('%I.area_operation', v_schema)) IS NOT NULL THEN
        DELETE FROM area_operation WHERE freguesia_id IN (SELECT id FROM freguesia WHERE name LIKE 'TESTE\_%');
    END IF;
    IF to_regclass(format('%I.incident', v_schema)) IS NOT NULL THEN
        UPDATE incident SET freguesia_id = NULL
         WHERE freguesia_id IN (SELECT id FROM freguesia WHERE name LIKE 'TESTE\_%');
    END IF;
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';

    -- 2. Garantir que eventuais ids existentes cabem em 2/4/6 dígitos
    IF EXISTS (SELECT 1 FROM distrito  WHERE id NOT BETWEEN 1 AND 99)
    OR EXISTS (SELECT 1 FROM concelho  WHERE id NOT BETWEEN 1 AND 9999)
    OR EXISTS (SELECT 1 FROM freguesia WHERE id NOT BETWEEN 1 AND 999999) THEN
        RAISE EXCEPTION 'Há ids que não são códigos DICOFRE (fora de 2/4/6 dígitos) em %: limpar antes de migrar', v_schema;
    END IF;

    -- 3. Remover todas as chaves estrangeiras que apontam para distrito/concelho/freguesia
    FOR r IN
        SELECT c.conrelid::regclass AS tabela, c.conname
          FROM pg_constraint c
         WHERE c.contype = 'f'
           AND c.confrelid IN (
               format('%I.distrito', v_schema)::regclass,
               format('%I.concelho', v_schema)::regclass,
               format('%I.freguesia', v_schema)::regclass
           )
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', r.tabela, r.conname);
    END LOOP;

    -- 4. Converter chaves primárias (integer -> texto com zeros à esquerda)
    ALTER TABLE distrito  ALTER COLUMN id TYPE char(2)    USING lpad(id::text, 2, '0');
    ALTER TABLE concelho  ALTER COLUMN id TYPE char(4)    USING lpad(id::text, 4, '0');
    ALTER TABLE freguesia ALTER COLUMN id TYPE varchar(6) USING lpad(id::text, 6, '0');

    -- 5. Recriar colunas pai como colunas geradas a partir do código DICOFRE
    ALTER TABLE concelho DROP COLUMN distrito_id;
    ALTER TABLE concelho ADD COLUMN distrito_id char(2)
        GENERATED ALWAYS AS (left(id, 2)::char(2)) STORED NOT NULL;

    ALTER TABLE freguesia DROP COLUMN concelho_id;
    ALTER TABLE freguesia ADD COLUMN concelho_id char(4)
        GENERATED ALWAYS AS (left(id, 4)::char(4)) STORED NOT NULL;

    -- 6. Converter colunas das restantes tabelas que referenciam freguesia
    IF to_regclass(format('%I.incident', v_schema)) IS NOT NULL THEN
        ALTER TABLE incident ALTER COLUMN freguesia_id TYPE varchar(6)
            USING lpad(freguesia_id::text, 6, '0');
    END IF;
    IF to_regclass(format('%I.area_operation', v_schema)) IS NOT NULL THEN
        ALTER TABLE area_operation ALTER COLUMN freguesia_id TYPE varchar(6)
            USING lpad(freguesia_id::text, 6, '0');
    END IF;
    IF to_regclass(format('%I.notification_place', v_schema)) IS NOT NULL THEN
        ALTER TABLE notification_place ALTER COLUMN freguesia TYPE varchar(6)
            USING lpad(freguesia::text, 6, '0');
    END IF;

    -- 7. Regras de formato DICOFRE
    ALTER TABLE distrito  ADD CONSTRAINT ck_distrito_id  CHECK (id ~ '^[0-9]{2}$');
    ALTER TABLE concelho  ADD CONSTRAINT ck_concelho_id  CHECK (id ~ '^[0-9]{4}$');
    ALTER TABLE freguesia ADD CONSTRAINT ck_freguesia_id CHECK (id ~ '^[0-9]{4}([0-9]{2}|[A-Z]{2})$');

    -- 8. Recriar chaves estrangeiras
    ALTER TABLE concelho  ADD CONSTRAINT concelho_distrito_id_fkey
        FOREIGN KEY (distrito_id) REFERENCES distrito (id);
    ALTER TABLE freguesia ADD CONSTRAINT freguesia_concelho_id_fkey
        FOREIGN KEY (concelho_id) REFERENCES concelho (id);

    IF to_regclass(format('%I.incident', v_schema)) IS NOT NULL THEN
        ALTER TABLE incident ADD CONSTRAINT incident_freguesia_id_fkey
            FOREIGN KEY (freguesia_id) REFERENCES freguesia (id);
    END IF;
    IF to_regclass(format('%I.area_operation', v_schema)) IS NOT NULL THEN
        ALTER TABLE area_operation ADD CONSTRAINT area_operation_freguesia_id_fkey
            FOREIGN KEY (freguesia_id) REFERENCES freguesia (id);
    END IF;
    IF to_regclass(format('%I.notification_place', v_schema)) IS NOT NULL THEN
        ALTER TABLE notification_place ADD CONSTRAINT notification_place_freguesia_fkey
            FOREIGN KEY (freguesia) REFERENCES freguesia (id);
    END IF;

    -- 9. Recriar índices em cascata
    CREATE INDEX IF NOT EXISTS ix_concelho_distrito  ON concelho  (distrito_id);
    CREATE INDEX IF NOT EXISTS ix_freguesia_concelho ON freguesia (concelho_id);
END $$;
