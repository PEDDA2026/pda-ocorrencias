-- =====================================================================
-- 00_schema_dev.sql — criar o schema "dev"
-- =====================================================================
-- O que é: um schema (uma "pasta" dentro da BD) só para desenvolvimento
-- e testes. As tabelas dos scripts 01…NN ficam aqui, separadas do
-- "public", onde mais tarde fica o esquema a sério.
--
-- Como os outros scripts o usam: cada um começa com
--     SET search_path TO dev;
-- e por isso cria e procura as tabelas, funções e triggers em dev.
-- Não é preciso escrever "dev." antes dos nomes.
--
-- Corre-se UMA vez (pode correr-se 2x: IF NOT EXISTS).
-- Se der "permission denied for database", o utilizador da BD não pode
-- criar schemas: é preciso pedir a quem gere a BD da UA
--     GRANT CREATE ON DATABASE <bd> TO <utilizador>;
-- ou que crie o schema dev com o nosso utilizador como dono.
--
-- Resultado esperado: a última consulta mostra "00_schema_dev: tudo OK".
-- =====================================================================

CREATE SCHEMA IF NOT EXISTS dev;

-- Confirmação: o schema existe e de quem é
SELECT '00_schema_dev: tudo OK' AS resultado,
       nspname                  AS schema,
       pg_get_userbyid(nspowner) AS dono
  FROM pg_namespace
 WHERE nspname = 'dev';

-- Para apagar TUDO o que está em dev e recomeçar do zero (apaga dados!):
-- DROP SCHEMA dev CASCADE;
-- CREATE SCHEMA dev;
