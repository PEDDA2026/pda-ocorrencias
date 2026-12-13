-- Telemóveis registados para receber notificações push (PEDDA-54).
-- Liga cada conta aos telemóveis onde tem sessão iniciada.

CREATE TABLE IF NOT EXISTS device (
    id              integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Id que o Firebase dá a cada instalação da app. Um telemóvel = uma linha.
    installation_id varchar(255) NOT NULL UNIQUE CHECK (btrim(installation_id) <> ''),
    user_id         integer NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    updated_at      timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ix_device_user ON device (user_id);
