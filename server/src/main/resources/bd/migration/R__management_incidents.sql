-- Moderação das ocorrências pelo gestor da plataforma (PEDDA-80).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

DROP FUNCTION IF EXISTS fn_management_incidents(text, boolean, integer, varchar, integer, integer);
DROP FUNCTION IF EXISTS pr_remove_incident(integer);

-- Ocorrências visíveis E removidas: só para as rotas /management.
--   p_is_hidden          NULL = todas
--   p_min_invalidations  NULL = não filtra
CREATE OR REPLACE FUNCTION fn_management_incidents(
    p_text              text DEFAULT NULL,
    p_is_hidden         boolean DEFAULT NULL,
    p_min_invalidations integer DEFAULT NULL,
    p_freguesia_id      varchar(6) DEFAULT NULL,
    p_limit             integer DEFAULT 20,
    p_offset            integer DEFAULT 0
)
RETURNS TABLE (
    id                  integer,
    invalidations_count bigint,
    total               bigint
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        i.id,
        votes.total AS invalidations_count,
        count(*) OVER ()::bigint AS total
    FROM incident i
    CROSS JOIN LATERAL (
        SELECT count(*)::bigint AS total
          FROM invalid inv
         WHERE inv.incident_id = i.id
    ) votes
    WHERE (p_is_hidden IS NULL OR i.is_hidden = p_is_hidden)
      AND (p_min_invalidations IS NULL OR votes.total >= p_min_invalidations)
      AND (NULLIF(btrim(p_freguesia_id), '') IS NULL OR i.freguesia_id = btrim(p_freguesia_id))
      AND (
          NULLIF(btrim(p_text), '') IS NULL
          OR i.title ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
          OR i.description ILIKE '%' || replace(replace(replace(btrim(p_text), '\', '\\'), '%', '\%'), '_', '\_') || '%' ESCAPE '\'
      )
    ORDER BY i.date DESC, i.id DESC
    LIMIT LEAST(GREATEST(COALESCE(p_limit, 20), 1), 50)
    OFFSET GREATEST(COALESCE(p_offset, 0), 0);
$$;

-- Remove a ocorrência das listagens e devolve o id do autor.
CREATE OR REPLACE FUNCTION pr_remove_incident(
    p_incident_id integer
)
RETURNS integer
LANGUAGE plpgsql
AS $$
DECLARE
    v_author_id integer;
BEGIN
    UPDATE incident i
       SET is_hidden = true
     WHERE i.id = p_incident_id
       AND NOT i.is_hidden
    RETURNING i.reporter_user_id INTO v_author_id;

    IF NOT FOUND THEN
        IF EXISTS (SELECT 1 FROM incident i WHERE i.id = p_incident_id) THEN
            RAISE EXCEPTION 'A ocorrência já está removida.'
                USING ERRCODE = 'PD409';
        END IF;

        RAISE EXCEPTION 'Ocorrência não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    RETURN v_author_id;
END;
$$;

CREATE OR REPLACE PROCEDURE pr_restore_incident(
    p_incident_id integer
)
LANGUAGE plpgsql
AS $$
BEGIN
    UPDATE incident i
       SET is_hidden = false
     WHERE i.id = p_incident_id
       AND i.is_hidden;

    IF NOT FOUND THEN
        IF EXISTS (SELECT 1 FROM incident i WHERE i.id = p_incident_id) THEN
            RAISE EXCEPTION 'A ocorrência não está removida.'
                USING ERRCODE = 'PD409';
        END IF;

        RAISE EXCEPTION 'Ocorrência não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;
END;
$$;
