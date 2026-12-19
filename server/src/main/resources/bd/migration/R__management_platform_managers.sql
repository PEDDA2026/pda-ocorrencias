-- Gestão dos gestores da plataforma (PEDDA-84).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

DROP FUNCTION IF EXISTS fn_platform_managers(text, integer, integer);
DROP FUNCTION IF EXISTS pr_create_platform_manager(varchar, varchar, text);

CREATE OR REPLACE FUNCTION fn_platform_managers(
    p_text   text DEFAULT NULL,
    p_limit  integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id    integer,
    name  varchar(100),
    email varchar(254),
    total bigint
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        u.id,
        u.name,
        u.email,
        count(*) OVER ()::bigint AS total
    FROM users u
    INNER JOIN roles r ON r.id = u.role_id
    WHERE r.role = 'GESTOR_PLATAFORMA'
      AND NOT u.is_deleted
      AND (
          NULLIF(btrim(p_text), '') IS NULL
          OR u.name  ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
          OR u.email ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
      )
    ORDER BY lower(u.name) ASC, u.id ASC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
$$;

-- As regras da conta são as do registo (pr_register_user); só muda o papel, na mesma transação.
CREATE OR REPLACE FUNCTION pr_create_platform_manager(
    p_name          varchar(100),
    p_email         varchar(254),
    p_password_hash text
)
RETURNS TABLE (
    id    integer,
    name  varchar(100),
    email varchar(254)
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_user_id integer;
    v_role_id integer;
BEGIN
    SELECT r.id INTO v_role_id
      FROM roles r
     WHERE r.role = 'GESTOR_PLATAFORMA';

    IF v_role_id IS NULL THEN
        RAISE EXCEPTION 'Papel GESTOR_PLATAFORMA não configurado na base de dados.'
            USING ERRCODE = 'PD500';
    END IF;

    SELECT created.id INTO v_user_id
      FROM pr_register_user(p_name, p_email, p_password_hash) created;

    RETURN QUERY
    UPDATE users u
       SET role_id = v_role_id
     WHERE u.id = v_user_id
    RETURNING u.id, u.name, u.email;
END;
$$;
