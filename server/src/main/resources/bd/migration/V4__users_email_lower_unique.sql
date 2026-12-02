--  é para que os emails na base de dados estao em letra minuscula tambem ;)

CREATE UNIQUE INDEX IF NOT EXISTS uq_users_email_lower
    ON users (lower(email));