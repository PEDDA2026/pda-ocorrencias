-- Funções e procedures das áreas de alerta e notificações (PEDDA-22 / PEDDA-91).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Lista as freguesias seguidas pelo cidadão, ordenadas por distrito, concelho e freguesia.
CREATE OR REPLACE FUNCTION fn_alert_areas(p_user_id integer)
RETURNS TABLE (
    freguesia_id   varchar(6),
    freguesia_name varchar(100),
    concelho_id    char(4),
    concelho_name  varchar(100),
    distrito_id    char(2),
    distrito_name  varchar(100)
)
LANGUAGE plpgsql
STABLE
AS $$
DECLARE
    v_role varchar(30);
BEGIN
    SELECT r.role INTO v_role
      FROM users u
      INNER JOIN roles r ON r.id = u.role_id
     WHERE u.id = p_user_id
       AND NOT u.is_deleted;

    IF v_role IS NULL THEN
        RAISE EXCEPTION 'Conta não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    IF v_role <> 'CIDADAO' THEN
        RAISE EXCEPTION 'Apenas cidadãos podem gerir áreas de alerta.'
            USING ERRCODE = 'PD403';
    END IF;

    RETURN QUERY
    SELECT
        f.id,
        f.name,
        c.id,
        c.name,
        d.id,
        d.name
    FROM notification_place np
    INNER JOIN freguesia f ON f.id = np.freguesia
    INNER JOIN concelho c  ON c.id = f.concelho_id
    INNER JOIN distrito d  ON d.id = c.distrito_id
    WHERE np.user_id = p_user_id
    ORDER BY d.name, c.name, f.name;
END;
$$;


-- Segue um distrito, concelho ou freguesia (expandido para freguesias; idempotente).
CREATE OR REPLACE PROCEDURE pr_follow_area(
    p_user_id integer,
    p_type    varchar(20),
    p_area_id varchar(6)
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role    varchar(30);
    v_type    text := upper(btrim(p_type));
    v_area_id text := btrim(p_area_id);
BEGIN
    SELECT r.role INTO v_role
      FROM users u
      INNER JOIN roles r ON r.id = u.role_id
     WHERE u.id = p_user_id
       AND NOT u.is_deleted;

    IF v_role IS NULL THEN
        RAISE EXCEPTION 'Conta não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    IF v_role <> 'CIDADAO' THEN
        RAISE EXCEPTION 'Apenas cidadãos podem seguir áreas de alerta.'
            USING ERRCODE = 'PD403';
    END IF;

    IF v_type IS NULL OR v_type NOT IN ('DISTRITO', 'CONCELHO', 'FREGUESIA') THEN
        RAISE EXCEPTION 'Tipo de área inválido. Use DISTRITO, CONCELHO ou FREGUESIA.'
            USING ERRCODE = 'PD400';
    END IF;

    IF v_area_id IS NULL OR v_area_id = '' THEN
        RAISE EXCEPTION 'O identificador da área é obrigatório.'
            USING ERRCODE = 'PD400';
    END IF;

    IF v_type = 'DISTRITO' THEN
        IF NOT EXISTS (SELECT 1 FROM distrito d WHERE d.id = v_area_id) THEN
            RAISE EXCEPTION 'Distrito não encontrado.'
                USING ERRCODE = 'PD404';
        END IF;

        INSERT INTO notification_place (user_id, freguesia)
        SELECT p_user_id, f.id
          FROM freguesia f
          INNER JOIN concelho c ON c.id = f.concelho_id
         WHERE c.distrito_id = v_area_id
        ON CONFLICT (user_id, freguesia) DO NOTHING;

    ELSIF v_type = 'CONCELHO' THEN
        IF NOT EXISTS (SELECT 1 FROM concelho c WHERE c.id = v_area_id) THEN
            RAISE EXCEPTION 'Concelho não encontrado.'
                USING ERRCODE = 'PD404';
        END IF;

        INSERT INTO notification_place (user_id, freguesia)
        SELECT p_user_id, f.id
          FROM freguesia f
         WHERE f.concelho_id = v_area_id
        ON CONFLICT (user_id, freguesia) DO NOTHING;

    ELSE
        IF NOT EXISTS (SELECT 1 FROM freguesia f WHERE f.id = v_area_id) THEN
            RAISE EXCEPTION 'Freguesia não encontrada.'
                USING ERRCODE = 'PD404';
        END IF;

        INSERT INTO notification_place (user_id, freguesia)
        VALUES (p_user_id, v_area_id)
        ON CONFLICT (user_id, freguesia) DO NOTHING;
    END IF;
END;
$$;


-- Deixa de seguir um distrito, concelho ou freguesia (idempotente: não falha se não seguia).
CREATE OR REPLACE PROCEDURE pr_unfollow_area(
    p_user_id integer,
    p_type    varchar(20),
    p_area_id varchar(6)
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role    varchar(30);
    v_type    text := upper(btrim(p_type));
    v_area_id text := btrim(p_area_id);
BEGIN
    SELECT r.role INTO v_role
      FROM users u
      INNER JOIN roles r ON r.id = u.role_id
     WHERE u.id = p_user_id
       AND NOT u.is_deleted;

    IF v_role IS NULL THEN
        RAISE EXCEPTION 'Conta não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    IF v_role <> 'CIDADAO' THEN
        RAISE EXCEPTION 'Apenas cidadãos podem remover áreas de alerta.'
            USING ERRCODE = 'PD403';
    END IF;

    IF v_type IS NULL OR v_type NOT IN ('DISTRITO', 'CONCELHO', 'FREGUESIA') THEN
        RAISE EXCEPTION 'Tipo de área inválido. Use DISTRITO, CONCELHO ou FREGUESIA.'
            USING ERRCODE = 'PD400';
    END IF;

    IF v_area_id IS NULL OR v_area_id = '' THEN
        RAISE EXCEPTION 'O identificador da área é obrigatório.'
            USING ERRCODE = 'PD400';
    END IF;

    IF v_type = 'DISTRITO' THEN
        IF NOT EXISTS (SELECT 1 FROM distrito d WHERE d.id = v_area_id) THEN
            RAISE EXCEPTION 'Distrito não encontrado.'
                USING ERRCODE = 'PD404';
        END IF;

        DELETE FROM notification_place np
         USING freguesia f
         INNER JOIN concelho c ON c.id = f.concelho_id
         WHERE np.user_id = p_user_id
           AND np.freguesia = f.id
           AND c.distrito_id = v_area_id;

    ELSIF v_type = 'CONCELHO' THEN
        IF NOT EXISTS (SELECT 1 FROM concelho c WHERE c.id = v_area_id) THEN
            RAISE EXCEPTION 'Concelho não encontrado.'
                USING ERRCODE = 'PD404';
        END IF;

        DELETE FROM notification_place np
         USING freguesia f
         WHERE np.user_id = p_user_id
           AND np.freguesia = f.id
           AND f.concelho_id = v_area_id;

    ELSE
        IF NOT EXISTS (SELECT 1 FROM freguesia f WHERE f.id = v_area_id) THEN
            RAISE EXCEPTION 'Freguesia não encontrada.'
                USING ERRCODE = 'PD404';
        END IF;

        DELETE FROM notification_place np
         WHERE np.user_id = p_user_id
           AND np.freguesia = v_area_id;
    END IF;
END;
$$;


-- Notifica quem segue a freguesia da ocorrência, exceto o autor, e devolve os ids das contas notificadas.
-- Sem freguesia ou sem seguidores, devolve um array vazio.
CREATE OR REPLACE FUNCTION pr_notify_area(
    p_incident_id integer
)
RETURNS integer[]
LANGUAGE plpgsql
AS $$
DECLARE
    v_user_ids integer[];
BEGIN
    -- O lock evita deixar uma notificação numa conta apagada em simultâneo.
    WITH follower AS (
        SELECT u.id
          FROM incident i
          INNER JOIN notification_place np ON np.freguesia = i.freguesia_id
          INNER JOIN users u ON u.id = np.user_id
         WHERE i.id = p_incident_id
           AND u.id <> i.reporter_user_id
           AND NOT u.is_blocked
           AND NOT u.is_deleted
         ORDER BY u.id
           FOR SHARE OF u
    ), notified AS (
        INSERT INTO notification (user_id, incident_id, type, message)
        SELECT f.id, p_incident_id, 'INCIDENT_ALERT', 'Nova ocorrência numa área que segues.'
          FROM follower f
        RETURNING user_id
    )
    SELECT COALESCE(array_agg(n.user_id ORDER BY n.user_id), '{}') INTO v_user_ids
      FROM notified n;

    RETURN v_user_ids;
END;
$$;


DROP FUNCTION IF EXISTS fn_notifications(integer, timestamptz, integer);

-- Lista notificações do utilizador (as mais recentes, ou apenas as posteriores a p_since).
-- As de uma ocorrência oculta só são devolvidas ao autor da ocorrência, como em fn_incident_detail.
CREATE OR REPLACE FUNCTION fn_notifications(
    p_user_id integer,
    p_since   timestamptz DEFAULT NULL,
    p_limit   integer     DEFAULT 50
)
RETURNS TABLE (
    id          integer,
    incident_id integer,
    type        varchar(40),
    message     text,
    is_read     boolean,
    created_at  timestamptz,
    incident_title varchar(150),
    freguesia_name varchar(150),
    concelho_name  varchar(100)
)
LANGUAGE plpgsql
STABLE
AS $$
DECLARE
    v_limit integer := COALESCE(p_limit, 50);
BEGIN
    IF v_limit < 1 OR v_limit > 200 THEN
        RAISE EXCEPTION 'O limite deve estar entre 1 e 200.'
            USING ERRCODE = 'PD400';
    END IF;

    RETURN QUERY
    SELECT
        n.id,
        n.incident_id,
        n.type,
        n.message,
        n.is_read,
        n.created_at,
        i.title,
        f.name,
        c.name
    FROM notification n
    LEFT JOIN incident i  ON i.id = n.incident_id
    LEFT JOIN freguesia f ON f.id = i.freguesia_id
    LEFT JOIN concelho c  ON c.id = f.concelho_id
    WHERE n.user_id = p_user_id
      AND (i.id IS NULL OR NOT i.is_hidden OR i.reporter_user_id = p_user_id)
      AND (p_since IS NULL OR n.created_at > p_since)
    ORDER BY n.created_at DESC, n.id DESC
    LIMIT v_limit;
END;
$$;


-- Marca uma notificação do utilizador como lida (ou não lida).
-- Se a notificação não existir ou pertencer a outro utilizador, devolve PD404.
CREATE OR REPLACE PROCEDURE pr_mark_notification_read(
    p_user_id         integer,
    p_notification_id integer,
    p_is_read         boolean DEFAULT true
)
LANGUAGE plpgsql
AS $$
BEGIN
    UPDATE notification n
       SET is_read = COALESCE(p_is_read, true)
     WHERE n.id = p_notification_id
       AND n.user_id = p_user_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Notificação não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;
END;
$$;
