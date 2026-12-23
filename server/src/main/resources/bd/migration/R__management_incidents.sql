-- Moderação das ocorrências pelo gestor da plataforma (PEDDA-80).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

DROP FUNCTION IF EXISTS fn_management_incidents(text, boolean, integer, varchar, integer, integer);
DROP FUNCTION IF EXISTS fn_management_incidents(text, boolean, boolean, integer, integer, varchar, integer, integer);
DROP FUNCTION IF EXISTS pr_remove_incident(integer);

CREATE OR REPLACE FUNCTION fn_management_incidents(
    p_text                     text DEFAULT NULL,
    p_is_hidden                boolean DEFAULT NULL,
    p_only_flagged             boolean DEFAULT false,
    p_min_total_votes          integer DEFAULT 10,
    p_min_invalidation_percent integer DEFAULT 20,
    p_freguesia_id             varchar(6) DEFAULT NULL,
    p_limit                    integer DEFAULT 20,
    p_offset                   integer DEFAULT 0
)
RETURNS TABLE (
    id                       integer,
    invalidations_count      bigint,
    is_possible_false_report boolean,
    total                    bigint
)
LANGUAGE sql
STABLE
AS $$
    SELECT
        i.id,
        votes.invalidations_count,
        votes.is_flagged AS is_possible_false_report,
        count(*) OVER ()::bigint AS total
    FROM incident i
    CROSS JOIN LATERAL (
        SELECT
            inv_c.total AS invalidations_count,
            (
                (val_c.total + inv_c.total) >= GREATEST(COALESCE(p_min_total_votes, 10), 1)
                AND inv_c.total * 100 >= GREATEST(COALESCE(p_min_invalidation_percent, 20), 1) * (val_c.total + inv_c.total)
            ) AS is_flagged
        FROM (
            SELECT count(*)::bigint AS total
              FROM invalid inv
             WHERE inv.incident_id = i.id
        ) inv_c
        CROSS JOIN (
            SELECT count(*)::bigint AS total
              FROM valid v
             WHERE v.incident_id = i.id
        ) val_c
    ) votes
    WHERE (p_is_hidden IS NULL OR i.is_hidden = p_is_hidden)
      AND (NOT COALESCE(p_only_flagged, false) OR votes.is_flagged)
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
