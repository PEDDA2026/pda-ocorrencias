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