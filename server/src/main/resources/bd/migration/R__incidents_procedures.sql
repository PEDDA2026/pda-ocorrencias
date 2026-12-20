-- Procedures de escrita da área de ocorrências (PEDDA-23).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Regras do título e da posição, comuns a criar e editar. x é longitude e y latitude.
CREATE OR REPLACE FUNCTION fn_check_incident_fields(
    p_title text,
    p_x     double precision,
    p_y     double precision
)
RETURNS void
LANGUAGE plpgsql
AS $$
BEGIN
    -- Só o limite da tabela; o mínimo de 5 caracteres vive em IncidentValidation (core).
    IF p_title IS NULL OR p_title = '' OR length(p_title) > 150 THEN
        RAISE EXCEPTION 'O título é obrigatório e não pode ter mais de 150 caracteres.'
            USING ERRCODE = 'PD400';
    END IF;

    -- NaN também é recusado: o PostgreSQL considera-o maior do que qualquer número.
    IF p_x IS NULL OR p_y IS NULL
       OR p_x NOT BETWEEN -180 AND 180
       OR p_y NOT BETWEEN -90 AND 90 THEN
        RAISE EXCEPTION 'A localização da ocorrência não é válida.'
            USING ERRCODE = 'PD400';
    END IF;
END;
$$;

-- Regras das categorias, comuns a criar e editar.
CREATE OR REPLACE FUNCTION fn_check_incident_categories(
    p_category_ids integer[]
)
RETURNS void
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_category_ids IS NULL OR cardinality(p_category_ids) = 0 THEN
        RAISE EXCEPTION 'Selecione pelo menos uma categoria.'
            USING ERRCODE = 'PD400';
    END IF;

    IF EXISTS (
        SELECT 1
          FROM unnest(p_category_ids) AS p(category_id)
         WHERE NOT EXISTS (SELECT 1 FROM category c WHERE c.id = p.category_id)
    ) THEN
        RAISE EXCEPTION 'Categoria inválida.'
            USING ERRCODE = 'PD400';
    END IF;
END;
$$;

DROP FUNCTION IF EXISTS pr_create_incident(
    integer, varchar, text, double precision, double precision, varchar, integer[], text[]
);
DROP FUNCTION IF EXISTS pr_create_incident(
    integer, varchar, text, double precision, double precision, varchar, integer[], text[], uuid
);

-- Cria uma ocorrência com as suas categorias e fotos, notifica quem segue a freguesia e devolve o id
-- e as contas notificadas.
-- Com is_repeated, o envio p_client_id já tinha sido recebido: nada é gravado, nem as fotos novas,
-- e ninguém é notificado.
-- x é longitude e y latitude; a função corre inteira ou nada fica gravado.
CREATE OR REPLACE FUNCTION pr_create_incident(
    p_user_id      integer,
    p_title        varchar(150),
    p_description  text,
    p_x            double precision,
    p_y            double precision,
    p_freguesia_id varchar(6),
    p_category_ids integer[],
    p_photos       text[],
    p_client_id    uuid
)
RETURNS TABLE (
    incident_id       integer,
    is_repeated       boolean,
    notified_user_ids integer[]
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role        varchar(30);
    v_title       text := btrim(p_title);
    v_incident_id integer;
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
        RAISE EXCEPTION 'Apenas cidadãos podem criar ocorrências.'
            USING ERRCODE = 'PD403';
    END IF;

    -- Um envio repetido devolve a ocorrência que já criou.
    SELECT i.id INTO v_incident_id
      FROM incident i
     WHERE i.reporter_user_id = p_user_id
       AND i.client_id = p_client_id;

    IF FOUND THEN
        RETURN QUERY SELECT v_incident_id, true, '{}'::integer[];
        RETURN;
    END IF;

    PERFORM fn_check_incident_fields(v_title, p_x, p_y);
    PERFORM fn_check_incident_categories(p_category_ids);

    IF cardinality(p_photos) > 6 THEN
        RAISE EXCEPTION 'Pode anexar no máximo 6 fotografias.'
            USING ERRCODE = 'PD400';
    END IF;

    INSERT INTO incident (title, description, x, y, state_id, reporter_user_id, freguesia_id, client_id)
    VALUES (
        v_title,
        p_description,
        p_x,
        p_y,
        (SELECT s.id FROM state s WHERE s.state = 'REPORTADA'),
        p_user_id,
        p_freguesia_id,
        p_client_id
    )
    ON CONFLICT (reporter_user_id, client_id) DO NOTHING
    RETURNING id INTO v_incident_id;

    -- O mesmo envio foi gravado por um pedido simultâneo.
    IF v_incident_id IS NULL THEN
        RETURN QUERY
        SELECT i.id, true, '{}'::integer[]
          FROM incident i
         WHERE i.reporter_user_id = p_user_id
           AND i.client_id = p_client_id;
        RETURN;
    END IF;

    INSERT INTO incident_category (incident_id, category_id)
    SELECT DISTINCT v_incident_id, unnest(p_category_ids);

    INSERT INTO incident_foto (incident_id, foto)
    SELECT v_incident_id, p.foto
      FROM unnest(p_photos) WITH ORDINALITY AS p(foto, ordinality)
     ORDER BY p.ordinality;

    RETURN QUERY SELECT v_incident_id, false, pr_notify_area(v_incident_id);
END;
$$;

-- Edita uma ocorrência; um parâmetro nulo mantém o valor atual e x e y só mudam em conjunto.
-- Só o autor edita, e só enquanto está REPORTADA. Ao mudar a posição, p_freguesia_id substitui a freguesia.
CREATE OR REPLACE PROCEDURE pr_update_incident(
    p_incident_id  integer,
    p_user_id      integer,
    p_title        varchar(150),
    p_description  text,
    p_x            double precision,
    p_y            double precision,
    p_freguesia_id varchar(6),
    p_category_ids integer[]
)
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
        RAISE EXCEPTION 'Apenas cidadãos podem editar ocorrências.'
            USING ERRCODE = 'PD403';
    END IF;

    -- O lock impede que uma mudança de estado se cruze com a edição.
    SELECT i.* INTO v_incident
      FROM incident i
     WHERE i.id = p_incident_id
       FOR UPDATE;

    IF NOT FOUND OR (v_incident.is_hidden AND v_incident.reporter_user_id <> p_user_id) THEN
        RAISE EXCEPTION 'Ocorrência não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    IF v_incident.reporter_user_id <> p_user_id THEN
        RAISE EXCEPTION 'Só o autor pode editar a ocorrência.'
            USING ERRCODE = 'PD403';
    END IF;

    IF v_incident.is_hidden THEN
        RAISE EXCEPTION 'A ocorrência está oculta e não pode ser editada.'
            USING ERRCODE = 'PD409';
    END IF;

    IF NOT EXISTS (SELECT 1 FROM state s WHERE s.id = v_incident.state_id AND s.state = 'REPORTADA') THEN
        RAISE EXCEPTION 'A ocorrência já não pode ser editada, porque já foi assumida por uma entidade.'
            USING ERRCODE = 'PD409';
    END IF;

    IF (p_x IS NULL) <> (p_y IS NULL) THEN
        RAISE EXCEPTION 'A localização da ocorrência não é válida.'
            USING ERRCODE = 'PD400';
    END IF;

    PERFORM fn_check_incident_fields(
        btrim(COALESCE(p_title, v_incident.title)),
        COALESCE(p_x, v_incident.x),
        COALESCE(p_y, v_incident.y)
    );

    UPDATE incident
       SET title        = btrim(COALESCE(p_title, title)),
           description  = COALESCE(p_description, description),
           x            = COALESCE(p_x, x),
           y            = COALESCE(p_y, y),
           freguesia_id = CASE WHEN p_x IS NULL THEN freguesia_id ELSE p_freguesia_id END
     WHERE id = p_incident_id;

    IF p_category_ids IS NOT NULL THEN
        PERFORM fn_check_incident_categories(p_category_ids);

        DELETE FROM incident_category WHERE incident_id = p_incident_id;

        INSERT INTO incident_category (incident_id, category_id)
        SELECT DISTINCT p_incident_id, unnest(p_category_ids);
    END IF;
END;
$$;
