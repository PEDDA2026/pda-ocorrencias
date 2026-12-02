-- Funções de leitura da tabela state (migração repetível R__).

CREATE OR REPLACE FUNCTION fn_states_list()
RETURNS TABLE (
    id         integer,
    state      varchar(30),
    text_color char(7),
    bg_color   char(7)
)
LANGUAGE sql
AS $$
    SELECT s.id, s.state, s.text_color, s.bg_color
      FROM state s
     ORDER BY s.id;
$$;
