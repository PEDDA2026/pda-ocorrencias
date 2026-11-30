-- função mínima de diagnotisco para validar a nossa ligação à base de dados, ping-pong
-- É criada no schema ativo do search_path (configurado por PDA_DB_SCHEMA).

CREATE OR REPLACE FUNCTION fn_ping()
RETURNS TEXT
LANGUAGE sql
AS $$
    SELECT 'pong'::TEXT;
$$;
