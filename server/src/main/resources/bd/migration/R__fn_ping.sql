-- Função mínima de diagnóstico para validar a ligação à base de dados (ping-pong).
-- Migração repetível (R__): o Flyway reaplica automaticamente sempre que o conteúdo mudar.

CREATE OR REPLACE FUNCTION fn_ping()
RETURNS TEXT
LANGUAGE sql
AS $$
    SELECT 'pong'::TEXT;
$$;
