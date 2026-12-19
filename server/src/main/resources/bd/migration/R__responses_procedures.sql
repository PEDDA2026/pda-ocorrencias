-- Funções e procedures das respostas a ocorrências (PEDDA-88).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Entidade responsável: a do primeiro técnico atribuído; nulo se ninguém assumiu.
CREATE OR REPLACE FUNCTION fn_incident_responsible_entity(
    p_incident_id integer
)
RETURNS integer
LANGUAGE sql
STABLE
AS $$
    SELECT u.entity_id
      FROM assignedTechnician a
      INNER JOIN users u ON u.id = a.assigned_technician_id
     WHERE a.incident_id = p_incident_id
     ORDER BY a.id
     LIMIT 1;
$$;

DROP FUNCTION IF EXISTS pr_create_response(integer, integer, text, text[]);

-- Grava a resposta com as suas fotos, notifica o autor e devolve os dois ids.
-- Com is_repeated, o envio p_client_id já tinha sido recebido: nada é gravado e ninguém é notificado.
-- Não altera o estado da ocorrência; a função corre inteira ou nada fica gravado.
CREATE OR REPLACE FUNCTION pr_create_response(
    p_incident_id integer,
    p_user_id     integer,
    p_description text,
    p_photos      text[],
    p_client_id   uuid
)
RETURNS TABLE (
    response_id integer,
    author_id   integer,
    is_repeated boolean
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role               varchar(30);
    v_entity_id          integer;
    v_description        text := btrim(p_description);
    v_state_id           integer;
    v_author_id          integer;
    v_responsible_entity integer;
    v_response_id        integer;
    v_repeated_incident  integer;
BEGIN
    SELECT r.role, u.entity_id INTO v_role, v_entity_id
      FROM users u
      INNER JOIN roles r ON r.id = u.role_id
     WHERE u.id = p_user_id
       AND NOT u.is_deleted;

    IF v_role IS NULL THEN
        RAISE EXCEPTION 'Conta não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    IF v_role NOT IN ('TECNICO', 'GESTOR_ENTIDADE') THEN
        RAISE EXCEPTION 'Apenas técnicos e gestores de entidade podem responder a ocorrências.'
            USING ERRCODE = 'PD403';
    END IF;

    IF v_description IS NULL OR v_description = '' THEN
        RAISE EXCEPTION 'O texto da resposta é obrigatório.'
            USING ERRCODE = 'PD400';
    END IF;

    IF cardinality(p_photos) > 6 THEN
        RAISE EXCEPTION 'Pode anexar no máximo 6 fotografias.'
            USING ERRCODE = 'PD400';
    END IF;

    -- Sem JOIN a state: se o estado mudasse durante a espera pelo lock, a linha
    -- reavaliada não casaria com a de state e daria um PD404 falso.
    SELECT i.state_id, i.reporter_user_id INTO v_state_id, v_author_id
      FROM incident i
     WHERE i.id = p_incident_id
       AND NOT i.is_hidden
       FOR SHARE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Ocorrência não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    -- A autorização vem antes do estado fechado.
    IF v_role = 'TECNICO' THEN
        IF NOT EXISTS (
            SELECT 1
              FROM assignedTechnician a
             WHERE a.incident_id = p_incident_id
               AND a.assigned_technician_id = p_user_id
        ) THEN
            RAISE EXCEPTION 'Apenas técnicos atribuídos à ocorrência podem responder.'
                USING ERRCODE = 'PD403';
        END IF;
    ELSE
        v_responsible_entity := fn_incident_responsible_entity(p_incident_id);

        IF v_responsible_entity IS NULL THEN
            RAISE EXCEPTION 'A ocorrência ainda não foi assumida por nenhuma entidade.'
                USING ERRCODE = 'PD409';
        END IF;

        IF v_responsible_entity IS DISTINCT FROM v_entity_id THEN
            RAISE EXCEPTION 'A ocorrência é da responsabilidade de outra entidade.'
                USING ERRCODE = 'PD403';
        END IF;
    END IF;

    INSERT INTO response (incident_id, user_id, description, client_id)
    VALUES (p_incident_id, p_user_id, v_description, p_client_id)
    ON CONFLICT (user_id, client_id) DO NOTHING
    RETURNING response.id INTO v_response_id;

    -- Um envio repetido devolve a resposta que já criou, mesmo que a ocorrência tenha sido fechada entretanto.
    IF v_response_id IS NULL THEN
        SELECT r.id, r.incident_id INTO v_response_id, v_repeated_incident
          FROM response r
         WHERE r.user_id = p_user_id
           AND r.client_id = p_client_id;

        IF v_repeated_incident <> p_incident_id THEN
            RAISE EXCEPTION 'Este envio já foi usado noutra ocorrência.'
                USING ERRCODE = 'PD409';
        END IF;

        RETURN QUERY SELECT v_response_id, v_author_id, true;
        RETURN;
    END IF;

    -- Só agora, para não recusar um envio repetido; a exceção desfaz a resposta acabada de inserir.
    IF EXISTS (SELECT 1 FROM state s WHERE s.id = v_state_id AND s.state = 'FECHADA') THEN
        RAISE EXCEPTION 'A ocorrência está fechada e não aceita respostas.'
            USING ERRCODE = 'PD409';
    END IF;

    INSERT INTO response_foto (response_id, foto)
    SELECT v_response_id, p.foto
      FROM unnest(p_photos) WITH ORDINALITY AS p(foto, ordinality)
     ORDER BY p.ordinality;

    -- O lock evita deixar uma notificação numa conta apagada em simultâneo.
    INSERT INTO notification (user_id, incident_id, type, message)
    SELECT u.id, p_incident_id, 'INCIDENT_RESPONSE', 'A sua ocorrência recebeu uma resposta.'
      FROM users u
     WHERE u.id = v_author_id
       AND NOT u.is_deleted
       FOR SHARE;

    RETURN QUERY SELECT v_response_id, v_author_id, false;
END;
$$;
