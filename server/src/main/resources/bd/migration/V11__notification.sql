-- Notificações in-app para utilizadores (PEDDA-22 / PEDDA-91).
-- Ligam cada conta às suas notificações de alertas/ocorrências.

CREATE TABLE IF NOT EXISTS notification (
    id          integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     integer NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    incident_id integer REFERENCES incident (id) ON DELETE CASCADE,
    type        varchar(40) NOT NULL DEFAULT 'INCIDENT_ALERT'
                    CHECK (btrim(type) <> ''),
    message     text NOT NULL CHECK (btrim(message) <> ''),
    is_read     boolean NOT NULL DEFAULT false,
    created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ix_notification_user_created
    ON notification (user_id, created_at DESC, id DESC);
