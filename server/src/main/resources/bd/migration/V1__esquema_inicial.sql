-- =====================================================================
-- V1__esquema_inicial.sql — Esquema base da base de dados (20 tabelas)
-- =====================================================================
-- Consolidado a partir de sql/schema/ (01_roles .. 16_assigned_technician).
-- Sem SET search_path fixo: o Flyway aplica este script no schema ativo
-- configurado em PDA_DB_SCHEMA (dev, teste, demo).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 1. roles
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS roles (
    id   integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    role varchar(30) NOT NULL UNIQUE
);

INSERT INTO roles (role) VALUES
    ('CIDADAO'),
    ('GESTOR_ENTIDADE'),
    ('TECNICO'),
    ('GESTOR_PLATAFORMA')
ON CONFLICT (role) DO NOTHING;


-- ---------------------------------------------------------------------
-- 2. entity
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS entity (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       varchar(150) NOT NULL,
    is_blocked boolean NOT NULL DEFAULT false
);


-- ---------------------------------------------------------------------
-- 3. users (+ trigger role <-> entity)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       varchar(100) NOT NULL,
    password   text NOT NULL,
    email      varchar(254) NOT NULL UNIQUE,
    entity_id  integer REFERENCES entity (id) ON DELETE CASCADE,
    role_id    integer NOT NULL REFERENCES roles (id),
    is_blocked boolean NOT NULL DEFAULT false,
    is_deleted boolean NOT NULL DEFAULT false
);

CREATE OR REPLACE FUNCTION fn_user_check_entity()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_role varchar(30);
BEGIN
    SELECT role INTO v_role FROM roles WHERE id = NEW.role_id;

    IF v_role IN ('TECNICO', 'GESTOR_ENTIDADE') AND NEW.entity_id IS NULL THEN
        RAISE EXCEPTION 'Um utilizador com role % tem de pertencer a uma entidade', v_role
            USING ERRCODE = 'check_violation';
    END IF;

    IF v_role IN ('CIDADAO', 'GESTOR_PLATAFORMA') AND NEW.entity_id IS NOT NULL THEN
        RAISE EXCEPTION 'Um utilizador com role % não pode pertencer a uma entidade', v_role
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS tg_user_check_entity ON users;
CREATE TRIGGER tg_user_check_entity
    BEFORE INSERT OR UPDATE OF role_id, entity_id ON users
    FOR EACH ROW EXECUTE FUNCTION fn_user_check_entity();


-- ---------------------------------------------------------------------
-- 4. state
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS state (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    state      varchar(30) NOT NULL UNIQUE,
    text_color char(7) CHECK (text_color ~ '^#[0-9A-Fa-f]{6}$'),
    bg_color   char(7) CHECK (bg_color   ~ '^#[0-9A-Fa-f]{6}$')
);

INSERT INTO state (state) VALUES
    ('REPORTADA'),
    ('TECNICO_ATRIBUIDO'),
    ('EM_ANALISE'),
    ('FECHADA')
ON CONFLICT (state) DO NOTHING;


-- ---------------------------------------------------------------------
-- 5. category
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS category (
    id       integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category varchar(100) NOT NULL,
    radius   integer NOT NULL CHECK (radius BETWEEN 100 AND 100000)
);


-- ---------------------------------------------------------------------
-- 6. distrito, concelho, freguesia
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS distrito (
    id   integer PRIMARY KEY,
    name varchar(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS concelho (
    id          integer PRIMARY KEY,
    name        varchar(100) NOT NULL,
    distrito_id integer NOT NULL REFERENCES distrito (id)
);

CREATE TABLE IF NOT EXISTS freguesia (
    id          integer PRIMARY KEY,
    name        varchar(150) NOT NULL,
    concelho_id integer NOT NULL REFERENCES concelho (id)
);

CREATE INDEX IF NOT EXISTS ix_concelho_distrito  ON concelho  (distrito_id);
CREATE INDEX IF NOT EXISTS ix_freguesia_concelho ON freguesia (concelho_id);


-- ---------------------------------------------------------------------
-- 7. incident
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS incident (
    id               integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    title            varchar(150) NOT NULL CHECK (btrim(title) <> ''),
    description      text NOT NULL DEFAULT '',
    x                double precision NOT NULL CHECK (x BETWEEN -180 AND 180),
    y                double precision NOT NULL CHECK (y BETWEEN -90 AND 90),
    date             timestamptz NOT NULL DEFAULT now(),
    state_id         integer NOT NULL REFERENCES state (id),
    reporter_user_id integer NOT NULL REFERENCES users (id),
    freguesia_id     integer REFERENCES freguesia (id),
    is_hidden        boolean NOT NULL DEFAULT false
);

CREATE INDEX IF NOT EXISTS ix_incident_state     ON incident (state_id);
CREATE INDEX IF NOT EXISTS ix_incident_reporter  ON incident (reporter_user_id);
CREATE INDEX IF NOT EXISTS ix_incident_freguesia ON incident (freguesia_id);
CREATE INDEX IF NOT EXISTS ix_incident_date      ON incident (date DESC);


-- ---------------------------------------------------------------------
-- 8. incident_category
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS incident_category (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_id integer NOT NULL REFERENCES category (id),
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    CONSTRAINT uq_incident_category UNIQUE (incident_id, category_id)
);

CREATE INDEX IF NOT EXISTS ix_incident_category_category
    ON incident_category (category_id);


-- ---------------------------------------------------------------------
-- 9. area_expertise
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS area_expertise (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entity_id   integer NOT NULL REFERENCES entity (id)   ON DELETE CASCADE,
    category_id integer NOT NULL REFERENCES category (id) ON DELETE CASCADE,
    CONSTRAINT uq_area_expertise UNIQUE (entity_id, category_id)
);

CREATE INDEX IF NOT EXISTS ix_area_expertise_category
    ON area_expertise (category_id);


-- ---------------------------------------------------------------------
-- 10. area_operation
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS area_operation (
    id           integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    freguesia_id integer NOT NULL REFERENCES freguesia (id),
    entity_id    integer NOT NULL REFERENCES entity (id) ON DELETE CASCADE,
    CONSTRAINT uq_area_operation UNIQUE (entity_id, freguesia_id)
);

CREATE INDEX IF NOT EXISTS ix_area_operation_freguesia
    ON area_operation (freguesia_id);


-- ---------------------------------------------------------------------
-- 11. incident_foto (+ trigger máx. 6 fotos)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS incident_foto (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    foto        varchar(500) NOT NULL UNIQUE CHECK (btrim(foto) <> '')
);

CREATE INDEX IF NOT EXISTS ix_incident_foto_incident
    ON incident_foto (incident_id);

CREATE OR REPLACE FUNCTION fn_incident_foto_max()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    c_max   CONSTANT integer := 6;
    v_total integer;
BEGIN
    SELECT count(*) INTO v_total
      FROM incident_foto
     WHERE incident_id = NEW.incident_id
       AND id IS DISTINCT FROM NEW.id;

    IF v_total >= c_max THEN
        RAISE EXCEPTION 'A ocorrência % já tem % fotos (máximo %)', NEW.incident_id, v_total, c_max
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS tg_incident_foto_max ON incident_foto;
CREATE TRIGGER tg_incident_foto_max
    BEFORE INSERT OR UPDATE OF incident_id ON incident_foto
    FOR EACH ROW EXECUTE FUNCTION fn_incident_foto_max();


-- ---------------------------------------------------------------------
-- 12. valid e invalid (+ trigger exclusividade mútua)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS valid (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    user_id     integer NOT NULL REFERENCES users (id)    ON DELETE CASCADE,
    CONSTRAINT uq_valid UNIQUE (incident_id, user_id)
);

CREATE TABLE IF NOT EXISTS invalid (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    user_id     integer NOT NULL REFERENCES users (id)    ON DELETE CASCADE,
    CONSTRAINT uq_invalid UNIQUE (incident_id, user_id)
);

CREATE INDEX IF NOT EXISTS ix_valid_user   ON valid   (user_id);
CREATE INDEX IF NOT EXISTS ix_invalid_user ON invalid (user_id);

CREATE OR REPLACE FUNCTION fn_valid_exclusive()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_exists boolean;
BEGIN
    IF TG_TABLE_NAME = 'valid' THEN
        SELECT EXISTS (SELECT 1 FROM invalid
                        WHERE incident_id = NEW.incident_id
                          AND user_id     = NEW.user_id) INTO v_exists;
    ELSE
        SELECT EXISTS (SELECT 1 FROM valid
                        WHERE incident_id = NEW.incident_id
                          AND user_id     = NEW.user_id) INTO v_exists;
    END IF;

    IF v_exists THEN
        RAISE EXCEPTION 'O utilizador % já tem a posição contrária na ocorrência % (tem de a retirar primeiro)',
            NEW.user_id, NEW.incident_id
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS tg_valid_exclusive ON valid;
CREATE TRIGGER tg_valid_exclusive
    BEFORE INSERT OR UPDATE ON valid
    FOR EACH ROW EXECUTE FUNCTION fn_valid_exclusive();

DROP TRIGGER IF EXISTS tg_invalid_exclusive ON invalid;
CREATE TRIGGER tg_invalid_exclusive
    BEFORE INSERT OR UPDATE ON invalid
    FOR EACH ROW EXECUTE FUNCTION fn_valid_exclusive();


-- ---------------------------------------------------------------------
-- 13. interaction ("Relevante")
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS interaction (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    user_id     integer NOT NULL REFERENCES users (id)    ON DELETE CASCADE,
    CONSTRAINT uq_interaction UNIQUE (incident_id, user_id)
);

CREATE INDEX IF NOT EXISTS ix_interaction_user
    ON interaction (user_id);


-- ---------------------------------------------------------------------
-- 14. response e response_foto
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS response (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    incident_id integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    user_id     integer NOT NULL REFERENCES users (id),
    description text NOT NULL CHECK (btrim(description) <> ''),
    date        timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ix_response_incident ON response (incident_id, date);
CREATE INDEX IF NOT EXISTS ix_response_user     ON response (user_id);

CREATE TABLE IF NOT EXISTS response_foto (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    response_id integer NOT NULL REFERENCES response (id) ON DELETE CASCADE,
    foto        varchar(500) NOT NULL UNIQUE CHECK (btrim(foto) <> '')
);

CREATE INDEX IF NOT EXISTS ix_response_foto_response
    ON response_foto (response_id);


-- ---------------------------------------------------------------------
-- 15. notification_place
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS notification_place (
    id        integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id   integer NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    freguesia integer NOT NULL REFERENCES freguesia (id),
    CONSTRAINT uq_notification_place UNIQUE (user_id, freguesia)
);

CREATE INDEX IF NOT EXISTS ix_notification_place_freguesia
    ON notification_place (freguesia);


-- ---------------------------------------------------------------------
-- 16. assignedTechnician (+ trigger só TECNICO)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS assignedTechnician (
    id                     integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    assigned_technician_id integer NOT NULL REFERENCES users (id),
    incident_id            integer NOT NULL REFERENCES incident (id) ON DELETE CASCADE,
    CONSTRAINT uq_assignedtechnician UNIQUE (incident_id, assigned_technician_id)
);

CREATE INDEX IF NOT EXISTS ix_assignedtechnician_technician
    ON assignedTechnician (assigned_technician_id);

CREATE OR REPLACE FUNCTION fn_assigned_technician_check_role()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    v_role varchar(30);
BEGIN
    SELECT r.role INTO v_role
      FROM users u JOIN roles r ON r.id = u.role_id
     WHERE u.id = NEW.assigned_technician_id;

    IF v_role IS NOT NULL AND v_role <> 'TECNICO' THEN
        RAISE EXCEPTION 'O utilizador % não é técnico (é %)', NEW.assigned_technician_id, v_role
            USING ERRCODE = 'check_violation';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS tg_assigned_technician_check_role ON assignedTechnician;
CREATE TRIGGER tg_assigned_technician_check_role
    BEFORE INSERT OR UPDATE OF assigned_technician_id ON assignedTechnician
    FOR EACH ROW EXECUTE FUNCTION fn_assigned_technician_check_role();
