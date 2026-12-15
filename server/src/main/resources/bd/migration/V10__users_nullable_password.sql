-- Permite anonimizar contas apagadas com password = NULL (PEDDA-22 / PEDDA-90).

ALTER TABLE users
    ALTER COLUMN password DROP NOT NULL;
