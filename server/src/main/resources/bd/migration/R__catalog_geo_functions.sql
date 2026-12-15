-- Funções de leitura do catálogo de categorias e listas geo em cascata (PEDDA-22 / PEDDA-92).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Lista todas as categorias de ocorrências.
CREATE OR REPLACE FUNCTION fn_categories()
RETURNS TABLE (
    id     integer,
    name   varchar(100),
    radius integer
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        c.id,
        c.category,
        c.radius
    FROM category c
    ORDER BY c.id;
$$;


-- Lista todos os distritos (incluindo ilhas dos Açores e Madeira — decisão O) ordenados por nome.
CREATE OR REPLACE FUNCTION fn_distritos()
RETURNS TABLE (
    id   char(2),
    name varchar(100)
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        d.id,
        d.name
    FROM distrito d
    ORDER BY d.name, d.id;
$$;


-- Lista os concelhos de um distrito ordenados por nome. Devolve PD404 se o distrito não existir.
CREATE OR REPLACE FUNCTION fn_concelhos(p_distrito_id text)
RETURNS TABLE (
    id   char(4),
    name varchar(100)
)
LANGUAGE plpgsql
STABLE
AS $$
DECLARE
    v_distrito_id text := btrim(p_distrito_id);
BEGIN
    IF v_distrito_id IS NULL OR v_distrito_id = '' THEN
        RAISE EXCEPTION 'O identificador do distrito é obrigatório.'
            USING ERRCODE = 'PD400';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM distrito d
        WHERE d.id = v_distrito_id
    ) THEN
        RAISE EXCEPTION 'Distrito não encontrado.'
            USING ERRCODE = 'PD404';
    END IF;

    RETURN QUERY
    SELECT
        c.id,
        c.name
    FROM concelho c
    WHERE c.distrito_id = v_distrito_id
    ORDER BY c.name, c.id;
END;
$$;


-- Lista as freguesias de um concelho ordenadas por nome. Devolve PD404 se o concelho não existir.
CREATE OR REPLACE FUNCTION fn_freguesias(p_concelho_id text)
RETURNS TABLE (
    id   varchar(6),
    name varchar(100)
)
LANGUAGE plpgsql
STABLE
AS $$
DECLARE
    v_concelho_id text := btrim(p_concelho_id);
BEGIN
    IF v_concelho_id IS NULL OR v_concelho_id = '' THEN
        RAISE EXCEPTION 'O identificador do concelho é obrigatório.'
            USING ERRCODE = 'PD400';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM concelho c
        WHERE c.id = v_concelho_id
    ) THEN
        RAISE EXCEPTION 'Concelho não encontrado.'
            USING ERRCODE = 'PD404';
    END IF;

    RETURN QUERY
    SELECT
        f.id,
        f.name
    FROM freguesia f
    WHERE f.concelho_id = v_concelho_id
    ORDER BY f.name, f.id;
END;
$$;
