-- Gestão das entidades e das suas equipas pelo gestor da plataforma (PEDDA-83).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.
-- Criar e editar membros usa pr_create_member e pr_edit_member (R__entity_technicians.sql).

DROP FUNCTION IF EXISTS fn_management_entities(text, integer, integer);
DROP FUNCTION IF EXISTS fn_management_entity(integer);
DROP FUNCTION IF EXISTS fn_management_entity_categories(integer);
DROP FUNCTION IF EXISTS fn_management_entity_areas(integer);
DROP FUNCTION IF EXISTS fn_management_entity_team(integer, varchar, text, integer, integer);
DROP FUNCTION IF EXISTS pr_create_entity(varchar, integer[], text[], text[]);

CREATE OR REPLACE FUNCTION fn_management_entities(
    p_text   text DEFAULT NULL,
    p_limit  integer DEFAULT 20,
    p_offset integer DEFAULT 0
)
RETURNS TABLE (
    id         integer,
    name       varchar(150),
    is_blocked boolean,
    total      bigint
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        e.id,
        e.name,
        e.is_blocked,
        count(*) OVER ()::bigint AS total
    FROM entity e
    WHERE NULLIF(btrim(p_text), '') IS NULL
       OR e.name ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
    ORDER BY lower(e.name) ASC, e.id ASC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
$$;

CREATE OR REPLACE FUNCTION fn_management_entity(
    p_entity_id integer
)
RETURNS TABLE (
    id         integer,
    name       varchar(150),
    is_blocked boolean
)
LANGUAGE sql
STABLE
AS $$
    SELECT e.id, e.name, e.is_blocked
    FROM entity e
    WHERE e.id = p_entity_id;
$$;

CREATE OR REPLACE FUNCTION fn_management_entity_categories(
    p_entity_id integer
)
RETURNS TABLE (
    id     integer,
    name   varchar(100),
    radius integer
)
LANGUAGE sql
STABLE
AS $$
    SELECT c.id, c.category, c.radius
    FROM area_expertise ae
    INNER JOIN category c ON c.id = ae.category_id
    WHERE ae.entity_id = p_entity_id
    ORDER BY c.id;
$$;

CREATE OR REPLACE FUNCTION fn_management_entity_areas(
    p_entity_id integer
)
RETURNS TABLE (
    freguesia_id   varchar(6),
    freguesia_name varchar(150),
    concelho_id    char(4),
    concelho_name  varchar(100),
    distrito_id    char(2),
    distrito_name  varchar(100)
)
LANGUAGE sql
STABLE
AS $$
    SELECT f.id, f.name, c.id, c.name, d.id, d.name
    FROM area_operation ao
    INNER JOIN freguesia f ON f.id = ao.freguesia_id
    INNER JOIN concelho c ON c.id = f.concelho_id
    INNER JOIN distrito d ON d.id = c.distrito_id
    WHERE ao.entity_id = p_entity_id
    ORDER BY d.name, c.name, f.name, f.id;
$$;

-- Substitui as categorias e as áreas da entidade. Cada área (tipo e id na mesma posição dos dois
-- arrays) é expandida para freguesias, sem duplicados.
CREATE OR REPLACE PROCEDURE pr_set_entity_scope(
    p_entity_id    integer,
    p_category_ids integer[],
    p_area_types   text[],
    p_area_ids     text[]
)
LANGUAGE plpgsql
AS $$
BEGIN
    PERFORM fn_check_incident_categories(p_category_ids);

    IF COALESCE(cardinality(p_area_types), 0) = 0
       OR cardinality(p_area_types) IS DISTINCT FROM cardinality(p_area_ids) THEN
        RAISE EXCEPTION 'Selecione pelo menos uma área de atuação.'
            USING ERRCODE = 'PD400';
    END IF;

    IF EXISTS (
        SELECT 1
          FROM unnest(p_area_types, p_area_ids) AS a(type, id)
         WHERE (CASE a.type
                    WHEN 'DISTRITO'  THEN EXISTS (SELECT 1 FROM distrito d  WHERE d.id = a.id)
                    WHEN 'CONCELHO'  THEN EXISTS (SELECT 1 FROM concelho c  WHERE c.id = a.id)
                    WHEN 'FREGUESIA' THEN EXISTS (SELECT 1 FROM freguesia f WHERE f.id = a.id)
                END) IS NOT TRUE
    ) THEN
        RAISE EXCEPTION 'Área de atuação inválida.'
            USING ERRCODE = 'PD400';
    END IF;

    DELETE FROM area_expertise ae WHERE ae.entity_id = p_entity_id;
    DELETE FROM area_operation ao WHERE ao.entity_id = p_entity_id;

    INSERT INTO area_expertise (entity_id, category_id)
    SELECT DISTINCT p_entity_id, c.category_id
      FROM unnest(p_category_ids) AS c(category_id);

    INSERT INTO area_operation (entity_id, freguesia_id)
    SELECT p_entity_id, f.id
      FROM unnest(p_area_types, p_area_ids) AS a(type, id)
      INNER JOIN freguesia f ON f.id = a.id
     WHERE a.type = 'FREGUESIA'
    UNION
    SELECT p_entity_id, f.id
      FROM unnest(p_area_types, p_area_ids) AS a(type, id)
      INNER JOIN freguesia f ON f.concelho_id = a.id
     WHERE a.type = 'CONCELHO'
    UNION
    SELECT p_entity_id, f.id
      FROM unnest(p_area_types, p_area_ids) AS a(type, id)
      INNER JOIN concelho c ON c.distrito_id = a.id
      INNER JOIN freguesia f ON f.concelho_id = c.id
     WHERE a.type = 'DISTRITO';

    IF NOT FOUND THEN
        RAISE EXCEPTION 'As áreas indicadas não têm freguesias.'
            USING ERRCODE = 'PD400';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION pr_create_entity(
    p_name         varchar(150),
    p_category_ids integer[],
    p_area_types   text[],
    p_area_ids     text[]
)
RETURNS integer
LANGUAGE plpgsql
AS $$
DECLARE
    v_entity_id integer;
BEGIN
    IF p_name IS NULL OR btrim(p_name) = '' OR char_length(btrim(p_name)) > 150 THEN
        RAISE EXCEPTION 'O nome da entidade é inválido.'
            USING ERRCODE = 'PD400';
    END IF;

    INSERT INTO entity (name)
    VALUES (btrim(p_name))
    RETURNING id INTO v_entity_id;

    CALL pr_set_entity_scope(v_entity_id, p_category_ids, p_area_types, p_area_ids);

    RETURN v_entity_id;
END;
$$;

CREATE OR REPLACE PROCEDURE pr_edit_entity(
    p_entity_id    integer,
    p_name         varchar(150),
    p_category_ids integer[],
    p_area_types   text[],
    p_area_ids     text[]
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_name IS NULL OR btrim(p_name) = '' OR char_length(btrim(p_name)) > 150 THEN
        RAISE EXCEPTION 'O nome da entidade é inválido.'
            USING ERRCODE = 'PD400';
    END IF;

    -- O UPDATE bloqueia a linha: duas edições da mesma entidade não misturam categorias nem áreas.
    UPDATE entity e
       SET name = btrim(p_name)
     WHERE e.id = p_entity_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Entidade não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    CALL pr_set_entity_scope(p_entity_id, p_category_ids, p_area_types, p_area_ids);
END;
$$;

-- Só marca a entidade: fn_conta_ativa já recusa as contas dela, e quem foi bloqueado
-- individualmente continua bloqueado quando a entidade volta.
CREATE OR REPLACE PROCEDURE pr_set_entity_blocked(
    p_entity_id  integer,
    p_is_blocked boolean
)
LANGUAGE plpgsql
AS $$
BEGIN
    UPDATE entity e
       SET is_blocked = p_is_blocked
     WHERE e.id = p_entity_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Entidade não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;
END;
$$;

CREATE OR REPLACE FUNCTION fn_management_entity_team(
    p_entity_id integer,
    p_role      varchar(30) DEFAULT NULL,
    p_text      text DEFAULT NULL,
    p_limit     integer DEFAULT 20,
    p_offset    integer DEFAULT 0
)
RETURNS TABLE (
    id         integer,
    name       varchar(100),
    email      varchar(254),
    role       varchar(30),
    is_blocked boolean,
    total      bigint
)
LANGUAGE plpgsql
STABLE
AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM entity e WHERE e.id = p_entity_id) THEN
        RAISE EXCEPTION 'Entidade não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    RETURN QUERY
    SELECT
        u.id,
        u.name,
        u.email,
        r.role,
        u.is_blocked,
        count(*) OVER ()::bigint
    FROM users u
    INNER JOIN roles r ON r.id = u.role_id
    WHERE u.entity_id = p_entity_id
      AND NOT u.is_deleted
      AND (p_role IS NULL OR r.role = p_role)
      AND (
          NULLIF(btrim(p_text), '') IS NULL
          OR u.name  ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
          OR u.email ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
      )
    ORDER BY lower(u.name) ASC, u.id ASC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
END;
$$;
