-- Funções e procedures da área de utilizadores / autenticação.
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

CREATE OR REPLACE FUNCTION pr_register_user(
    p_name          varchar(100),
    p_email         varchar(254),
    p_password_hash text
)
RETURNS TABLE (
    id    integer,
    name  varchar(100),
    email varchar(254),
    role  varchar(30)
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_name    text := btrim(p_name);
    v_email   text := lower(btrim(p_email));
    v_role_id integer;
BEGIN
    IF v_name IS NULL OR v_name = '' OR char_length(v_name) > 100 THEN
        RAISE EXCEPTION 'O nome é inválido.'
            USING ERRCODE = 'PD400';
    END IF;

    IF v_email IS NULL
       OR v_email = ''
       OR char_length(v_email) > 254
       OR v_email !~ '^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$' THEN
        RAISE EXCEPTION 'O endereço de email não é válido.'
            USING ERRCODE = 'PD400';
    END IF;

    IF p_password_hash IS NULL OR btrim(p_password_hash) = '' THEN
        RAISE EXCEPTION 'A password é obrigatória.'
            USING ERRCODE = 'PD400';
    END IF;

    -- Check for duplicate email addresses.
    IF EXISTS (
        SELECT 1
        FROM users u
        WHERE lower(u.email) = v_email
    ) THEN
        RAISE EXCEPTION 'Já existe uma conta registada com este email.'
            USING ERRCODE = 'PD409';
    END IF;

    -- Public registration always creates a citizen.
    SELECT r.id INTO v_role_id
    FROM roles r
    WHERE r.role = 'CIDADAO';

    IF v_role_id IS NULL THEN
        RAISE EXCEPTION 'Role CIDADAO não configurado na base de dados.'
            USING ERRCODE = 'PD500';
    END IF;

    RETURN QUERY
    INSERT INTO users (name, email, password, entity_id, role_id)
    VALUES (v_name, v_email, p_password_hash, NULL, v_role_id)
    RETURNING users.id, users.name, users.email, 'CIDADAO'::varchar(30);

EXCEPTION
    WHEN unique_violation THEN
        RAISE EXCEPTION 'Já existe uma conta registada com este email.'
            USING ERRCODE = 'PD409';
END;
$$;


-- Retrieves the account credentials required for authentication.
CREATE OR REPLACE FUNCTION fn_login_account(
    p_email varchar(254)
)
RETURNS TABLE (
    id            integer,
    name          varchar(100),
    email         varchar(254),
    password_hash text
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        u.id,
        u.name,
        u.email,
        u.password
    FROM users u
    WHERE lower(u.email) = lower(btrim(p_email));
$$;

-- Checks whether an account is active and allowed to access the application.
CREATE OR REPLACE FUNCTION fn_conta_ativa(p_user_id integer)
RETURNS boolean
LANGUAGE sql
STABLE
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM users u
        LEFT JOIN entity e ON e.id = u.entity_id
        WHERE u.id = p_user_id
          AND NOT u.is_blocked
          AND NOT u.is_deleted
          AND NOT COALESCE(e.is_blocked, false)
    );
$$;


-- Retrieves the authenticated user's profile.
CREATE OR REPLACE FUNCTION fn_user_profile(p_user_id integer)
RETURNS TABLE (
    id    integer,
    name  varchar(100),
    email varchar(254),
    role  varchar(30)
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        u.id,
        u.name,
        u.email,
        r.role
    FROM users u
    INNER JOIN roles r ON r.id = u.role_id
    WHERE u.id = p_user_id
      AND NOT u.is_deleted;
$$;


-- Retrieves the current password hash for password-change verification on the server.
CREATE OR REPLACE FUNCTION fn_user_password_hash(p_user_id integer)
RETURNS text
LANGUAGE sql
STABLE
AS $$
    SELECT u.password
    FROM users u
    WHERE u.id = p_user_id
      AND NOT u.is_deleted;
$$;


-- Updates name and email of the authenticated user.
CREATE OR REPLACE FUNCTION pr_update_profile(
    p_user_id integer,
    p_name    varchar(100),
    p_email   varchar(254)
)
RETURNS TABLE (
    id    integer,
    name  varchar(100),
    email varchar(254),
    role  varchar(30)
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_name  text := btrim(p_name);
    v_email text := lower(btrim(p_email));
BEGIN
    IF v_name IS NULL OR v_name = '' OR char_length(v_name) > 100 THEN
        RAISE EXCEPTION 'O nome é inválido.'
            USING ERRCODE = 'PD400';
    END IF;

    IF v_email IS NULL
       OR v_email = ''
       OR char_length(v_email) > 254
       OR v_email !~ '^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$' THEN
        RAISE EXCEPTION 'O endereço de email não é válido.'
            USING ERRCODE = 'PD400';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM users u
        WHERE u.id = p_user_id
          AND NOT u.is_deleted
    ) THEN
        RAISE EXCEPTION 'Conta não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    IF EXISTS (
        SELECT 1
        FROM users u
        WHERE lower(u.email) = v_email
          AND u.id <> p_user_id
    ) THEN
        RAISE EXCEPTION 'Já existe uma conta registada com este email.'
            USING ERRCODE = 'PD409';
    END IF;

    UPDATE users u
       SET name  = v_name,
           email = v_email
     WHERE u.id = p_user_id;

    RETURN QUERY
    SELECT
        u.id,
        u.name,
        u.email,
        r.role
    FROM users u
    INNER JOIN roles r ON r.id = u.role_id
    WHERE u.id = p_user_id;

EXCEPTION
    WHEN unique_violation THEN
        RAISE EXCEPTION 'Já existe uma conta registada com este email.'
            USING ERRCODE = 'PD409';
END;
$$;


-- Replaces the password hash after the server verified the current password.
CREATE OR REPLACE PROCEDURE pr_change_password(
    p_user_id       integer,
    p_password_hash text
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_password_hash IS NULL OR btrim(p_password_hash) = '' THEN
        RAISE EXCEPTION 'A password é obrigatória.'
            USING ERRCODE = 'PD400';
    END IF;

    UPDATE users u
       SET password = p_password_hash
     WHERE u.id = p_user_id
       AND NOT u.is_deleted;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Conta não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;
END;
$$;


-- Anonymizes and soft-deletes an account (RGPD) while keeping its incidents
-- and removing alert areas, notifications, and registered push devices in the same transaction.
CREATE OR REPLACE PROCEDURE pr_delete_account(
    p_user_id integer
)
LANGUAGE plpgsql
AS $$
BEGIN
    UPDATE users u
       SET name       = 'Utilizador apagado',
           email      = 'apagado-' || p_user_id || '@pda.invalid',
           password   = NULL,
           is_deleted = true
     WHERE u.id = p_user_id
       AND NOT u.is_deleted;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Conta não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    DELETE FROM notification_place np
     WHERE np.user_id = p_user_id;

    DELETE FROM device d
     WHERE d.user_id = p_user_id;

    IF to_regclass(format('%I.notification', current_schema())) IS NOT NULL THEN
        EXECUTE format('DELETE FROM %I.notification WHERE user_id = $1', current_schema())
          USING p_user_id;
    END IF;
END;
$$;