-- Funções de consulta de geografia (distritos, concelhos e freguesias).
-- Migração repetível (R__): reaplicada automaticamente pelo Flyway quando alterada.

DROP FUNCTION IF EXISTS fn_distritos_list();

CREATE OR REPLACE FUNCTION fn_distritos_list()
RETURNS TABLE (
    id char(2),
    name varchar(100)
)
LANGUAGE sql
AS $$
    SELECT d.id, d.name
      FROM distrito d
     ORDER BY d.name;
$$;

DROP FUNCTION IF EXISTS fn_concelhos_list(char);
DROP FUNCTION IF EXISTS fn_concelhos_list();

CREATE OR REPLACE FUNCTION fn_concelhos_list(
    p_distrito_id char(2) DEFAULT NULL
)
RETURNS TABLE (
    id char(4),
    name varchar(100),
    distrito_id char(2)
)
LANGUAGE sql
AS $$
    SELECT c.id, c.name, c.distrito_id
      FROM concelho c
     WHERE (p_distrito_id IS NULL OR c.distrito_id = p_distrito_id)
     ORDER BY c.name;
$$;

DROP FUNCTION IF EXISTS fn_freguesias_list(char);
DROP FUNCTION IF EXISTS fn_freguesias_list(varchar);
DROP FUNCTION IF EXISTS fn_freguesias_list();

CREATE OR REPLACE FUNCTION fn_freguesias_list(
    p_concelho_id char(4) DEFAULT NULL
)
RETURNS TABLE (
    id varchar(6),
    name varchar(150),
    concelho_id char(4)
)
LANGUAGE sql
AS $$
    SELECT f.id, f.name, f.concelho_id
      FROM freguesia f
     WHERE (p_concelho_id IS NULL OR f.concelho_id = p_concelho_id)
     ORDER BY f.name;
$$;
