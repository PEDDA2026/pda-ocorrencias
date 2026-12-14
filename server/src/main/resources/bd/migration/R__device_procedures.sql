-- Funções e procedures dos telemóveis registados para push (PEDDA-54).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Regista o telemóvel na conta. Se já estava noutra conta, passa para esta.
CREATE OR REPLACE PROCEDURE pr_save_device(
    p_installation_id varchar(255),
    p_user_id         integer
)
LANGUAGE plpgsql
AS $$
BEGIN
    IF p_installation_id IS NULL OR btrim(p_installation_id) = '' THEN
        RAISE EXCEPTION 'O id de instalação é obrigatório.'
            USING ERRCODE = 'PD400';
    END IF;

    INSERT INTO device (installation_id, user_id)
    VALUES (btrim(p_installation_id), p_user_id)
    ON CONFLICT (installation_id) DO UPDATE
        SET user_id    = EXCLUDED.user_id,
            updated_at = now();
END;
$$;


-- Terminar sessão: só apaga se o telemóvel ainda for desta conta.
-- Se já não existir, não faz nada.
CREATE OR REPLACE PROCEDURE pr_delete_device(
    p_installation_id varchar(255),
    p_user_id         integer
)
LANGUAGE plpgsql
AS $$
BEGIN
    DELETE FROM device d
     WHERE d.installation_id = btrim(p_installation_id)
       AND d.user_id = p_user_id;
END;
$$;


-- O Firebase respondeu que esta instalação já não existe (ex.: app desinstalada).
CREATE OR REPLACE PROCEDURE pr_delete_invalid_device(
    p_installation_id varchar(255)
)
LANGUAGE plpgsql
AS $$
BEGIN
    DELETE FROM device d
     WHERE d.installation_id = p_installation_id;
END;
$$;


-- Telemóveis das contas indicadas, sem as contas bloqueadas ou apagadas.
-- plpgsql e não sql: fn_conta_ativa é criada depois (R__users_procedures),
-- e uma função sql exigia que ela já existisse numa BD nova.
CREATE OR REPLACE FUNCTION fn_devices_by_users(p_user_ids integer[])
RETURNS TABLE (
    installation_id varchar(255),
    user_id         integer
)
LANGUAGE plpgsql
STABLE
AS $$
BEGIN
    RETURN QUERY
    SELECT d.installation_id, d.user_id
      FROM device d
     WHERE d.user_id = ANY (p_user_ids)
       AND fn_conta_ativa(d.user_id);
END;
$$;
