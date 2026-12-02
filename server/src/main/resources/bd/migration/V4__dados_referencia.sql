-- =====================================================================
-- V4__dados_referencia.sql — dados de referência (roles, state com cores,
-- e categorias do Anexo A)
-- =====================================================================
-- Sem SET search_path fixo: o Flyway aplica este script no schema ativo
-- configurado em PDA_DB_SCHEMA (dev, teste, demo).
-- =====================================================================

-- 1. roles
INSERT INTO roles (role) VALUES
    ('CIDADAO'),
    ('GESTOR_ENTIDADE'),
    ('TECNICO'),
    ('GESTOR_PLATAFORMA')
ON CONFLICT (role) DO NOTHING;

-- 2. state (com cores text_color e bg_color)
INSERT INTO state (state, text_color, bg_color) VALUES
    ('TECNICO_ATRIBUIDO', '#6B3FD4', '#E8E0FA'),
    ('EM_ANALISE',        '#1976C9', '#DCEBF7'),
    ('REPORTADA',         '#E08A00', '#FBEBD3'),
    ('FECHADA',           '#6B6B6B', '#E8E8EA')
ON CONFLICT (state) DO UPDATE
SET text_color = EXCLUDED.text_color,
    bg_color   = EXCLUDED.bg_color;

-- 3. category (raios em metros: CHECK radius BETWEEN 100 AND 100000)
DO $$
DECLARE
    v_item RECORD;
BEGIN
    FOR v_item IN
        SELECT * FROM (VALUES
            ('💥 Acidente',                1000),
            ('🕳️ Buraco na via pública',   1000),
            ('🌫️ Condições Adversas',      5000),
            ('⛰️ Deslizamento de Terras',  5000),
            ('🚧 Estrada Cortada',         1000),
            ('🔥 Incêndio',               15000),
            ('🌊 Inundação',              10000),
            ('🏗️ Obras na Via',            5000),
            ('⚠️ Perigo na Via',           1000),
            ('🌳 Queda de Árvore',         2000),
            ('💧 Rotura de Conduta',       1000),
            ('🚗 Veículo Avariado',        1000),
            ('❓ Outros',                  5000)
        ) AS t(cat, rad)
    LOOP
        UPDATE category
           SET radius = v_item.rad
         WHERE category = v_item.cat;

        IF NOT FOUND THEN
            INSERT INTO category (category, radius)
            VALUES (v_item.cat, v_item.rad);
        END IF;
    END LOOP;
END;
$$;
