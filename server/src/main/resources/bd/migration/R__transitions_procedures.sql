-- Funções e procedures das transições de estado das ocorrências (PEDDA-86).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Diz se a ocorrência está encaminhada para a entidade. A regra é a da listagem da entidade:
-- os filtros só reduzem a procura, e percorrem-se as páginas porque cada uma tem no máximo 50.
CREATE OR REPLACE FUNCTION fn_incident_routed_to_entity(
    p_incident_id integer,
    p_entity_id   integer
)
RETURNS boolean
LANGUAGE plpgsql
AS $$
DECLARE
    c_page_size CONSTANT integer := 50;
    v_offset    integer := 0;
    v_found     boolean;
BEGIN
    LOOP
        SELECT bool_or(l.id = p_incident_id) INTO v_found
          FROM incident i
          CROSS JOIN LATERAL fn_incidents_by_entity(
              p_entity_id    => p_entity_id,
              p_text         => i.title,
              p_state_id     => i.state_id,
              p_freguesia_id => i.freguesia_id,
              p_limit        => c_page_size,
              p_offset       => v_offset
          ) l
         WHERE i.id = p_incident_id;

        IF v_found IS NULL THEN
            RETURN false;
        ELSIF v_found THEN
            RETURN true;
        END IF;

        v_offset := v_offset + c_page_size;
    END LOOP;
END;
$$;

-- Muda o estado da ocorrência e devolve o id do autor:
--   GESTOR_ENTIDADE:
--     - Atribuir um técnico (TÉCNICO ATRIBUÍDO) em qualquer estado aberto: exige p_technician_id ativo da
--       mesma entidade, e a ocorrência encaminhada para ela ou já com um técnico seu.
--     - REPORTADA / TÉCNICO ATRIBUÍDO / EM ANÁLISE -> FECHADA: fecha a ocorrência para todas as entidades.
--       Exige um técnico seu na ocorrência ou, se ninguém pegou nela, que esteja encaminhada para a entidade.
--     - Voltar a REPORTADA não é manual: acontece apenas ao remover o último técnico (pr_unassign_technician).
--     - Passar a EM ANÁLISE é exclusivo do técnico atribuído.
--   TECNICO (atribuído à ocorrência):
--     - TÉCNICO ATRIBUÍDO <-> EM ANÁLISE; só recua se não houver técnicos de outra entidade.
-- Várias entidades podem trabalhar na mesma ocorrência, que tem um só estado: o de maior peso (state.weight).
CREATE OR REPLACE FUNCTION pr_transition_incident(
    p_incident_id   integer,
    p_user_id       integer,
    p_state         varchar(30),
    p_technician_id integer
)
RETURNS integer
LANGUAGE plpgsql
AS $$
DECLARE
    v_role               varchar(30);
    v_entity_id          integer;
    v_state_id           integer;
    v_state              varchar(30);
    v_author_id          integer;
    v_technician_role    varchar(30);
    v_technician_entity  integer;
    v_technician_blocked boolean;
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
        RAISE EXCEPTION 'Apenas técnicos e gestores de entidade podem mudar o estado das ocorrências.'
            USING ERRCODE = 'PD403';
    END IF;

    IF p_state NOT IN ('REPORTADA', 'TÉCNICO ATRIBUÍDO', 'EM ANÁLISE', 'FECHADA') THEN
        RAISE EXCEPTION 'Estado inválido.'
            USING ERRCODE = 'PD400';
    END IF;

    -- Sem JOIN a state, pela mesma razão que em pr_create_response.
    SELECT i.state_id, i.reporter_user_id INTO v_state_id, v_author_id
      FROM incident i
     WHERE i.id = p_incident_id
       AND NOT i.is_hidden
       FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Ocorrência não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    -- A autorização vem antes do estado.
    IF v_role = 'TECNICO' THEN
        IF NOT EXISTS (
            SELECT 1
              FROM assignedTechnician a
             WHERE a.incident_id = p_incident_id
               AND a.assigned_technician_id = p_user_id
        ) THEN
            RAISE EXCEPTION 'Apenas técnicos atribuídos à ocorrência podem mudar o estado.'
                USING ERRCODE = 'PD403';
        END IF;
    ELSIF NOT fn_entity_has_technician(p_incident_id, v_entity_id) THEN
        IF NOT fn_incident_routed_to_entity(p_incident_id, v_entity_id) THEN
            RAISE EXCEPTION 'A ocorrência não está encaminhada para a sua entidade.'
                USING ERRCODE = 'PD403';
        END IF;

        IF p_state = 'FECHADA'
           AND EXISTS (SELECT 1 FROM assignedTechnician a WHERE a.incident_id = p_incident_id) THEN
            RAISE EXCEPTION 'Só pode fechar a ocorrência uma entidade com técnicos atribuídos.'
                USING ERRCODE = 'PD403';
        END IF;
    END IF;

    SELECT s.state INTO v_state FROM state s WHERE s.id = v_state_id;

    IF v_role = 'TECNICO' THEN
        IF p_technician_id IS NOT NULL THEN
            RAISE EXCEPTION 'Apenas o gestor da entidade pode atribuir técnicos.'
                USING ERRCODE = 'PD403';
        END IF;

        IF p_state NOT IN ('TÉCNICO ATRIBUÍDO', 'EM ANÁLISE') THEN
            RAISE EXCEPTION 'O técnico só pode alternar o estado entre TÉCNICO ATRIBUÍDO e EM ANÁLISE.'
                USING ERRCODE = 'PD403';
        END IF;

        IF v_state NOT IN ('TÉCNICO ATRIBUÍDO', 'EM ANÁLISE') THEN
            RAISE EXCEPTION 'A ocorrência não pode passar de % para %.', v_state, p_state
                USING ERRCODE = 'PD409';
        END IF;

        IF v_state = p_state THEN
            RAISE EXCEPTION 'A ocorrência já está no estado %.', v_state
                USING ERRCODE = 'PD409';
        END IF;

        IF p_state = 'TÉCNICO ATRIBUÍDO' AND EXISTS (
            SELECT 1
              FROM assignedTechnician a
              INNER JOIN users u ON u.id = a.assigned_technician_id
             WHERE a.incident_id = p_incident_id
               AND u.entity_id <> v_entity_id
        ) THEN
            RAISE EXCEPTION 'A ocorrência tem técnicos de outra entidade e não pode recuar para %.', p_state
                USING ERRCODE = 'PD409';
        END IF;
    ELSE
        IF p_state = 'REPORTADA' THEN
            RAISE EXCEPTION 'Para voltar a REPORTADA remova os técnicos atribuídos.'
                USING ERRCODE = 'PD409';
        END IF;

        IF p_state = 'EM ANÁLISE' THEN
            RAISE EXCEPTION 'Só um técnico atribuído pode passar a ocorrência a em análise.'
                USING ERRCODE = 'PD403';
        END IF;

        IF p_state = 'TÉCNICO ATRIBUÍDO' THEN
            IF v_state = 'FECHADA' THEN
                RAISE EXCEPTION 'A ocorrência não pode passar de % para %.', v_state, p_state
                    USING ERRCODE = 'PD409';
            END IF;

            IF p_technician_id IS NULL THEN
                RAISE EXCEPTION 'Indique o técnico a atribuir.'
                    USING ERRCODE = 'PD400';
            END IF;

            -- O lock evita atribuir um técnico que está a ser apagado ou mudado de entidade.
            SELECT r.role, u.entity_id, u.is_blocked
              INTO v_technician_role, v_technician_entity, v_technician_blocked
              FROM users u
              INNER JOIN roles r ON r.id = u.role_id
             WHERE u.id = p_technician_id
               AND NOT u.is_deleted
               FOR SHARE OF u;

            IF v_technician_role IS DISTINCT FROM 'TECNICO' THEN
                RAISE EXCEPTION 'O utilizador indicado não é um técnico.'
                    USING ERRCODE = 'PD400';
            END IF;

            IF v_technician_entity IS DISTINCT FROM v_entity_id THEN
                RAISE EXCEPTION 'O técnico é de outra entidade.'
                    USING ERRCODE = 'PD403';
            END IF;

            IF v_technician_blocked THEN
                RAISE EXCEPTION 'A conta do técnico está bloqueada.'
                    USING ERRCODE = 'PD400';
            END IF;

            INSERT INTO assignedTechnician (incident_id, assigned_technician_id)
            VALUES (p_incident_id, p_technician_id)
            ON CONFLICT (incident_id, assigned_technician_id) DO NOTHING;

            IF NOT FOUND THEN
                RAISE EXCEPTION 'Este técnico já está atribuído à ocorrência.'
                    USING ERRCODE = 'PD409';
            END IF;

        ELSIF p_state = 'FECHADA' THEN
            IF p_technician_id IS NOT NULL THEN
                RAISE EXCEPTION 'O técnico só se indica ao atribuir.'
                    USING ERRCODE = 'PD400';
            END IF;

            IF v_state = 'FECHADA' THEN
                RAISE EXCEPTION 'A ocorrência já está no estado FECHADA.'
                    USING ERRCODE = 'PD409';
            END IF;
        END IF;
    END IF;

    -- O gestor nunca faz a ocorrência recuar: entre o estado atual e o pedido fica o de maior peso.
    UPDATE incident
       SET state_id = (
           SELECT s.id
             FROM state s
            WHERE s.state = p_state
               OR (v_role = 'GESTOR_ENTIDADE' AND s.id = v_state_id)
            ORDER BY s.weight DESC
            LIMIT 1
       )
     WHERE id = p_incident_id;

    RETURN v_author_id;
END;
$$;

-- Remove um técnico atribuído à ocorrência (apenas GESTOR_ENTIDADE da entidade do técnico,
-- enquanto a ocorrência não estiver FECHADA).
-- O estado mantém-se enquanto houver técnicos, de qualquer entidade; sem nenhum, volta a REPORTADA.
CREATE OR REPLACE FUNCTION pr_unassign_technician(
    p_incident_id   integer,
    p_user_id       integer,
    p_technician_id integer
)
RETURNS TABLE (
    author_id            integer,
    reverted_to_reported boolean
)
LANGUAGE plpgsql
AS $$
DECLARE
    v_role              varchar(30);
    v_entity_id         integer;
    v_state_id          integer;
    v_state             varchar(30);
    v_author_id         integer;
    v_technician_entity integer;
    v_has_remaining     boolean;
    v_reverted          boolean := false;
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

    IF v_role <> 'GESTOR_ENTIDADE' THEN
        RAISE EXCEPTION 'Apenas o gestor da entidade pode remover técnicos atribuídos.'
            USING ERRCODE = 'PD403';
    END IF;

    SELECT i.state_id, i.reporter_user_id INTO v_state_id, v_author_id
      FROM incident i
     WHERE i.id = p_incident_id
       AND NOT i.is_hidden
       FOR UPDATE;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Ocorrência não encontrada.'
            USING ERRCODE = 'PD404';
    END IF;

    SELECT u.entity_id INTO v_technician_entity
      FROM assignedTechnician a
      INNER JOIN users u ON u.id = a.assigned_technician_id
     WHERE a.incident_id = p_incident_id
       AND a.assigned_technician_id = p_technician_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Técnico não está atribuído a esta ocorrência.'
            USING ERRCODE = 'PD404';
    END IF;

    IF v_technician_entity IS DISTINCT FROM v_entity_id THEN
        RAISE EXCEPTION 'O técnico é de outra entidade.'
            USING ERRCODE = 'PD403';
    END IF;

    SELECT s.state INTO v_state FROM state s WHERE s.id = v_state_id;
    IF v_state = 'FECHADA' THEN
        RAISE EXCEPTION 'Não é possível remover técnicos de uma ocorrência fechada.'
            USING ERRCODE = 'PD409';
    END IF;

    DELETE FROM assignedTechnician
     WHERE incident_id = p_incident_id
       AND assigned_technician_id = p_technician_id;

    SELECT EXISTS (
        SELECT 1
          FROM assignedTechnician a
         WHERE a.incident_id = p_incident_id
    ) INTO v_has_remaining;

    IF NOT v_has_remaining AND v_state <> 'REPORTADA' THEN
        UPDATE incident
           SET state_id = (SELECT s.id FROM state s WHERE s.state = 'REPORTADA')
         WHERE id = p_incident_id;
        v_reverted := true;
    END IF;

    RETURN QUERY SELECT v_author_id, v_reverted;
END;
$$;

-- Regra antiga (só a entidade do primeiro técnico): apagada aqui, quando já nenhuma rotina a chama.
DROP FUNCTION IF EXISTS fn_incident_responsible_entity(integer);
