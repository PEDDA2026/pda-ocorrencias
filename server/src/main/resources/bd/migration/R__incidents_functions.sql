-- Funções da área de incidentes
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Limpar versões antigas de listagem sem paginação
DROP FUNCTION IF EXISTS fn_incidents_list(double precision, double precision);
DROP FUNCTION IF EXISTS fn_incidents_list(double precision, double precision, integer, integer);
DROP FUNCTION IF EXISTS fn_incidents_list();

DROP FUNCTION IF EXISTS fn_incidents_feed(text, integer, double precision, double precision, integer, boolean, text, integer, integer);
DROP FUNCTION IF EXISTS fn_incidents_by_author(integer, integer, integer);
DROP FUNCTION IF EXISTS fn_incidents_by_entity(integer, text, integer, integer, varchar, boolean, boolean, integer, integer);
DROP FUNCTION IF EXISTS fn_incidents_by_technician(integer, integer, boolean, integer, integer);
DROP FUNCTION IF EXISTS fn_incidents_by_technician(integer, integer, boolean, integer, integer, text, integer, double precision, double precision, integer, text);
DROP FUNCTION IF EXISTS fn_entity_incident_counts(integer);
DROP FUNCTION IF EXISTS fn_incidents_details(integer[], double precision, double precision);
DROP FUNCTION IF EXISTS fn_incidents_categories(integer[]);
DROP FUNCTION IF EXISTS fn_incidents_photos(integer[]);

-- ---------------------------------------------------------------------
-- Listagens paginadas (devolvem id e total via COUNT(*) OVER())
-- Ocorrências com is_hidden = true são excluídas em TODAS as listagens.
-- ---------------------------------------------------------------------

CREATE OR REPLACE FUNCTION fn_incidents_feed(
    p_text text DEFAULT NULL,
    p_category_id integer DEFAULT NULL,
    p_lat double precision DEFAULT NULL,
    p_lon double precision DEFAULT NULL,
    p_radius_m integer DEFAULT NULL,
    p_include_closed boolean DEFAULT true,
    p_order text DEFAULT 'RECENT',
    p_limit integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id integer,
    total bigint
)
LANGUAGE sql
AS $$
    SELECT
        i.id,
        count(*) OVER ()::bigint AS total
    FROM incident i
    JOIN state s ON i.state_id = s.id
    WHERE NOT i.is_hidden
      AND (
          NULLIF(btrim(p_text), '') IS NULL
          OR i.title ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
          OR i.description ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
      )
      AND (
          p_category_id IS NULL
          OR EXISTS (
              SELECT 1
              FROM incident_category ic
              WHERE ic.incident_id = i.id
                AND ic.category_id = p_category_id
          )
      )
      AND (COALESCE(p_include_closed, true) OR upper(s.state) <> 'FECHADA')
      AND (
          p_lat IS NULL OR p_lon IS NULL OR p_radius_m IS NULL
          OR (
              i.y BETWEEN p_lat - (p_radius_m::double precision / 111320.0)
                      AND p_lat + (p_radius_m::double precision / 111320.0)
              AND i.x BETWEEN p_lon - (p_radius_m::double precision / (111320.0 * GREATEST(cos(radians(p_lat)), 0.000001)))
                          AND p_lon + (p_radius_m::double precision / (111320.0 * GREATEST(cos(radians(p_lat)), 0.000001)))
              AND (6371000.0 * acos(LEAST(1.0, GREATEST(-1.0,
                  cos(radians(p_lat)) * cos(radians(i.y)) * cos(radians(i.x) - radians(p_lon)) +
                  sin(radians(p_lat)) * sin(radians(i.y))
              )))) <= p_radius_m::double precision
          )
      )
    ORDER BY
        CASE
            WHEN upper(COALESCE(p_order, 'RECENT')) = 'DISTANCE'
                 AND p_lat IS NOT NULL AND p_lon IS NOT NULL
            THEN 6371000.0 * acos(LEAST(1.0, GREATEST(-1.0,
                cos(radians(p_lat)) * cos(radians(i.y)) * cos(radians(i.x) - radians(p_lon)) +
                sin(radians(p_lat)) * sin(radians(i.y))
            )))
            ELSE NULL
        END ASC NULLS LAST,
        i.date DESC,
        i.id DESC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
$$;

CREATE OR REPLACE FUNCTION fn_incidents_by_author(
    p_author_id integer,
    p_limit integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id integer,
    total bigint
)
LANGUAGE sql
AS $$
    SELECT
        i.id,
        count(*) OVER ()::bigint AS total
    FROM incident i
    WHERE NOT i.is_hidden
      AND i.reporter_user_id = p_author_id
    ORDER BY i.date DESC, i.id DESC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
$$;

-- Encaminhamento, aqui e em fn_entity_incident_counts: uma categoria e a freguesia da entidade, ou a entidade
-- com algum técnico na ocorrência, mesmo que as áreas e categorias mudem depois. Esta última repete a regra de
-- fn_entity_has_technician, que o Flyway só cria depois deste ficheiro.
CREATE OR REPLACE FUNCTION fn_incidents_by_entity(
    p_entity_id integer,
    p_text text DEFAULT NULL,
    p_state_id integer DEFAULT NULL,
    p_category_id integer DEFAULT NULL,
    p_freguesia_id varchar(6) DEFAULT NULL,
    p_without_technician boolean DEFAULT NULL,
    p_include_closed boolean DEFAULT true,
    p_limit integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id integer,
    total bigint
)
LANGUAGE sql
AS $$
    SELECT
        i.id,
        count(*) OVER ()::bigint AS total
    FROM incident i
    JOIN state s ON i.state_id = s.id
    WHERE NOT i.is_hidden
      AND (
          (
              EXISTS (
                  SELECT 1
                  FROM incident_category ic
                  JOIN area_expertise ae ON ae.category_id = ic.category_id
                  WHERE ic.incident_id = i.id
                    AND ae.entity_id = p_entity_id
              )
              AND EXISTS (
                  SELECT 1
                  FROM area_operation ao
                  WHERE ao.entity_id = p_entity_id
                    AND ao.freguesia_id = i.freguesia_id
              )
          )
          OR EXISTS (
              SELECT 1
              FROM assignedTechnician a
              JOIN users u ON u.id = a.assigned_technician_id
              WHERE a.incident_id = i.id
                AND u.entity_id = p_entity_id
          )
      )
      AND (
          NULLIF(btrim(p_text), '') IS NULL
          OR i.title ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
          OR i.description ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
      )
      AND (p_state_id IS NULL OR i.state_id = p_state_id)
      AND (
          p_category_id IS NULL
          OR EXISTS (
              SELECT 1
              FROM incident_category ic
              WHERE ic.incident_id = i.id
                AND ic.category_id = p_category_id
          )
      )
      AND (NULLIF(btrim(p_freguesia_id), '') IS NULL OR i.freguesia_id = btrim(p_freguesia_id))
      AND (
          p_without_technician IS NULL
          OR (p_without_technician = true AND NOT EXISTS (
              SELECT 1 FROM assignedTechnician a WHERE a.incident_id = i.id
          ))
          OR (p_without_technician = false AND EXISTS (
              SELECT 1 FROM assignedTechnician a WHERE a.incident_id = i.id
          ))
      )
      AND (COALESCE(p_include_closed, true) OR upper(s.state) <> 'FECHADA')
    ORDER BY i.date DESC, i.id DESC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
$$;

-- As abertas vêm sempre antes das fechadas. Os parâmetros depois de p_offset ficam no fim para continuarem
-- a servir as chamadas só com os 5 primeiros.
CREATE OR REPLACE FUNCTION fn_incidents_by_technician(
    p_technician_id integer,
    p_state_id integer DEFAULT NULL,
    p_include_closed boolean DEFAULT true,
    p_limit integer DEFAULT 20,
    p_offset integer DEFAULT 0,
    p_text text DEFAULT NULL,
    p_category_id integer DEFAULT NULL,
    p_lat double precision DEFAULT NULL,
    p_lon double precision DEFAULT NULL,
    p_radius_m integer DEFAULT NULL,
    p_order text DEFAULT 'RECENT'
)
RETURNS TABLE (
    id integer,
    total bigint
)
LANGUAGE sql
AS $$
    SELECT
        i.id,
        count(*) OVER ()::bigint AS total
    FROM incident i
    JOIN state s ON i.state_id = s.id
    WHERE NOT i.is_hidden
      AND EXISTS (
          SELECT 1
          FROM assignedTechnician a
          WHERE a.incident_id = i.id
            AND a.assigned_technician_id = p_technician_id
      )
      AND (p_state_id IS NULL OR i.state_id = p_state_id)
      AND (
          NULLIF(btrim(p_text), '') IS NULL
          OR i.title ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
          OR i.description ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
      )
      AND (
          p_category_id IS NULL
          OR EXISTS (
              SELECT 1
              FROM incident_category ic
              WHERE ic.incident_id = i.id
                AND ic.category_id = p_category_id
          )
      )
      AND (COALESCE(p_include_closed, true) OR upper(s.state) <> 'FECHADA')
      AND (
          p_lat IS NULL OR p_lon IS NULL OR p_radius_m IS NULL
          OR (
              i.y BETWEEN p_lat - (p_radius_m::double precision / 111320.0)
                      AND p_lat + (p_radius_m::double precision / 111320.0)
              AND i.x BETWEEN p_lon - (p_radius_m::double precision / (111320.0 * GREATEST(cos(radians(p_lat)), 0.000001)))
                          AND p_lon + (p_radius_m::double precision / (111320.0 * GREATEST(cos(radians(p_lat)), 0.000001)))
              AND (6371000.0 * acos(LEAST(1.0, GREATEST(-1.0,
                  cos(radians(p_lat)) * cos(radians(i.y)) * cos(radians(i.x) - radians(p_lon)) +
                  sin(radians(p_lat)) * sin(radians(i.y))
              )))) <= p_radius_m::double precision
          )
      )
    ORDER BY
        (upper(s.state) = 'FECHADA') ASC,
        CASE
            WHEN upper(COALESCE(p_order, 'RECENT')) = 'DISTANCE'
                 AND p_lat IS NOT NULL AND p_lon IS NOT NULL
            THEN 6371000.0 * acos(LEAST(1.0, GREATEST(-1.0,
                cos(radians(p_lat)) * cos(radians(i.y)) * cos(radians(i.x) - radians(p_lon)) +
                sin(radians(p_lat)) * sin(radians(i.y))
            )))
            ELSE NULL
        END ASC NULLS LAST,
        i.date DESC,
        i.id DESC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
$$;

CREATE OR REPLACE FUNCTION fn_entity_incident_counts(
    p_entity_id integer
)
RETURNS TABLE (
    state_name varchar(30),
    total bigint
)
LANGUAGE sql
AS $$
    SELECT
        s.state AS state_name,
        count(i.id)::bigint AS total
    FROM state s
    LEFT JOIN incident i
        ON i.state_id = s.id
       AND NOT i.is_hidden
       AND (
           (
               EXISTS (
                   SELECT 1
                   FROM incident_category ic
                   JOIN area_expertise ae ON ae.category_id = ic.category_id
                   WHERE ic.incident_id = i.id
                     AND ae.entity_id = p_entity_id
               )
               AND EXISTS (
                   SELECT 1
                   FROM area_operation ao
                   WHERE ao.entity_id = p_entity_id
                     AND ao.freguesia_id = i.freguesia_id
               )
           )
           OR EXISTS (
               SELECT 1
               FROM assignedTechnician a
               JOIN users u ON u.id = a.assigned_technician_id
               WHERE a.incident_id = i.id
                 AND u.entity_id = p_entity_id
           )
       )
    GROUP BY s.id, s.state
    ORDER BY s.id ASC;
$$;

-- ---------------------------------------------------------------------
-- Detalhes da página em lote (3 chamadas fixas para evitar N+1)
-- ---------------------------------------------------------------------

CREATE OR REPLACE FUNCTION fn_incidents_details(
    p_incident_ids integer[],
    p_user_lat double precision DEFAULT NULL,
    p_user_lon double precision DEFAULT NULL
)
RETURNS TABLE (
    id integer,
    title varchar(150),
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
    x double precision,
    y double precision
)
LANGUAGE sql
AS $$
    SELECT
        i.id,
        i.title,
        s.id AS state_id,
        s.state AS state_name,
        s.text_color AS state_text_color,
        s.bg_color AS state_bg_color,
        COALESCE(f.name, '') AS freguesia_name,
        COALESCE(c.name, '') AS concelho_name,
        CASE
            WHEN p_user_lat IS NOT NULL AND p_user_lon IS NOT NULL THEN
                (6371000.0 * acos(LEAST(1.0, GREATEST(-1.0,
                    cos(radians(p_user_lat)) * cos(radians(i.y)) * cos(radians(i.x) - radians(p_user_lon)) +
                    sin(radians(p_user_lat)) * sin(radians(i.y))
                ))))::integer
            ELSE 0
        END AS distance_meters,
        (SELECT count(*) FROM valid v WHERE v.incident_id = i.id) AS validations_count,
        (SELECT count(*) FROM interaction it WHERE it.incident_id = i.id) AS interactions_count,
        to_char(i.date AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') AS date_iso8601,
        i.is_hidden,
        i.x,
        i.y
    FROM incident i
    JOIN state s ON i.state_id = s.id
    LEFT JOIN freguesia f ON i.freguesia_id = f.id
    LEFT JOIN concelho c ON f.concelho_id = c.id
    WHERE i.id = ANY(p_incident_ids)
    ORDER BY array_position(p_incident_ids, i.id);
$$;

CREATE OR REPLACE FUNCTION fn_incidents_categories(
    p_incident_ids integer[]
)
RETURNS TABLE (
    incident_id integer,
    category_id integer,
    category varchar(100),
    radius integer
)
LANGUAGE sql
AS $$
    SELECT
        ic.incident_id,
        c.id AS category_id,
        c.category,
        c.radius
    FROM incident_category ic
    JOIN category c ON ic.category_id = c.id
    WHERE ic.incident_id = ANY(p_incident_ids)
    ORDER BY ic.incident_id ASC, c.id ASC;
$$;

CREATE OR REPLACE FUNCTION fn_incidents_photos(
    p_incident_ids integer[]
)
RETURNS TABLE (
    incident_id integer,
    foto varchar(500)
)
LANGUAGE sql
AS $$
    SELECT
        ifoto.incident_id,
        ifoto.foto
    FROM incident_foto ifoto
    WHERE ifoto.incident_id = ANY(p_incident_ids)
    ORDER BY ifoto.incident_id ASC, ifoto.id ASC;
$$;

-- ---------------------------------------------------------------------
-- Detalhe individual de uma ocorrência
-- ---------------------------------------------------------------------

-- Uma ocorrência oculta só é devolvida ao autor e ao gestor da plataforma, como as fotografias
-- (fn_photo_visible); p_user_id nulo é um visitante.
DROP FUNCTION IF EXISTS fn_incident_detail(integer);
DROP FUNCTION IF EXISTS fn_incident_detail(integer, integer);

CREATE OR REPLACE FUNCTION fn_incident_detail(
    p_incident_id integer,
    p_user_id     integer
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
    interactions_count bigint,
    user_validated boolean,
    user_invalidated boolean,
    user_interacted boolean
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
        (SELECT count(*) FROM interaction it WHERE it.incident_id = i.id) as interactions_count,
        (p_user_id IS NOT NULL AND EXISTS (SELECT 1 FROM valid v WHERE v.incident_id = i.id AND v.user_id = p_user_id)) as user_validated,
        (p_user_id IS NOT NULL AND EXISTS (SELECT 1 FROM invalid inv WHERE inv.incident_id = i.id AND inv.user_id = p_user_id)) as user_invalidated,
        (p_user_id IS NOT NULL AND EXISTS (SELECT 1 FROM interaction it WHERE it.incident_id = i.id AND it.user_id = p_user_id)) as user_interacted
    FROM incident i
    JOIN state s ON i.state_id = s.id
    JOIN users u ON i.reporter_user_id = u.id
    LEFT JOIN freguesia f ON i.freguesia_id = f.id
    LEFT JOIN concelho c ON f.concelho_id = c.id
    LEFT JOIN distrito d ON c.distrito_id = d.id
    WHERE i.id = p_incident_id
      AND (
              NOT i.is_hidden
              OR i.reporter_user_id = p_user_id
              OR EXISTS (
                  SELECT 1
                    FROM users viewer
                    INNER JOIN roles ro ON ro.id = viewer.role_id
                   WHERE viewer.id = p_user_id
                     AND ro.role = 'GESTOR_PLATAFORMA'
              )
          );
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
DROP FUNCTION IF EXISTS fn_incident_assigned_technicians(integer, integer);

-- is_own_entity: o técnico é da entidade de p_viewer_id; falso sem sessão ou para quem não tem entidade.
-- p_viewer_id não tem valor por omissão: assim não colide com a versão antiga, de um só parâmetro.
CREATE OR REPLACE FUNCTION fn_incident_assigned_technicians(
    p_incident_id integer,
    p_viewer_id integer
)
RETURNS TABLE (
    id integer,
    technician_id integer,
    technician_name varchar(100),
    entity_name varchar(150),
    is_own_entity boolean
)
LANGUAGE sql
AS $$
    SELECT
        a.id,
        u.id as technician_id,
        u.name as technician_name,
        e.name as entity_name,
        COALESCE(u.entity_id = viewer.entity_id, false) as is_own_entity
    FROM assignedTechnician a
    JOIN users u ON a.assigned_technician_id = u.id
    LEFT JOIN entity e ON e.id = u.entity_id
    LEFT JOIN users viewer ON viewer.id = p_viewer_id
    WHERE a.incident_id = p_incident_id
    ORDER BY a.id;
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
    photos_array text[],
    entity_name varchar(150)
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
        ARRAY(SELECT foto FROM response_foto rf WHERE rf.response_id = r.id ORDER BY rf.id) as photos_array,
        e.name as entity_name
    FROM response r
    JOIN users u ON r.user_id = u.id
    JOIN roles rl ON u.role_id = rl.id
    LEFT JOIN entity e ON e.id = u.entity_id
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

DROP FUNCTION IF EXISTS fn_incident_forwarded_entities(integer);

CREATE OR REPLACE FUNCTION fn_incident_forwarded_entities(
    p_incident_id integer
)
RETURNS TABLE (
    entity_name varchar(150)
)
LANGUAGE sql
AS $$
    SELECT DISTINCT e.name AS entity_name
    FROM incident i
    JOIN entity e ON (
        (
            NOT e.is_blocked
            AND EXISTS (
                SELECT 1
                FROM incident_category ic
                JOIN area_expertise ae ON ae.category_id = ic.category_id
                WHERE ic.incident_id = i.id
                  AND ae.entity_id = e.id
            )
            AND EXISTS (
                SELECT 1
                FROM area_operation ao
                WHERE ao.entity_id = e.id
                  AND ao.freguesia_id = i.freguesia_id
            )
        )
        OR EXISTS (
            SELECT 1
            FROM assignedTechnician a
            JOIN users u ON u.id = a.assigned_technician_id
            WHERE a.incident_id = i.id
              AND u.entity_id = e.id
        )
    )
    WHERE i.id = p_incident_id
    ORDER BY e.name ASC;
$$;
