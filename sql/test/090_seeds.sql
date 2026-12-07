-- sql/test/090_seeds.sql
-- Dados de demonstração idempotentes (pr_seed_demo).
-- Os dados de referência (roles, state com cores, category) são aplicados
-- pelas migrações Flyway V5__seed_state_colors.sql e V6__dados_referencia.sql.

-- =====================================================================
-- IDEMPOTENT DEMO SEED PROCEDURE
-- =====================================================================

CREATE OR REPLACE PROCEDURE pr_seed_demo()
LANGUAGE plpgsql
AS $$
DECLARE
    -- Hash generated with: ./pda hash-password pda12345
    v_demo_hash TEXT := '$2a$12$tKV1VIymo6rBQ/hwVPVXuOIo217CvyPgNLaJt4qsZQMGf.EavnR3O';

    v_role_citizen   INT;
    v_role_ent_mgr   INT;
    v_role_tech      INT;
    v_role_plat_mgr  INT;

    v_ent_cm_aveiro  INT;
    v_ent_cm_ilhavo  INT;
    v_ent_ip         INT;
    v_ent_pc         INT;

    v_citizen1_id    INT;
    v_tech_cma1_id   INT;
    v_freg_ua_id     VARCHAR(6);
    v_incident_id    INT;
BEGIN
    -- Idempotency guard: do nothing if demo users/incidents already exist
    IF EXISTS (SELECT 1 FROM users WHERE lower(email) = 'gestor@pda.pt') THEN
        RETURN;
    END IF;

    -- Resolve reference IDs dynamically
    SELECT id INTO v_role_citizen  FROM roles WHERE role = 'CIDADAO';
    SELECT id INTO v_role_ent_mgr  FROM roles WHERE role = 'GESTOR_ENTIDADE';
    SELECT id INTO v_role_tech     FROM roles WHERE role = 'TECNICO';
    SELECT id INTO v_role_plat_mgr FROM roles WHERE role = 'GESTOR_PLATAFORMA';

    -- 1) First platform manager (only created via seed, never public signup)
    INSERT INTO users (name, email, password, role_id)
    VALUES ('Gestor Plataforma', 'gestor@pda.pt', v_demo_hash, v_role_plat_mgr);

    -- 2) Demo citizen account(s)
    INSERT INTO users (name, email, password, role_id)
    VALUES ('Cidadão Demo 1', 'cidadao1@pda.pt', v_demo_hash, v_role_citizen)
    RETURNING id INTO v_citizen1_id;

    -- 3) 4 Entities + areas expanded to freguesias + categories
    INSERT INTO entity (name) VALUES ('Câmara Municipal de Aveiro') RETURNING id INTO v_ent_cm_aveiro;
    INSERT INTO entity (name) VALUES ('Câmara Municipal de Ílhavo') RETURNING id INTO v_ent_cm_ilhavo;
    INSERT INTO entity (name) VALUES ('Infraestruturas de Portugal - Aveiro') RETURNING id INTO v_ent_ip;
    INSERT INTO entity (name) VALUES ('Proteção Civil Distrital de Aveiro') RETURNING id INTO v_ent_pc;

    -- Expand Concelho -> Freguesias (Aveiro and Ílhavo)
    INSERT INTO area_operation (entity_id, freguesia_id)
    SELECT v_ent_cm_aveiro, f.id
      FROM freguesia f
      JOIN concelho c ON c.id = f.concelho_id
     WHERE c.name = 'Aveiro';

    INSERT INTO area_operation (entity_id, freguesia_id)
    SELECT v_ent_cm_ilhavo, f.id
      FROM freguesia f
      JOIN concelho c ON c.id = f.concelho_id
     WHERE c.name = 'Ílhavo';

    -- Expand Distrito -> Freguesias (entire Aveiro district for IP and Proteção Civil)
    INSERT INTO area_operation (entity_id, freguesia_id)
    SELECT e_id, f.id
      FROM (VALUES (v_ent_ip), (v_ent_pc)) AS ents(e_id)
      CROSS JOIN freguesia f
      JOIN concelho c ON c.id = f.concelho_id
      JOIN distrito d ON d.id = c.distrito_id
     WHERE d.name = 'Aveiro';

    -- Assign expertise categories per entity
    INSERT INTO area_expertise (entity_id, category_id)
    SELECT v_ent_cm_aveiro, id FROM category
     WHERE category IN (
        '🕳️ Buraco na via pública',
        '💧 Rotura de Conduta',
        '🏗️ Obras na Via',
        '🚧 Estrada Cortada',
        '🌳 Queda de Árvore',
        '⚠️ Perigo na Via',
        '❓ Outros'
     );

    INSERT INTO area_expertise (entity_id, category_id)
    SELECT v_ent_cm_ilhavo, id FROM category
     WHERE category IN (
        '🕳️ Buraco na via pública',
        '💧 Rotura de Conduta',
        '🏗️ Obras na Via',
        '🚧 Estrada Cortada',
        '🌳 Queda de Árvore',
        '⚠️ Perigo na Via',
        '❓ Outros'
     );

    INSERT INTO area_expertise (entity_id, category_id)
    SELECT v_ent_ip, id FROM category
     WHERE category IN (
        '💥 Acidente',
        '🕳️ Buraco na via pública',
        '⛰️ Deslizamento de Terras',
        '🚧 Estrada Cortada',
        '🏗️ Obras na Via',
        '⚠️ Perigo na Via',
        '🚗 Veículo Avariado'
     );

    INSERT INTO area_expertise (entity_id, category_id)
    SELECT v_ent_pc, id FROM category
     WHERE category IN (
        '🔥 Incêndio',
        '🌊 Inundação',
        '⛰️ Deslizamento de Terras',
        '🌳 Queda de Árvore',
        '🌫️ Condições Adversas',
        '💥 Acidente',
        '⚠️ Perigo na Via'
     );

    -- 4) Entity managers (>1 per entity) and technicians
    INSERT INTO users (name, email, password, role_id, entity_id) VALUES
        ('Gestor CM Aveiro 1',  'entidade1@pda.pt',  v_demo_hash, v_role_ent_mgr, v_ent_cm_aveiro),
        ('Gestor CM Aveiro 2',  'entidade1b@pda.pt', v_demo_hash, v_role_ent_mgr, v_ent_cm_aveiro),
        ('Técnico CM Aveiro 2', 'tecnico1b@pda.pt',  v_demo_hash, v_role_tech,    v_ent_cm_aveiro),
        ('Gestor CM Ílhavo 1',  'entidade2@pda.pt',  v_demo_hash, v_role_ent_mgr, v_ent_cm_ilhavo),
        ('Gestor CM Ílhavo 2',  'entidade2b@pda.pt', v_demo_hash, v_role_ent_mgr, v_ent_cm_ilhavo),
        ('Técnico CM Ílhavo 1', 'tecnico2@pda.pt',   v_demo_hash, v_role_tech,    v_ent_cm_ilhavo),
        ('Gestor IP 1',         'entidade3@pda.pt',  v_demo_hash, v_role_ent_mgr, v_ent_ip),
        ('Gestor IP 2',         'entidade3b@pda.pt', v_demo_hash, v_role_ent_mgr, v_ent_ip),
        ('Técnico IP 1',        'tecnico3@pda.pt',   v_demo_hash, v_role_tech,    v_ent_ip),
        ('Gestor PC 1',         'entidade4@pda.pt',  v_demo_hash, v_role_ent_mgr, v_ent_pc),
        ('Gestor PC 2',         'entidade4b@pda.pt', v_demo_hash, v_role_ent_mgr, v_ent_pc),
        ('Técnico PC 1',        'tecnico4@pda.pt',   v_demo_hash, v_role_tech,    v_ent_pc);

    INSERT INTO users (name, email, password, role_id, entity_id)
    VALUES ('Técnico CM Aveiro 1', 'tecnico1@pda.pt', v_demo_hash, v_role_tech, v_ent_cm_aveiro)
    RETURNING id INTO v_tech_cma1_id;

    -- 5) Incidents near UA (Campus de Santiago: x = longitude ~-8.6575, y = latitude ~40.6305)
    SELECT f.id INTO v_freg_ua_id
      FROM freguesia f
      JOIN concelho c ON c.id = f.concelho_id
     WHERE c.name = 'Aveiro'
     ORDER BY (f.name ILIKE '%Glória%') DESC
     LIMIT 1;

    -- REPORTADA
    INSERT INTO incident (title, description, x, y, reporter_user_id, state_id, freguesia_id)
    VALUES (
        'Buraco no pavimento junto ao DETI',
        'Buraco fundo na faixa de rodagem junto à entrada do DETI.',
        -8.6594, 40.6332,
        v_citizen1_id,
        (SELECT id FROM state WHERE state = 'REPORTADA'),
        v_freg_ua_id
    )
    RETURNING id INTO v_incident_id;

    INSERT INTO incident_category (incident_id, category_id)
    VALUES (v_incident_id, (SELECT id FROM category WHERE category = '🕳️ Buraco na via pública'));

    -- TÉCNICO ATRIBUÍDO
    INSERT INTO incident (title, description, x, y, reporter_user_id, state_id, freguesia_id)
    VALUES (
        'Rotura de conduta na Rua da Pega',
        'Fuga de água contínua junto ao passeio.',
        -8.6552, 40.6318,
        v_citizen1_id,
        (SELECT id FROM state WHERE state = 'TÉCNICO ATRIBUÍDO'),
        v_freg_ua_id
    )
    RETURNING id INTO v_incident_id;

    INSERT INTO incident_category (incident_id, category_id)
    VALUES (v_incident_id, (SELECT id FROM category WHERE category = '💧 Rotura de Conduta'));

    INSERT INTO assignedTechnician (assigned_technician_id, incident_id)
    VALUES (v_tech_cma1_id, v_incident_id);

    -- EM ANÁLISE
    INSERT INTO incident (title, description, x, y, reporter_user_id, state_id, freguesia_id)
    VALUES (
        'Árvore caída junto ao Campus de Santiago',
        'Ramo de grande porte a obstruir o acesso pedonal.',
        -8.6538, 40.6349,
        v_citizen1_id,
        (SELECT id FROM state WHERE state = 'EM ANÁLISE'),
        v_freg_ua_id
    )
    RETURNING id INTO v_incident_id;

    INSERT INTO incident_category (incident_id, category_id)
    VALUES (v_incident_id, (SELECT id FROM category WHERE category = '🌳 Queda de Árvore'));

    INSERT INTO assignedTechnician (assigned_technician_id, incident_id)
    VALUES (v_tech_cma1_id, v_incident_id);

    -- FECHADA
    INSERT INTO incident (title, description, x, y, reporter_user_id, state_id, freguesia_id)
    VALUES (
        'Via condicionada junto à Reitoria',
        'Corte temporário na via já resolvido e sinalização removida.',
        -8.6575, 40.6305,
        v_citizen1_id,
        (SELECT id FROM state WHERE state = 'FECHADA'),
        v_freg_ua_id
    )
    RETURNING id INTO v_incident_id;

    INSERT INTO incident_category (incident_id, category_id)
    VALUES (v_incident_id, (SELECT id FROM category WHERE category = '🚧 Estrada Cortada'));
END;
$$;
