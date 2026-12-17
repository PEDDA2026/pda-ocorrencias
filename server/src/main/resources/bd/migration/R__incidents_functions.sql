-- Funções da área de incidentes
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

DROP FUNCTION IF EXISTS fn_incidents_list(double precision, double precision);
DROP FUNCTION IF EXISTS fn_incidents_list(double precision, double precision, integer, integer);
DROP FUNCTION IF EXISTS fn_incidents_list();

CREATE OR REPLACE FUNCTION fn_incidents_list(
    p_user_lat double precision DEFAULT NULL,
    p_user_lon double precision DEFAULT NULL,
    p_reporter_id integer DEFAULT NULL,
    p_technician_id integer DEFAULT NULL
)
RETURNS TABLE (
    id integer,
    title varchar(150),
    category varchar(100),
    state_id integer,
    state_name varchar(30),
    state_text_color char(7),
    state_bg_color char(7),
    freguesia_name varchar(150),
    concelho_name varchar(100),
    distance_meters integer,
    validations_count bigint,
    interactions_count bigint,
    date_iso8601 text,
    is_hidden boolean,
    photos_array text[],
    x double precision,
    y double precision
)
LANGUAGE sql
AS $$
    SELECT
        i.id,
        i.title,
        (SELECT c.category FROM incident_category ic JOIN category c ON ic.category_id = c.id WHERE ic.incident_id = i.id ORDER BY c.id LIMIT 1) as category,
        s.id as state_id,
        s.state as state_name,
        s.text_color as state_text_color,
        s.bg_color as state_bg_color,
        COALESCE(f.name, '') as freguesia_name,
        COALESCE(c.name, '') as concelho_name,
        CASE
            WHEN p_user_lat IS NOT NULL AND p_user_lon IS NOT NULL THEN
                (6371000 * acos(LEAST(1.0, GREATEST(-1.0,
                    cos(radians(p_user_lat)) * cos(radians(i.y)) * cos(radians(i.x) - radians(p_user_lon)) +
                    sin(radians(p_user_lat)) * sin(radians(i.y))
                ))))::integer
            ELSE 0
        END as distance_meters,
        (SELECT count(*) FROM valid v WHERE v.incident_id = i.id) as validations_count,
        (SELECT count(*) FROM interaction it WHERE it.incident_id = i.id) as interactions_count,
        to_char(i.date AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as date_iso8601,
        i.is_hidden,
        ARRAY(SELECT foto FROM incident_foto WHERE incident_id = i.id ORDER BY id) as photos_array,
        i.x,
        i.y
    FROM incident i
    JOIN state s ON i.state_id = s.id
    LEFT JOIN freguesia f ON i.freguesia_id = f.id
    LEFT JOIN concelho c ON f.concelho_id = c.id
    -- NULL = sem filtro
    WHERE NOT i.is_hidden
      AND (p_reporter_id IS NULL OR i.reporter_user_id = p_reporter_id)
      AND (p_technician_id IS NULL OR EXISTS (
            SELECT 1 FROM assignedTechnician a
            WHERE a.incident_id = i.id AND a.assigned_technician_id = p_technician_id))
    ORDER BY i.date DESC, i.id DESC;
$$;

DROP FUNCTION IF EXISTS fn_incident_detail(integer);

CREATE OR REPLACE FUNCTION fn_incident_detail(
    p_incident_id integer
)
RETURNS TABLE (
    id integer,
    title varchar(150),
    description text,
    x double precision,
    y double precision,
    date_iso8601 text,
    is_hidden boolean,
    state_id integer,
    state_name varchar(30),
    state_text_color char(7),
    state_bg_color char(7),
    reporter_id integer,
    reporter_name varchar(100),
    freguesia_id varchar(6),
    freguesia_name varchar(150),
    freguesia_official_name text,
    concelho_id char(4),
    concelho_name varchar(100),
    distrito_id char(2),
    distrito_name varchar(100),
    validations_count bigint,
    invalidations_count bigint,
    interactions_count bigint
)
LANGUAGE sql
AS $$
    SELECT
        i.id,
        i.title,
        i.description,
        i.x,
        i.y,
        to_char(i.date AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as date_iso8601,
        i.is_hidden,
        s.id as state_id,
        s.state as state_name,
        s.text_color as state_text_color,
        s.bg_color as state_bg_color,
        u.id as reporter_id,
        u.name as reporter_name,
        f.id as freguesia_id,
        f.name as freguesia_name,
        f.name as freguesia_official_name,
        c.id as concelho_id,
        c.name as concelho_name,
        d.id as distrito_id,
        d.name as distrito_name,
        (SELECT count(*) FROM valid v WHERE v.incident_id = i.id) as validations_count,
        (SELECT count(*) FROM invalid inv WHERE inv.incident_id = i.id) as invalidations_count,
        (SELECT count(*) FROM interaction it WHERE it.incident_id = i.id) as interactions_count
    FROM incident i
    JOIN state s ON i.state_id = s.id
    JOIN users u ON i.reporter_user_id = u.id
    LEFT JOIN freguesia f ON i.freguesia_id = f.id
    LEFT JOIN concelho c ON f.concelho_id = c.id
    LEFT JOIN distrito d ON c.distrito_id = d.id
    WHERE i.id = p_incident_id;
$$;

DROP FUNCTION IF EXISTS fn_incident_categories(integer);

CREATE OR REPLACE FUNCTION fn_incident_categories(
    p_incident_id integer
)
RETURNS TABLE (
    id integer,
    category varchar(100),
    radius integer
)
LANGUAGE sql
AS $$
    SELECT c.id, c.category, c.radius
    FROM category c
    JOIN incident_category ic ON c.id = ic.category_id
    WHERE ic.incident_id = p_incident_id;
$$;

DROP FUNCTION IF EXISTS fn_incident_assigned_technicians(integer);

CREATE OR REPLACE FUNCTION fn_incident_assigned_technicians(
    p_incident_id integer
)
RETURNS TABLE (
    id integer,
    technician_id integer,
    technician_name varchar(100)
)
LANGUAGE sql
AS $$
    SELECT a.id, u.id as technician_id, u.name as technician_name
    FROM assignedTechnician a
    JOIN users u ON a.assigned_technician_id = u.id
    WHERE a.incident_id = p_incident_id;
$$;

DROP FUNCTION IF EXISTS fn_incident_responses(integer);

CREATE OR REPLACE FUNCTION fn_incident_responses(
    p_incident_id integer
)
RETURNS TABLE (
    id integer,
    description text,
    date_iso8601 text,
    user_id integer,
    user_name varchar(100),
    user_role varchar(30),
    photos_array text[]
)
LANGUAGE sql
AS $$
    SELECT
        r.id,
        r.description,
        to_char(r.date AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as date_iso8601,
        u.id as user_id,
        u.name as user_name,
        rl.role as user_role,
        ARRAY(SELECT foto FROM response_foto rf WHERE rf.response_id = r.id ORDER BY rf.id) as photos_array
    FROM response r
    JOIN users u ON r.user_id = u.id
    JOIN roles rl ON u.role_id = rl.id
    WHERE r.incident_id = p_incident_id
    ORDER BY r.date ASC;
$$;

DROP FUNCTION IF EXISTS fn_incident_photos(integer);

CREATE OR REPLACE FUNCTION fn_incident_photos(
    p_incident_id integer
)
RETURNS TABLE (
    foto varchar(500)
)
LANGUAGE sql
AS $$
    SELECT foto FROM incident_foto WHERE incident_id = p_incident_id ORDER BY id;
$$;
