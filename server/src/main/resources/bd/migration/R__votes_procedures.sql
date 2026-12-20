-- Funções e procedures de confirmar e marcar como relevante (PEDDA-87).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Bloqueia a ocorrência até ao fim da transação e recusa quem não pode dar opinião sobre ela.
CREATE OR REPLACE FUNCTION fn_lock_incident_for_citizen(
    p_incident_id integer,
    p_user_id     integer
)
RETURNS incident
LANGUAGE plpgsql
AS $$
DECLARE
    v_role     varchar(30);
    v_incident incident;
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
        RAISE EXCEPTION 'Apenas cidadãos podem confirmar ocorrências ou marcá-las como relevantes.'
            USING ERRCODE = 'PD403';
    END IF;

    SELECT i.* INTO v_incident
      FROM incident i
     WHERE i.id = p_incident_id
       AND NOT i.is_hidden
       FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Ocorrência não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    IF v_incident.reporter_user_id = p_user_id THEN
        RAISE EXCEPTION 'Não pode fazer isto na sua própria ocorrência.'
            USING ERRCODE = 'PD409';
    END IF;

    RETURN v_incident;
END;
$$;

-- Verificações comuns a confirmar e invalidar (PEDDA-61). x é longitude e y latitude.
-- A ocorrência fica bloqueada: quem chama grava na mesma transação.
CREATE OR REPLACE FUNCTION fn_check_incident_vote(
    p_incident_id integer,
    p_user_id     integer,
    p_x           double precision,
    p_y           double precision
)
RETURNS void
LANGUAGE plpgsql
AS $$
DECLARE
    v_incident incident;
    v_radius   integer;
    v_distance double precision;
BEGIN
    -- NaN também é recusado: o PostgreSQL considera-o maior do que qualquer número.
    IF p_x IS NULL OR p_y IS NULL
       OR p_x NOT BETWEEN -180 AND 180
       OR p_y NOT BETWEEN -90 AND 90 THEN
        RAISE EXCEPTION 'A sua localização não é válida.'
            USING ERRCODE = 'PD400';
    END IF;

    v_incident := fn_lock_incident_for_citizen(p_incident_id, p_user_id);

    IF EXISTS (SELECT 1 FROM valid v WHERE v.incident_id = p_incident_id AND v.user_id = p_user_id) THEN
        RAISE EXCEPTION 'Já confirmou esta ocorrência.'
            USING ERRCODE = 'PD409';
    END IF;

    IF EXISTS (SELECT 1 FROM invalid i WHERE i.incident_id = p_incident_id AND i.user_id = p_user_id) THEN
        RAISE EXCEPTION 'Já invalidou esta ocorrência.'
            USING ERRCODE = 'PD409';
    END IF;

    IF NOT EXISTS (SELECT 1 FROM state s WHERE s.id = v_incident.state_id AND s.state = 'REPORTADA') THEN
        RAISE EXCEPTION 'A ocorrência já está a ser tratada ou foi fechada.'
            USING ERRCODE = 'PD409';
    END IF;

    SELECT min(c.radius) INTO v_radius
      FROM incident_category ic
      INNER JOIN category c ON c.id = ic.category_id
     WHERE ic.incident_id = p_incident_id;

    -- A mesma fórmula da distância mostrada nas listagens.
    v_distance := 6371000.0 * acos(LEAST(1.0, GREATEST(-1.0,
        cos(radians(p_y)) * cos(radians(v_incident.y)) * cos(radians(v_incident.x) - radians(p_x)) +
        sin(radians(p_y)) * sin(radians(v_incident.y))
    )));

    IF (v_distance <= v_radius) IS NOT TRUE THEN
        RAISE EXCEPTION 'Está demasiado longe da ocorrência.'
            USING ERRCODE = 'PD403';
    END IF;
END;
$$;

-- Confirma a ocorrência e devolve o total de confirmações. O estado não muda.
CREATE OR REPLACE FUNCTION pr_validate_incident(
    p_incident_id integer,
    p_user_id     integer,
    p_x           double precision,
    p_y           double precision
)
RETURNS integer
LANGUAGE plpgsql
AS $$
BEGIN
    PERFORM fn_check_incident_vote(p_incident_id, p_user_id, p_x, p_y);

    INSERT INTO valid (incident_id, user_id)
    VALUES (p_incident_id, p_user_id);

    RETURN (SELECT count(*) FROM valid v WHERE v.incident_id = p_incident_id);
END;
$$;

-- Invalida a ocorrência (não existe / já não se verifica) e devolve o total de invalidações (PEDDA-61).
-- O estado e a visibilidade não mudam: a sinalização ao gestor é calculada pelo limite.
CREATE OR REPLACE FUNCTION pr_invalidate_incident(
    p_incident_id integer,
    p_user_id     integer,
    p_x           double precision,
    p_y           double precision
)
RETURNS integer
LANGUAGE plpgsql
AS $$
BEGIN
    PERFORM fn_check_incident_vote(p_incident_id, p_user_id, p_x, p_y);

    INSERT INTO invalid (incident_id, user_id)
    VALUES (p_incident_id, p_user_id);

    RETURN (SELECT count(*) FROM invalid i WHERE i.incident_id = p_incident_id);
END;
$$;

-- Marca ou desmarca a ocorrência como relevante (idempotente) e devolve o total.
CREATE OR REPLACE FUNCTION pr_set_interaction(
    p_incident_id integer,
    p_user_id     integer,
    p_is_relevant boolean
)
RETURNS integer
LANGUAGE plpgsql
AS $$
BEGIN
    PERFORM fn_lock_incident_for_citizen(p_incident_id, p_user_id);

    IF p_is_relevant THEN
        INSERT INTO interaction (incident_id, user_id)
        VALUES (p_incident_id, p_user_id)
        ON CONFLICT (incident_id, user_id) DO NOTHING;
    ELSE
        DELETE FROM interaction i
         WHERE i.incident_id = p_incident_id
           AND i.user_id = p_user_id;
    END IF;

    RETURN (SELECT count(*) FROM interaction i WHERE i.incident_id = p_incident_id);
END;
$$;
