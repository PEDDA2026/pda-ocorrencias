-- Funções da área de fotografias (PEDDA-71).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

-- Diz se a conta pode ver a fotografia; p_user_id nulo é um visitante.
-- A foto de uma resposta segue a ocorrência respondida, não quem respondeu.
-- Contas bloqueadas ou apagadas já foram recusadas na autenticação.
CREATE OR REPLACE FUNCTION fn_photo_visible(
    p_photo   text,
    p_user_id integer
)
RETURNS boolean
LANGUAGE sql
STABLE
AS $$
    SELECT EXISTS (
        SELECT 1
          FROM incident i
         WHERE i.id IN (
                   SELECT f.incident_id
                     FROM incident_foto f
                    WHERE f.foto = p_photo
                   UNION ALL
                   SELECT r.incident_id
                     FROM response_foto rf
                     INNER JOIN response r ON r.id = rf.response_id
                    WHERE rf.foto = p_photo
               )
           AND (
                   NOT i.is_hidden
                   OR i.reporter_user_id = p_user_id
                   OR EXISTS (
                       SELECT 1
                         FROM users u
                         INNER JOIN roles ro ON ro.id = u.role_id
                        WHERE u.id = p_user_id
                          AND ro.role = 'GESTOR_PLATAFORMA'
                   )
               )
    );
$$;
