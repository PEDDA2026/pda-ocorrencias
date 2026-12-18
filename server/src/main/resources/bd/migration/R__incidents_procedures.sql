-- Procedures de escrita da área de ocorrências (PEDDA-23).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Cria uma ocorrência com as suas categorias e fotos e devolve o id.
-- x é longitude e y latitude; a função corre inteira ou nada fica gravado.
CREATE OR REPLACE FUNCTION pr_create_incident(
    p_user_id      integer,
    p_title        varchar(150),
    p_description  text,
    p_x            double precision,
    p_y            double precision,
    p_freguesia_id varchar(6),
    p_category_ids integer[],
    p_photos       text[]
)
RETURNS integer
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

    -- Só o limite da tabela; a regra dos 5 a 100 caracteres vive em IncidentValidation (core).
    IF v_title IS NULL OR v_title = '' OR length(v_title) > 150 THEN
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

    IF cardinality(p_photos) > 6 THEN
        RAISE EXCEPTION 'Pode anexar no máximo 6 fotografias.'
            USING ERRCODE = 'PD400';
    END IF;

    INSERT INTO incident (title, description, x, y, state_id, reporter_user_id, freguesia_id)
    VALUES (
        v_title,
        p_description,
        p_x,
        p_y,
        (SELECT s.id FROM state s WHERE s.state = 'REPORTADA'),
        p_user_id,
        p_freguesia_id
    )
    RETURNING id INTO v_incident_id;

    INSERT INTO incident_category (incident_id, category_id)
    SELECT DISTINCT v_incident_id, unnest(p_category_ids);

    INSERT INTO incident_foto (incident_id, foto)
    SELECT v_incident_id, p.foto
      FROM unnest(p_photos) WITH ORDINALITY AS p(foto, ordinality)
     ORDER BY p.ordinality;

    RETURN v_incident_id;
END;
$$;
