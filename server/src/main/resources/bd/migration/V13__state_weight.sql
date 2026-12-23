-- Peso de cada estado (PEDDA-86): quanto maior, mais perto do fim está a ocorrência.

ALTER TABLE state ADD COLUMN weight smallint;

UPDATE state s
   SET weight = w.weight
  FROM (VALUES
      ('REPORTADA',         10),
      ('TÉCNICO ATRIBUÍDO', 20),
      ('EM ANÁLISE',        30),
      ('FECHADA',           40)
  ) AS w(state, weight)
 WHERE s.state = w.state;

ALTER TABLE state
    ALTER COLUMN weight SET NOT NULL,
    ADD CONSTRAINT uq_state_weight UNIQUE (weight),
    ADD CONSTRAINT ck_state_weight CHECK (weight > 0);
