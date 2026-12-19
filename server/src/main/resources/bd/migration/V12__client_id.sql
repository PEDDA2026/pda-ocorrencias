-- Id escolhido pela app em cada envio (PEDDA-55): repetir o mesmo envio não cria outra linha.
-- É opcional: vários NULL não contam como repetidos.

ALTER TABLE incident ADD COLUMN IF NOT EXISTS client_id uuid;
ALTER TABLE response ADD COLUMN IF NOT EXISTS client_id uuid;

CREATE UNIQUE INDEX IF NOT EXISTS ux_incident_reporter_client ON incident (reporter_user_id, client_id);
CREATE UNIQUE INDEX IF NOT EXISTS ux_response_user_client     ON response (user_id, client_id);
