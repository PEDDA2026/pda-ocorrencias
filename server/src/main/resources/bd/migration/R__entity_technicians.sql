-- Funções e procedures de gestão de técnicos e membros da entidade (PEDDA-60).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

DROP FUNCTION IF EXISTS fn_entity_technicians(integer, text, text, integer, integer);
DROP FUNCTION IF EXISTS fn_entity_technician_counts(integer);
DROP FUNCTION IF EXISTS fn_technician_detail(integer, integer);
DROP FUNCTION IF EXISTS fn_technician_assigned_incidents(integer, integer);
DROP FUNCTION IF EXISTS fn_technician_responses(integer, integer);
DROP FUNCTION IF EXISTS pr_create_member(integer, varchar, varchar, varchar, text);
DROP FUNCTION IF EXISTS pr_edit_member(integer, varchar, integer, varchar, varchar, text);

-- ---------------------------------------------------------------------
-- Listagem de técnicos da entidade com contagens (total, disponíveis, no terreno)
-- "No terreno" = tem pelo menos uma ocorrência não oculta atribuída em
-- 'TÉCNICO ATRIBUÍDO' ou 'EM ANÁLISE'.
-- ---------------------------------------------------------------------

CREATE OR REPLACE FUNCTION fn_entity_technicians(
    p_entity_id integer,
    p_text      text DEFAULT NULL,
    p_filter    text DEFAULT 'ALL',
    p_limit     integer DEFAULT 20,
    p_offset    integer DEFAULT 0
)
RETURNS TABLE (
    id             integer,
    name           varchar(100),
    email          varchar(254),
    in_field       boolean,
    assigned_count bigint,
    open_count     bigint,
    total          bigint,
    available      bigint,
    in_field_total bigint,
    filtered_total bigint
)
LANGUAGE sql
STABLE
AS $$
    WITH entity_technicians AS (
        SELECT
            u.id,
            u.name,
            u.email,
            count(i.id)::bigint AS assigned_count,
            count(i.id) FILTER (WHERE upper(s.state) <> 'FECHADA')::bigint AS open_count,
            COALESCE(
                bool_or(s.state IN ('TÉCNICO ATRIBUÍDO', 'EM ANÁLISE')),
                false
            ) AS in_field
        FROM users u
        INNER JOIN roles r ON r.id = u.role_id
        LEFT JOIN assignedTechnician a ON a.assigned_technician_id = u.id
        LEFT JOIN incident i
            ON i.id = a.incident_id
           AND NOT i.is_hidden
        LEFT JOIN state s ON s.id = i.state_id
        WHERE u.entity_id = p_entity_id
          AND r.role = 'TECNICO'
          AND NOT u.is_deleted
        GROUP BY u.id, u.name, u.email
    ),
    with_entity_counts AS (
        SELECT
            t.id,
            t.name,
            t.email,
            t.in_field,
            t.assigned_count,
            t.open_count,
            count(*) OVER ()::bigint AS total,
            count(*) FILTER (WHERE NOT t.in_field) OVER ()::bigint AS available,
            count(*) FILTER (WHERE t.in_field) OVER ()::bigint AS in_field_total
        FROM entity_technicians t
    )
    SELECT
        t.id,
        t.name,
        t.email,
        t.in_field,
        t.assigned_count,
        t.open_count,
        t.total,
        t.available,
        t.in_field_total,
        count(*) OVER ()::bigint AS filtered_total
    FROM with_entity_counts t
    WHERE (
        NULLIF(btrim(p_text), '') IS NULL
        OR t.name  ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
        OR t.email ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
    )
      AND (
        upper(COALESCE(NULLIF(btrim(p_filter), ''), 'ALL')) = 'ALL'
        OR (upper(btrim(p_filter)) = 'AVAILABLE' AND NOT t.in_field)
        OR (upper(btrim(p_filter)) = 'IN_FIELD'  AND t.in_field)
    )
    ORDER BY lower(t.name) ASC, t.id ASC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
$$;

-- Contagens globais de técnicos da entidade (usada apenas quando o filtro devolve 0 linhas).
CREATE OR REPLACE FUNCTION fn_entity_technician_counts(
    p_entity_id integer
)
RETURNS TABLE (
    total          bigint,
    available      bigint,
    in_field_total bigint
)
LANGUAGE sql
STABLE
AS $$
    WITH entity_technicians AS (
        SELECT
            u.id,
            COALESCE(
                bool_or(s.state IN ('TÉCNICO ATRIBUÍDO', 'EM ANÁLISE')),
                false
            ) AS in_field
        FROM users u
        INNER JOIN roles r ON r.id = u.role_id
        LEFT JOIN assignedTechnician a ON a.assigned_technician_id = u.id
        LEFT JOIN incident i
            ON i.id = a.incident_id
           AND NOT i.is_hidden
        LEFT JOIN state s ON s.id = i.state_id
        WHERE u.entity_id = p_entity_id
          AND r.role = 'TECNICO'
          AND NOT u.is_deleted
        GROUP BY u.id
    )
    SELECT
        count(*)::bigint AS total,
        count(*) FILTER (WHERE NOT in_field)::bigint AS available,
        count(*) FILTER (WHERE in_field)::bigint AS in_field_total
    FROM entity_technicians;
$$;

-- ---------------------------------------------------------------------
-- Detalhe do técnico: resumo, ocorrências atribuídas e respostas dadas
-- ---------------------------------------------------------------------

CREATE OR REPLACE FUNCTION fn_technician_detail(
    p_entity_id     integer,
    p_technician_id integer
)
RETURNS TABLE (
    id             integer,
    name           varchar(100),
    email          varchar(254),
    in_field       boolean,
    assigned_count bigint,
    open_count     bigint
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        u.id,
        u.name,
        u.email,
        COALESCE(
            bool_or(s.state IN ('TÉCNICO ATRIBUÍDO', 'EM ANÁLISE')),
            false
        ) AS in_field,
        count(i.id)::bigint AS assigned_count,
        count(i.id) FILTER (WHERE upper(s.state) <> 'FECHADA')::bigint AS open_count
    FROM users u
    INNER JOIN roles r ON r.id = u.role_id
    LEFT JOIN assignedTechnician a ON a.assigned_technician_id = u.id
    LEFT JOIN incident i
        ON i.id = a.incident_id
       AND NOT i.is_hidden
    LEFT JOIN state s ON s.id = i.state_id
    WHERE u.id = p_technician_id
      AND u.entity_id = p_entity_id
      AND r.role = 'TECNICO'
      AND NOT u.is_deleted
    GROUP BY u.id, u.name, u.email;
$$;

CREATE OR REPLACE FUNCTION fn_technician_assigned_incidents(
    p_entity_id     integer,
    p_technician_id integer
)
RETURNS TABLE (
    incident_id      integer,
    title            varchar(150),
    state_id         integer,
    state_name       varchar(30),
    state_text_color char(7),
    state_bg_color   char(7),
    freguesia_name   varchar(150),
    concelho_name    varchar(100),
    date_iso8601     text
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        i.id AS incident_id,
        i.title,
        s.id AS state_id,
        s.state AS state_name,
        s.text_color AS state_text_color,
        s.bg_color AS state_bg_color,
        COALESCE(f.name, '') AS freguesia_name,
        COALESCE(c.name, '') AS concelho_name,
        to_char(i.date AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') AS date_iso8601
    FROM users u
    INNER JOIN roles ro ON ro.id = u.role_id
    INNER JOIN assignedTechnician a ON a.assigned_technician_id = u.id
    INNER JOIN incident i ON i.id = a.incident_id
    INNER JOIN state s ON s.id = i.state_id
    LEFT JOIN freguesia f ON f.id = i.freguesia_id
    LEFT JOIN concelho c ON c.id = f.concelho_id
    WHERE u.id = p_technician_id
      AND u.entity_id = p_entity_id
      AND ro.role = 'TECNICO'
      AND NOT u.is_deleted
      AND NOT i.is_hidden
    ORDER BY
        CASE WHEN upper(s.state) = 'FECHADA' THEN 1 ELSE 0 END ASC,
        i.date DESC,
        i.id DESC;
$$;

CREATE OR REPLACE FUNCTION fn_technician_responses(
    p_entity_id     integer,
    p_technician_id integer
)
RETURNS TABLE (
    id             integer,
    incident_id    integer,
    incident_title varchar(150),
    description    text,
    date_iso8601   text,
    photos_array   text[]
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        resp.id,
        i.id AS incident_id,
        i.title AS incident_title,
        resp.description,
        to_char(resp.date AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') AS date_iso8601,
        ARRAY(
            SELECT rf.foto
              FROM response_foto rf
             WHERE rf.response_id = resp.id
             ORDER BY rf.id
        ) AS photos_array
    FROM users u
    INNER JOIN roles ro ON ro.id = u.role_id
    INNER JOIN response resp ON resp.user_id = u.id
    INNER JOIN incident i ON i.id = resp.incident_id
    WHERE u.id = p_technician_id
      AND u.entity_id = p_entity_id
      AND ro.role = 'TECNICO'
      AND NOT u.is_deleted
      AND NOT i.is_hidden
    ORDER BY resp.date DESC, resp.id DESC;
$$;

-- ---------------------------------------------------------------------
-- Criação e edição de membros da entidade (reutilizável pela PEDDA-24:
-- suporta 'TECNICO' e 'GESTOR_ENTIDADE')
-- ---------------------------------------------------------------------

CREATE OR REPLACE FUNCTION pr_create_member(
    p_entity_id     integer,
    p_role          varchar(30),
    p_name          varchar(100),
    p_email         varchar(254),
    p_password_hash text
)
RETURNS TABLE (
    id        integer,
    name      varchar(100),
    email     varchar(254),
    role      varchar(30),
    entity_id integer
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role    varchar(30) := upper(btrim(COALESCE(p_role, '')));
    v_name    text        := btrim(p_name);
    v_email   text        := lower(btrim(p_email));
    v_role_id integer;
BEGIN
    IF p_entity_id IS NULL OR NOT EXISTS (
        SELECT 1
          FROM entity e
         WHERE e.id = p_entity_id
    ) THEN
        RAISE EXCEPTION 'Entidade não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    IF v_role NOT IN ('TECNICO', 'GESTOR_ENTIDADE') THEN
        RAISE EXCEPTION 'Papel de membro da entidade inválido.'
            USING ERRCODE = 'PD400';
    END IF;

    SELECT r.id INTO v_role_id
      FROM roles r
     WHERE r.role = v_role;

    IF v_role_id IS NULL THEN
        RAISE EXCEPTION 'Papel % não configurado na base de dados.', v_role
            USING ERRCODE = 'PD500';
    END IF;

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

    IF EXISTS (
        SELECT 1
          FROM users u
         WHERE lower(u.email) = v_email
    ) THEN
        RAISE EXCEPTION 'Já existe uma conta registada com este email.'
            USING ERRCODE = 'PD409';
    END IF;

    RETURN QUERY
    INSERT INTO users (name, email, password, entity_id, role_id)
    VALUES (v_name, v_email, p_password_hash, p_entity_id, v_role_id)
    RETURNING users.id, users.name, users.email, v_role, users.entity_id;

EXCEPTION
    WHEN unique_violation THEN
        RAISE EXCEPTION 'Já existe uma conta registada com este email.'
            USING ERRCODE = 'PD409';
END;
$$;

CREATE OR REPLACE FUNCTION pr_edit_member(
    p_entity_id     integer,
    p_role          varchar(30),
    p_member_id     integer,
    p_name          varchar(100) DEFAULT NULL,
    p_email         varchar(254) DEFAULT NULL,
    p_password_hash text         DEFAULT NULL
)
RETURNS TABLE (
    id        integer,
    name      varchar(100),
    email     varchar(254),
    role      varchar(30),
    entity_id integer
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role          varchar(30) := upper(btrim(COALESCE(p_role, '')));
    v_name          text;
    v_email         text;
    v_password_hash text;
    v_member_role   varchar(30);
BEGIN
    IF v_role NOT IN ('TECNICO', 'GESTOR_ENTIDADE') THEN
        RAISE EXCEPTION 'Papel de membro da entidade inválido.'
            USING ERRCODE = 'PD400';
    END IF;

    -- Lock da linha da conta (sem JOIN para evitar falso 404 em concorrência).
    PERFORM 1
       FROM users u
      WHERE u.id = p_member_id
        AND u.entity_id = p_entity_id
        AND NOT u.is_deleted
        FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Membro não encontrado nesta entidade.'
            USING ERRCODE = 'PD404';
    END IF;

    SELECT r.role INTO v_member_role
      FROM users u
      INNER JOIN roles r ON r.id = u.role_id
     WHERE u.id = p_member_id;

    IF v_member_role IS DISTINCT FROM v_role THEN
        RAISE EXCEPTION 'Membro não encontrado nesta entidade.'
            USING ERRCODE = 'PD404';
    END IF;

    IF p_name IS NOT NULL THEN
        v_name := btrim(p_name);
        IF v_name = '' OR char_length(v_name) > 100 THEN
            RAISE EXCEPTION 'O nome é inválido.'
                USING ERRCODE = 'PD400';
        END IF;
    END IF;

    IF p_email IS NOT NULL THEN
        v_email := lower(btrim(p_email));
        IF v_email = ''
           OR char_length(v_email) > 254
           OR v_email !~ '^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$' THEN
            RAISE EXCEPTION 'O endereço de email não é válido.'
                USING ERRCODE = 'PD400';
        END IF;

        IF EXISTS (
            SELECT 1
              FROM users u
             WHERE lower(u.email) = v_email
               AND u.id <> p_member_id
        ) THEN
            RAISE EXCEPTION 'Já existe uma conta registada com este email.'
                USING ERRCODE = 'PD409';
        END IF;
    END IF;

    IF p_password_hash IS NOT NULL THEN
        v_password_hash := btrim(p_password_hash);
        IF v_password_hash = '' THEN
            RAISE EXCEPTION 'A password é obrigatória.'
                USING ERRCODE = 'PD400';
        END IF;
    END IF;

    RETURN QUERY
    UPDATE users u
       SET name     = COALESCE(v_name, u.name),
           email    = COALESCE(v_email, u.email),
           password = COALESCE(v_password_hash, u.password)
     WHERE u.id = p_member_id
    RETURNING u.id, u.name, u.email, v_role, u.entity_id;

EXCEPTION
    WHEN unique_violation THEN
        RAISE EXCEPTION 'Já existe uma conta registada com este email.'
            USING ERRCODE = 'PD409';
END;
$$;
