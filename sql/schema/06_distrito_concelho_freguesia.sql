-- =====================================================================
-- 06_distrito_concelho_freguesia.sql — limites administrativos
-- (diagrama de BD; PEDDA-14 / PEDDA-18)
-- =====================================================================
-- O que é: distritos → concelhos → freguesias de Portugal. A ocorrência
-- (incident), a área de atuação da entidade (area_operation) e as áreas
-- de alerta do cidadão (notification_place) apontam para freguesia.
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     distrito:  id (PK), name
--     concelho:  id (PK), name, distrito_id (FK)
--     freguesia: id (PK), name, concelho_id (FK)
--
-- Este script só CRIA as tabelas. Os dados reais (todas as freguesias)
-- são carregados pela PEDDA-14. Por isso os ids NÃO são automáticos:
-- vêm dos dados carregados (ex.: código oficial DICOFRE).
--
-- Cascatas: NENHUMA. Os limites administrativos não se apagam; se
-- alguém tentar apagar um distrito com concelhos (ou um concelho com
-- freguesias), a BD recusa.
--
-- Depende de: nenhuma.
--
-- Resultado esperado: a última consulta mostra
-- "06_distrito_concelho_freguesia: tudo OK".
-- Se uma validação falhar, o script para com "Vn FALHOU: ..." e nada
-- do que a validação fez fica na BD (o bloco DO é desfeito inteiro).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema: tudo o que este script cria/usa fica no schema dev
-- ---------------------------------------------------------------------
-- (criado pelo 00_schema_dev.sql; correr esse primeiro)
SET search_path TO dev;


-- ---------------------------------------------------------------------
-- 1. Criar as tabelas (de cima para baixo)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS distrito (
    id   integer PRIMARY KEY,               -- vem dos dados carregados (PEDDA-14)
    name varchar(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS concelho (
    id          integer PRIMARY KEY,
    name        varchar(100) NOT NULL,
    distrito_id integer NOT NULL REFERENCES distrito (id)
);

CREATE TABLE IF NOT EXISTS freguesia (
    id          integer PRIMARY KEY,
    name        varchar(150) NOT NULL,      -- há nomes longos ("União das freguesias de …")
    concelho_id integer NOT NULL REFERENCES concelho (id)
);

-- Para os seletores em cascata (distrito → concelhos → freguesias).
CREATE INDEX IF NOT EXISTS ix_concelho_distrito  ON concelho  (distrito_id);
CREATE INDEX IF NOT EXISTS ix_freguesia_concelho ON freguesia (concelho_id);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: carregados pela PEDDA-14 (não por este script)
-- ---------------------------------------------------------------------


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: ids a partir de 900001 e name a começar por "TESTE_",
-- para não se confundirem com dados reais. Limpeza de baixo para cima
-- (freguesia → concelho → distrito), no início e no fim.
DO $$
BEGIN
    DELETE FROM freguesia WHERE name LIKE 'TESTE\_%';
    DELETE FROM concelho  WHERE name LIKE 'TESTE\_%';
    DELETE FROM distrito  WHERE name LIKE 'TESTE\_%';

    -- V1: distrito → concelho → freguesia válidos são aceites
    INSERT INTO distrito  (id, name)              VALUES (900001, 'TESTE_Distrito');
    INSERT INTO concelho  (id, name, distrito_id) VALUES (900001, 'TESTE_Concelho', 900001);
    INSERT INTO freguesia (id, name, concelho_id) VALUES (900001, 'TESTE_Freguesia', 900001);
    RAISE NOTICE 'V1 OK: distrito, concelho e freguesia válidos aceites';

    -- V2: id repetido é recusado (chave primária)
    BEGIN
        INSERT INTO freguesia (id, name, concelho_id) VALUES (900001, 'TESTE_Outra', 900001);
        RAISE EXCEPTION 'V2 FALHOU: aceitou id de freguesia repetido';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V2 OK: id repetido recusado';
    END;

    -- V3: concelho de um distrito que não existe é recusado (chave estrangeira)
    BEGIN
        INSERT INTO concelho (id, name, distrito_id) VALUES (900002, 'TESTE_ConcX', -1);
        RAISE EXCEPTION 'V3 FALHOU: aceitou distrito_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V3 OK: distrito_id inexistente recusado';
    END;

    -- V4: freguesia de um concelho que não existe é recusada (chave estrangeira)
    BEGIN
        INSERT INTO freguesia (id, name, concelho_id) VALUES (900002, 'TESTE_FregX', -1);
        RAISE EXCEPTION 'V4 FALHOU: aceitou concelho_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V4 OK: concelho_id inexistente recusado';
    END;

    -- V5: campos obrigatórios (NOT NULL)
    BEGIN
        INSERT INTO freguesia (id, name, concelho_id) VALUES (900003, NULL, 900001);
        RAISE EXCEPTION 'V5 FALHOU: aceitou name NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V5 OK: name NULL recusado';
    END;
    BEGIN
        INSERT INTO freguesia (id, name, concelho_id) VALUES (900003, 'TESTE_SemConc', NULL);
        RAISE EXCEPTION 'V5 FALHOU: aceitou freguesia sem concelho';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V5 OK: freguesia sem concelho recusada';
    END;

    -- V6: apagar um concelho com freguesias é recusado (sem cascata)
    BEGIN
        DELETE FROM concelho WHERE id = 900001;
        RAISE EXCEPTION 'V6 FALHOU: deixou apagar um concelho com freguesias';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V6 OK: apagar concelho com freguesias recusado';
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
SELECT '06_distrito_concelho_freguesia: tudo OK' AS resultado,
       (SELECT count(*) FROM distrito)  AS distritos,
       (SELECT count(*) FROM concelho)  AS concelhos,
       (SELECT count(*) FROM freguesia) AS freguesias,
       (SELECT count(*) FROM distrito  WHERE name LIKE 'TESTE\_%')
     + (SELECT count(*) FROM concelho  WHERE name LIKE 'TESTE\_%')
     + (SELECT count(*) FROM freguesia WHERE name LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
