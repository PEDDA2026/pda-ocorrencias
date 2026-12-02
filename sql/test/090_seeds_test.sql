-- sql/test/090_seeds_test.sql
-- Alinhado com V1__esquema_inicial.sql (roles, users, state, category, entity, incident)
BEGIN;

DO $$
DECLARE
    v_roles       INT;
    v_states      INT;
    v_cats        INT;
    v_users_1     INT;
    v_users_2     INT;
    v_incidents_1 INT;
    v_incidents_2 INT;
    v_entities    INT;
BEGIN
    -- 1. Check reference data counts & state colors
    SELECT COUNT(*) INTO v_roles FROM roles;
    IF v_roles <> 4 THEN
        RAISE EXCEPTION 'FAIL: expected 4 roles, found %', v_roles;
    END IF;

    SELECT COUNT(*) INTO v_states
      FROM state
     WHERE text_color IS NOT NULL AND bg_color IS NOT NULL;
    IF v_states <> 4 THEN
        RAISE EXCEPTION 'FAIL: expected 4 states with colors, found %', v_states;
    END IF;

    SELECT COUNT(*) INTO v_cats FROM category;
    IF v_cats <> 13 THEN
        RAISE EXCEPTION 'FAIL: expected 13 categories, found %', v_cats;
    END IF;

    -- 2. First demo seed run
    CALL pr_seed_demo();
    SELECT COUNT(*) INTO v_users_1     FROM users;
    SELECT COUNT(*) INTO v_incidents_1 FROM incident;
    SELECT COUNT(*) INTO v_entities    FROM entity;

    IF v_entities < 4 THEN
        RAISE EXCEPTION 'FAIL: expected at least 4 entities, found %', v_entities;
    END IF;

    -- 3. Second run must not duplicate anything
    CALL pr_seed_demo();
    SELECT COUNT(*) INTO v_users_2     FROM users;
    SELECT COUNT(*) INTO v_incidents_2 FROM incident;

    IF v_users_1 <> v_users_2 OR v_incidents_1 <> v_incidents_2 THEN
        RAISE EXCEPTION 'FAIL: pr_seed_demo() is not idempotent (users % -> %, incidents % -> %)',
            v_users_1, v_users_2, v_incidents_1, v_incidents_2;
    END IF;

    RAISE NOTICE 'PASS: 090_seeds_test (4 roles, 4 states, 13 categories, % entities, % users, % incidents, idempotent)',
        v_entities, v_users_2, v_incidents_2;
END;
$$;

ROLLBACK;
