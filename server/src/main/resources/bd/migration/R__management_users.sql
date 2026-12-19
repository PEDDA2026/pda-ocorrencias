-- Gestão dos utilizadores pelo gestor da plataforma (PEDDA-81).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

DROP FUNCTION IF EXISTS fn_management_users(text, integer, integer);
DROP FUNCTION IF EXISTS fn_management_user_incidents(integer, integer, integer);
DROP FUNCTION IF EXISTS pr_edit_citizen(integer, varchar, varchar, text);

-- Todas as contas não apagadas. incidents_count inclui as ocorrências removidas.
CREATE OR REPLACE FUNCTION fn_management_users(
    p_text   text DEFAULT NULL,
    p_limit  integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id                      integer,
    name                    varchar(100),
    email                   varchar(254),
    role                    varchar(30),
    is_blocked              boolean,
    entity_id               integer,
    entity_name             varchar(150),
    incidents_count         bigint,
    removed_incidents_count bigint,
    total                   bigint
)
LANGUAGE sql
STABLE
AS $$
    WITH user_page AS (
        SELECT
            u.id,
            u.name,
            u.email,
            u.role_id,
            u.is_blocked,
            u.entity_id,
            count(*) OVER ()::bigint AS total
        FROM users u
        WHERE NOT u.is_deleted
          AND (
              NULLIF(btrim(p_text), '') IS NULL
              OR u.name  ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
              OR u.email ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
          )
        ORDER BY lower(u.name) ASC, u.id ASC
        LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
        OFFSET GREATEST(COALESCE(p_offset, 0), 0)
    )
    SELECT
        p.id,
        p.name,
        p.email,
        r.role,
        p.is_blocked,
        p.entity_id,
        e.name AS entity_name,
        counts.total AS incidents_count,
        counts.removed AS removed_incidents_count,
        p.total
    FROM user_page p
    INNER JOIN roles r ON r.id = p.role_id
    LEFT JOIN entity e ON e.id = p.entity_id
    CROSS JOIN LATERAL (
        SELECT
            count(*)::bigint AS total,
            count(*) FILTER (WHERE i.is_hidden)::bigint AS removed
        FROM incident i
        WHERE i.reporter_user_id = p.id
    ) counts
    ORDER BY lower(p.name) ASC, p.id ASC;
$$;

-- Ocorrências de uma conta, INCLUINDO as removidas: só para as rotas /management.
CREATE OR REPLACE FUNCTION fn_management_user_incidents(
    p_user_id integer,
    p_limit   integer DEFAULT 20,
    p_offset  integer DEFAULT 0
)
RETURNS TABLE (
    id    integer,
    total bigint
)
LANGUAGE plpgsql
STABLE
AS $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
          FROM users u
         WHERE u.id = p_user_id
           AND NOT u.is_deleted
    ) THEN
        RAISE EXCEPTION 'Utilizador não encontrado.'
            USING ERRCODE = 'PD404';
    END IF;

    RETURN QUERY
    SELECT
        i.id,
        count(*) OVER ()::bigint
    FROM incident i
    WHERE i.reporter_user_id = p_user_id
    ORDER BY i.date DESC, i.id DESC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
END;
$$;

-- Edita a conta de um cidadão; p_password_hash nulo mantém a password.
CREATE OR REPLACE FUNCTION pr_edit_citizen(
    p_user_id       integer,
    p_name          varchar(100),
    p_email         varchar(254),
    p_password_hash text DEFAULT NULL
)
RETURNS TABLE (
    id    integer,
    name  varchar(100),
    email varchar(254),
    role  varchar(30)
)
LANGUAGE plpgsql
AS $$
BEGIN
    -- O lock impede que a conta seja apagada a meio da edição.
    PERFORM 1
       FROM users u
      WHERE u.id = p_user_id
        AND u.role_id = (SELECT r.id FROM roles r WHERE r.role = 'CIDADAO')
        AND NOT u.is_deleted
        FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Cidadão não encontrado.'
            USING ERRCODE = 'PD404';
    END IF;

    IF p_password_hash IS NOT NULL THEN
        CALL pr_change_password(p_user_id, p_password_hash);
    END IF;

    RETURN QUERY
    SELECT * FROM pr_update_profile(p_user_id, p_name, p_email);
END;
$$;

CREATE OR REPLACE PROCEDURE pr_set_user_blocked(
    p_user_id    integer,
    p_is_blocked boolean
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role varchar(30);
BEGIN
    SELECT r.role INTO v_role
      FROM users u
      INNER JOIN roles r ON r.id = u.role_id
     WHERE u.id = p_user_id
       AND NOT u.is_deleted;

    IF v_role = 'GESTOR_PLATAFORMA' THEN
        RAISE EXCEPTION 'Não é possível bloquear um gestor da plataforma.'
            USING ERRCODE = 'PD403';
    END IF;

    UPDATE users u
       SET is_blocked = p_is_blocked
     WHERE u.id = p_user_id
       AND NOT u.is_deleted;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Utilizador não encontrado.'
            USING ERRCODE = 'PD404';
    END IF;
END;
$$;
