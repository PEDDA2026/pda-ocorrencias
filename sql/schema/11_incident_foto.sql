-- =====================================================================
-- 11_incident_foto.sql — tabela incident_foto (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: as fotos que o cidadão junta a uma ocorrência.
-- As fotos NUNCA ficam na BD (PEDDA-71): a coluna "foto" guarda só a
-- REFERÊNCIA ao ficheiro no armazenamento do servidor (caminho/nome).
-- Máximo de 6 fotos por ocorrência (Figma V2).
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     incident_foto: id (PK), incident_id (FK), foto
--
-- Cascatas: apagar a ocorrência apaga as linhas das suas fotos.
-- ATENÇÃO: os FICHEIROS no disco não são apagados pela BD — isso é
-- trabalho do servidor (PEDDA-71).
--
-- Depende de: incident (07).
--
-- Resultado esperado: a última consulta mostra "11_incident_foto: tudo OK".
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
CREATE TABLE IF NOT EXISTS incident_foto (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    foto        varchar(500) NOT NULL UNIQUE           -- caminho do ficheiro; 2 fotos não partilham ficheiro
                    CHECK (btrim(foto) <> '')
);

-- Para "fotos desta ocorrência" (detalhe e cartões do feed).
CREATE INDEX IF NOT EXISTS ix_incident_foto_incident ON incident_foto (incident_id);


-- ---------------------------------------------------------------------
-- 1b. Regra: no máximo 6 fotos por ocorrência
-- ---------------------------------------------------------------------
-- Um CHECK não consegue contar linhas, por isso é um trigger.
-- Código de erro check_violation, como se fosse um CHECK.
CREATE OR REPLACE FUNCTION fn_incident_foto_max()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    c_max   CONSTANT integer := 6;   -- Figma V2: "até 6 fotos"
    v_total integer;
BEGIN
    SELECT count(*) INTO v_total
      FROM incident_foto
     WHERE incident_id = NEW.incident_id
       AND id IS DISTINCT FROM NEW.id;   -- num UPDATE, não contar a própria foto

    IF v_total >= c_max THEN
        RAISE EXCEPTION 'A ocorrência % já tem % fotos (máximo %)', NEW.incident_id, v_total, c_max
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS tg_incident_foto_max ON incident_foto;
CREATE TRIGGER tg_incident_foto_max
    BEFORE INSERT OR UPDATE OF incident_id ON incident_foto
    FOR EACH ROW EXECUTE FUNCTION fn_incident_foto_max();


-- ---------------------------------------------------------------------
-- 2. Valores fixos: nenhum
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: 1 cidadão, 2 ocorrências e fotos "TESTE_…". As fotos
-- desaparecem com as ocorrências de teste (cascata).
DO $$
DECLARE
    v_reportada integer;
    v_cidadao   integer;
    v_autor     integer;
    v_inc1      integer;
    v_inc2      integer;
    f           incident_foto%ROWTYPE;
    n           integer;
BEGIN
    -- Limpeza inicial
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';   -- leva as fotos por cascata
    DELETE FROM users   WHERE name  LIKE 'TESTE\_%';

    -- Preparar
    SELECT id INTO v_reportada FROM state WHERE state = 'REPORTADA';
    SELECT id INTO v_cidadao   FROM roles  WHERE role  = 'CIDADAO';
    IF v_reportada IS NULL OR v_cidadao IS NULL THEN
        RAISE EXCEPTION 'V0 FALHOU: faltam estados ou roles — correr primeiro 01 a 07';
    END IF;
    INSERT INTO users (name, email, password, role_id)
    VALUES ('TESTE_Autor', 'autor@teste.invalid', 'hash', v_cidadao) RETURNING id INTO v_autor;
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Inc1', -8.444, 40.574, v_reportada, v_autor) RETURNING id INTO v_inc1;
    INSERT INTO incident (title, x, y, state_id, reporter_user_id)
    VALUES ('TESTE_Inc2', -8.444, 40.574, v_reportada, v_autor) RETURNING id INTO v_inc2;
    RAISE NOTICE 'V0 OK: dados de apoio criados (ocorrências %, %)', v_inc1, v_inc2;

    -- V1: foto válida é aceite
    INSERT INTO incident_foto (incident_id, foto) VALUES (v_inc1, 'TESTE_fotos/1.jpg')
    RETURNING * INTO f;
    RAISE NOTICE 'V1 OK: foto válida aceite (id %)', f.id;

    -- V2: até 6 fotos na mesma ocorrência são aceites
    INSERT INTO incident_foto (incident_id, foto)
    SELECT v_inc1, 'TESTE_fotos/' || i || '.png' FROM generate_series(2, 6) AS i;
    SELECT count(*) INTO n FROM incident_foto WHERE incident_id = v_inc1;
    IF n <> 6 THEN
        RAISE EXCEPTION 'V2 FALHOU: esperava 6 fotos, há %', n;
    END IF;
    RAISE NOTICE 'V2 OK: 6 fotos na mesma ocorrência aceites';

    -- V3: a 7.ª foto é recusada (trigger)
    BEGIN
        INSERT INTO incident_foto (incident_id, foto) VALUES (v_inc1, 'TESTE_fotos/7.jpg');
        RAISE EXCEPTION 'V3 FALHOU: aceitou a 7.ª foto';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V3 OK: 7.ª foto recusada';
    END;

    -- V4: mudar uma foto para uma ocorrência que já tem 6 é recusado (trigger no UPDATE)
    INSERT INTO incident_foto (incident_id, foto) VALUES (v_inc2, 'TESTE_fotos/inc2.jpg')
    RETURNING * INTO f;
    BEGIN
        UPDATE incident_foto SET incident_id = v_inc1 WHERE id = f.id;
        RAISE EXCEPTION 'V4 FALHOU: deixou passar uma foto para uma ocorrência com 6';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V4 OK: mover foto para ocorrência cheia recusado';
    END;

    -- V5: o mesmo ficheiro 2x é recusado (UNIQUE)
    BEGIN
        INSERT INTO incident_foto (incident_id, foto) VALUES (v_inc2, 'TESTE_fotos/1.jpg');
        RAISE EXCEPTION 'V5 FALHOU: aceitou foto repetida';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V5 OK: ficheiro repetido recusado';
    END;

    -- V6: foto vazia é recusada (CHECK) e NULL é recusado (NOT NULL)
    BEGIN
        INSERT INTO incident_foto (incident_id, foto) VALUES (v_inc2, '  ');
        RAISE EXCEPTION 'V6 FALHOU: aceitou foto vazia';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V6 OK: foto vazia recusada';
    END;
    BEGIN
        INSERT INTO incident_foto (incident_id, foto) VALUES (v_inc2, NULL);
        RAISE EXCEPTION 'V6 FALHOU: aceitou foto NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V6 OK: foto NULL recusada';
    END;

    -- V7: ocorrência que não existe é recusada (chave estrangeira)
    BEGIN
        INSERT INTO incident_foto (incident_id, foto) VALUES (-1, 'TESTE_fotos/orfa.jpg');
        RAISE EXCEPTION 'V7 FALHOU: aceitou incident_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V7 OK: incident_id inexistente recusado';
    END;

    -- V8: o id não pode ser escrito à mão
    BEGIN
        INSERT INTO incident_foto (id, incident_id, foto) VALUES (999, v_inc2, 'TESTE_fotos/id.jpg');
        RAISE EXCEPTION 'V8 FALHOU: aceitou id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V8 OK: id escrito à mão recusado';
    END;

    -- V9: apagar a ocorrência apaga as suas fotos (cascata)
    DELETE FROM incident WHERE id = v_inc1;
    SELECT count(*) INTO n FROM incident_foto WHERE incident_id = v_inc1;
    IF n <> 0 THEN
        RAISE EXCEPTION 'V9 FALHOU: ficaram % fotos de uma ocorrência apagada', n;
    END IF;
    RAISE NOTICE 'V9 OK: apagar a ocorrência apagou as suas fotos';

    -- Limpeza final
    DELETE FROM incident WHERE title LIKE 'TESTE\_%';
    DELETE FROM users   WHERE name  LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '11_incident_foto: tudo OK' AS resultado,
       (SELECT count(*) FROM incident_foto)                           AS fotos,
       (SELECT count(*) FROM incident_foto WHERE foto  LIKE 'TESTE\_%')
     + (SELECT count(*) FROM incident      WHERE title LIKE 'TESTE\_%')
     + (SELECT count(*) FROM users        WHERE name  LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
