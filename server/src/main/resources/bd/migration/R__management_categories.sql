-- Gestão das categorias pelo gestor da plataforma (PEDDA-82).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

DROP FUNCTION IF EXISTS pr_create_category(varchar, integer);
DROP FUNCTION IF EXISTS pr_edit_category(integer, varchar, integer);

-- Regras do nome e do raio, comuns a criar e editar.
CREATE OR REPLACE FUNCTION fn_check_category_fields(
    p_name   text,
    p_radius integer
)
RETURNS void
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_name IS NULL OR btrim(p_name) = '' OR char_length(btrim(p_name)) > 100 THEN
        RAISE EXCEPTION 'O nome da categoria é obrigatório e não pode ter mais de 100 caracteres.'
            USING ERRCODE = 'PD400';
    END IF;

    IF p_radius IS NULL OR p_radius NOT BETWEEN 100 AND 100000 THEN
        RAISE EXCEPTION 'O raio tem de estar entre 100 e 100000 metros.'
            USING ERRCODE = 'PD400';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION pr_create_category(
    p_name   varchar(100),
    p_radius integer
)
RETURNS TABLE (
    id     integer,
    name   varchar(100),
    radius integer
)
LANGUAGE plpgsql
AS $$
BEGIN
    PERFORM fn_check_category_fields(p_name, p_radius);

    RETURN QUERY
    INSERT INTO category AS c (category, radius)
    VALUES (btrim(p_name), p_radius)
    RETURNING c.id, c.category, c.radius;
END;
$$;

CREATE OR REPLACE FUNCTION pr_edit_category(
    p_category_id integer,
    p_name        varchar(100),
    p_radius      integer
)
RETURNS TABLE (
    id     integer,
    name   varchar(100),
    radius integer
)
LANGUAGE plpgsql
AS $$
BEGIN
    PERFORM fn_check_category_fields(p_name, p_radius);

    RETURN QUERY
    UPDATE category c
       SET category = btrim(p_name),
           radius   = p_radius
     WHERE c.id = p_category_id
    RETURNING c.id, c.category, c.radius;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Categoria não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;
END;
$$;
