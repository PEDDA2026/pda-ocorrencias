-- =====================================================================
-- 00_MODELO.sql — MODELO para cada tabela nova (NÃO CORRER)
-- =====================================================================
-- Como usar:
--   1. Copiar para NN_<tabela>.sql (NN = próximo número; uma tabela só
--      pode apontar para tabelas com número mais baixo).
--   2. Trocar "exemplo" pelo nome da tabela e as colunas pelas do
--      DIAGRAMA DE BD do Drive (3_diagrama_base_de_dados), À LETRA:
--      mesmos nomes (inglês) e só as colunas que lá estão. As regras
--      (NOT NULL, UNIQUE, CHECK, triggers) vêm da PEDDA-18 e não
--      acrescentam colunas. Antes de começar, confirmar a versão atual
--      do diagrama (os colegas editam-no).
--   3. Manter as 5 partes abaixo, pela mesma ordem. Apagar os testes
--      que não se aplicam e acrescentar um por cada regra nova.
--   4. Acrescentar a linha da tabela nova ao README.md.
--
-- Regras do método:
--   - Sem BEGIN;/COMMIT; (um erro a meio deixa a ligação presa em
--     "current transaction is aborted" → corrigir com ROLLBACK;).
--   - Tem de poder correr-se 2 vezes seguidas sem erro.
--   - Dados de teste: texto a começar por "TESTE_", para a limpeza só
--     apagar esses. Limpeza no início e no fim do bloco DO.
--   - Cada regra da tabela (NOT NULL, UNIQUE, CHECK, chave estrangeira,
--     tamanho, id automático) tem um teste que prova que ela recusa.
--   - Comentários em português a dizer o QUÊ e o PORQUÊ.
-- =====================================================================
-- Cabeçalho a copiar para cada script:
--
-- NN_<tabela>.sql — tabela <tabela> (diagrama de BD; PEDDA-18)
-- O que é: <uma ou duas frases sobre o que a tabela guarda>.
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, <data/hora>):
--     <tabela>: id (PK), ...
-- Depende de: <tabelas para onde aponta, ou "nenhuma">.
-- Resultado esperado: a última consulta mostra "NN_<tabela>: tudo OK".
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
-- Um comentário por coluna quando não for óbvio.
CREATE TABLE IF NOT EXISTS exemplo (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- gerado pela BD, nunca à mão
    name        varchar(100) NOT NULL UNIQUE,                       -- obrigatório e único
    role_id     integer NOT NULL REFERENCES roles (id),              -- chave estrangeira obrigatória
    entity_id   integer REFERENCES entity (id)                      -- chave estrangeira opcional
                    ON DELETE CASCADE,                              --   (cascata: decisão da PEDDA-18)
    radius      integer NOT NULL
                    CHECK (radius BETWEEN 100 AND 100000),          -- regra de valores
    is_active   boolean NOT NULL DEFAULT true,                      -- valor por omissão
    date        timestamptz NOT NULL DEFAULT now()                  -- datas sempre com fuso
);


-- ---------------------------------------------------------------------
-- 2. Valores fixos (só tabelas de catálogo: role, state…)
-- ---------------------------------------------------------------------
-- Na versão final passam para as sementes (PEDDA-19).
-- ON CONFLICT DO NOTHING → pode correr-se 2 vezes.
-- INSERT INTO exemplo (name, ...) VALUES (...), (...)
-- ON CONFLICT (name) DO NOTHING;


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- As mensagens "Vn OK" aparecem no separador Messages do DbGate.
-- Padrão de um teste que tem de ser RECUSADO:
--     BEGIN
--         INSERT ... (valor inválido);
--         RAISE EXCEPTION 'Vn FALHOU: aceitou ...';
--     EXCEPTION WHEN <código do erro> THEN
--         RAISE NOTICE 'Vn OK: ... recusado';
--     END;
-- Códigos de erro mais usados:
--     not_null_violation            campo obrigatório vazio
--     unique_violation              valor repetido
--     check_violation               falha um CHECK
--     foreign_key_violation         aponta para um id que não existe
--     string_data_right_truncation  texto maior que o varchar(n)
--     generated_always              id escrito à mão
DO $$
DECLARE
    v_role integer;      -- ids de que os testes precisam
    r       exemplo%ROWTYPE;
BEGIN
    -- Limpeza inicial (restos de uma execução anterior)
    DELETE FROM exemplo WHERE name LIKE 'TESTE\_%';

    -- Preparar: ir buscar ids existentes às tabelas de que depende
    -- (a tabela `user` do diagrama chama-se users: `user` é palavra reservada)
    SELECT id INTO v_role FROM roles WHERE role = 'CIDADAO';

    -- V1: registo válido é aceite e recebe os valores por omissão
    INSERT INTO exemplo (name, role_id, radius)
    VALUES ('TESTE_valido', v_role, 500)
    RETURNING * INTO r;
    IF r.id IS NULL OR r.is_active IS DISTINCT FROM true OR r.date IS NULL THEN
        RAISE EXCEPTION 'V1 FALHOU: valores por omissão errados (%)', r;
    END IF;
    RAISE NOTICE 'V1 OK: registo válido aceite (id %)', r.id;

    -- V2: NOT NULL
    BEGIN
        INSERT INTO exemplo (name, role_id, radius) VALUES (NULL, v_role, 500);
        RAISE EXCEPTION 'V2 FALHOU: aceitou name NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V2 OK: name NULL recusado';
    END;

    -- V3: UNIQUE
    BEGIN
        INSERT INTO exemplo (name, role_id, radius) VALUES ('TESTE_valido', v_role, 500);
        RAISE EXCEPTION 'V3 FALHOU: aceitou name repetido';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V3 OK: name repetido recusado';
    END;

    -- V4: CHECK (testar os dois limites de fora)
    BEGIN
        INSERT INTO exemplo (name, role_id, radius) VALUES ('TESTE_raio', v_role, 99);
        RAISE EXCEPTION 'V4 FALHOU: aceitou radius = 99';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V4 OK: radius abaixo do mínimo recusado';
    END;

    -- V5: chave estrangeira para um id que não existe
    BEGIN
        INSERT INTO exemplo (name, role_id, radius) VALUES ('TESTE_fk', -1, 500);
        RAISE EXCEPTION 'V5 FALHOU: aceitou role_id inexistente';
    EXCEPTION WHEN foreign_key_violation THEN
        RAISE NOTICE 'V5 OK: role_id inexistente recusado';
    END;

    -- V6: tamanho do texto
    BEGIN
        INSERT INTO exemplo (name, role_id, radius)
        VALUES ('TESTE_' || repeat('X', 100), v_role, 500);
        RAISE EXCEPTION 'V6 FALHOU: aceitou name com mais de 100 caracteres';
    EXCEPTION WHEN string_data_right_truncation THEN
        RAISE NOTICE 'V6 OK: name demasiado longo recusado';
    END;

    -- V7: id automático
    BEGIN
        INSERT INTO exemplo (id, name, role_id, radius) VALUES (999, 'TESTE_id', v_role, 500);
        RAISE EXCEPTION 'V7 FALHOU: aceitou id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V7 OK: id escrito à mão recusado';
    END;

    -- Limpeza final: apagar os dados de teste
    DELETE FROM exemplo WHERE name LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '00_exemplo: tudo OK' AS resultado,
       (SELECT count(*) FROM exemplo)                          AS registos,
       (SELECT count(*) FROM exemplo WHERE name LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
