-- =====================================================================
-- 04_state.sql — tabela state (diagrama de BD; PEDDA-18)
-- =====================================================================
-- O que é: os estados por que passa uma ocorrência. Os valores são
-- exatamente os do enum Estado do núcleo (PEDDA-10); o código liga-os
-- pelo NOME (coluna "state"), não pelo id.
--
-- Lista fechada pela decisão H (PEDDA-73, 30/11): só 4 estados,
--     REPORTADA → TECNICO_ATRIBUIDO → EM_ANALISE → FECHADA
--     (a entidade atribui o técnico, o técnico passa a Em análise,
--      a entidade fecha). Deixaram de existir VALIDADA, REJEITADA,
--     EM_RESOLUCAO, RESOLVIDA e TERMINADA. As transições são regra do
--     servidor (máquina de estados, PEDDA-11), não da BD.
-- Se a BD já tinha os 9 estados antigos, a parte 2 apaga os que saíram
-- (só se nenhuma ocorrência os usar; se alguma usar, o V2 avisa).
--
-- Colunas = diagrama 3_diagrama_base_de_dados (Drive, 29/11 17:51):
--     state: id (PK), state, text_color, bg_color
--
-- Cores (decisão P): cor do texto e cor de fundo da etiqueta do estado,
-- em hexadecimal "#RRGGBB". Ficam por preencher (NULL) até o grupo
-- escolher as cores; quando estiverem preenchidas, têm de ter o formato
-- certo (CHECK).
--
-- Depende de: nenhuma.
--
-- Resultado esperado: a última consulta mostra "04_state: tudo OK".
-- Se uma validação falhar, o script para com "Vn FALHOU: ..." e nada
-- do que a validação fez fica na BD (o bloco DO é desfeito inteiro).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema: tudo o que este script cria/usa fica no schema dev
-- ---------------------------------------------------------------------
-- (criado pelo 00_schema_dev.sql; correr esse primeiro)
SET search_path TO dev;


-- ---------------------------------------------------------------------
-- 1. Criar a tabela
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS state (
    id         integer GENERATED ALWAYS AS IDENTITY PRIMARY KEY,  -- gerado pela BD
    state      varchar(30) NOT NULL UNIQUE,                        -- = nome do enum Estado
    text_color char(7) CHECK (text_color ~ '^#[0-9A-Fa-f]{6}$'),  -- ex.: #FFFFFF
    bg_color   char(7) CHECK (bg_color   ~ '^#[0-9A-Fa-f]{6}$')   -- ex.: #D32F2F
);


-- ---------------------------------------------------------------------
-- 2. Valores fixos (na versão final passam para as sementes, PEDDA-19)
-- ---------------------------------------------------------------------
-- Pela ordem do ciclo de vida. Cores ainda por decidir (decisão P).
INSERT INTO state (state) VALUES
    ('REPORTADA'),          -- criada pelo cidadão
    ('TECNICO_ATRIBUIDO'),  -- a entidade atribuiu um técnico (= assumiu)
    ('EM_ANALISE'),         -- o técnico está a analisar no local
    ('FECHADA')             -- fechada pela entidade
ON CONFLICT (state) DO NOTHING;  -- já existe → ignora (por isso pode correr-se 2x)

-- Apagar os estados antigos que saíram com a decisão H, se ainda
-- existirem e nenhuma ocorrência os usar. (A tabela incident só existe
-- depois do 07; numa BD nova este passo não apaga nada.)
DO $$
BEGIN
    IF to_regclass('incident') IS NOT NULL THEN
        DELETE FROM state s
         WHERE s.state IN ('VALIDADA', 'REJEITADA', 'EM_RESOLUCAO', 'RESOLVIDA', 'TERMINADA')
           AND NOT EXISTS (SELECT 1 FROM incident i WHERE i.state_id = s.id);
    ELSE
        DELETE FROM state
         WHERE state IN ('VALIDADA', 'REJEITADA', 'EM_RESOLUCAO', 'RESOLVIDA', 'TERMINADA');
    END IF;
END $$;


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: valor a começar por "TESTE_"; limpeza no início e no fim.
DO $$
DECLARE
    n integer;
BEGIN
    DELETE FROM state WHERE state LIKE 'TESTE\_%';

    -- V1: os 4 estados do enum existem
    SELECT count(*) INTO n FROM state
     WHERE state IN ('REPORTADA', 'TECNICO_ATRIBUIDO', 'EM_ANALISE', 'FECHADA');
    IF n <> 4 THEN
        RAISE EXCEPTION 'V1 FALHOU: esperava 4 estados, encontrei %', n;
    END IF;
    RAISE NOTICE 'V1 OK: os 4 estados existem';

    -- V2: não há estados fora do enum (se falhar, há ocorrências num estado
    -- antigo: passá-las para um dos 4 estados e correr o script outra vez)
    SELECT count(*) INTO n FROM state
     WHERE state NOT IN ('REPORTADA', 'TECNICO_ATRIBUIDO', 'EM_ANALISE', 'FECHADA');
    IF n <> 0 THEN
        RAISE EXCEPTION 'V2 FALHOU: há % estado(s) que não estão no enum Estado (antigos ainda usados por ocorrências?)', n;
    END IF;
    RAISE NOTICE 'V2 OK: não há estados fora do enum';

    -- V3: estado válido com cores é aceite
    INSERT INTO state (state, text_color, bg_color) VALUES ('TESTE_ESTADO', '#FFFFFF', '#d32f2f');
    RAISE NOTICE 'V3 OK: estado com cores válidas aceite';

    -- V4: estado sem cores é aceite (cores ainda por decidir)
    INSERT INTO state (state) VALUES ('TESTE_SEM_COR');
    RAISE NOTICE 'V4 OK: estado sem cores aceite';

    -- V5: cor em formato errado é recusada (CHECK)
    BEGIN
        INSERT INTO state (state, text_color) VALUES ('TESTE_COR_MA', 'red');
        RAISE EXCEPTION 'V5 FALHOU: aceitou text_color = red';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V5 OK: text_color fora do formato #RRGGBB recusada';
    END;
    BEGIN
        INSERT INTO state (state, bg_color) VALUES ('TESTE_COR_MA2', '#GG0000');
        RAISE EXCEPTION 'V5 FALHOU: aceitou bg_color = #GG0000';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V5 OK: bg_color com dígito inválido recusada';
    END;

    -- V6: valor repetido é recusado (UNIQUE)
    BEGIN
        INSERT INTO state (state) VALUES ('REPORTADA');
        RAISE EXCEPTION 'V6 FALHOU: aceitou um estado repetido';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V6 OK: estado repetido recusado';
    END;

    -- V7: valor NULL é recusado (NOT NULL)
    BEGIN
        INSERT INTO state (state) VALUES (NULL);
        RAISE EXCEPTION 'V7 FALHOU: aceitou state NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V7 OK: state NULL recusado';
    END;

    -- V8: o id não pode ser escrito à mão
    BEGIN
        INSERT INTO state (id, state) VALUES (999, 'TESTE_ID_MANUAL');
        RAISE EXCEPTION 'V8 FALHOU: aceitou um id escrito à mão';
    EXCEPTION WHEN generated_always THEN
        RAISE NOTICE 'V8 OK: id escrito à mão recusado';
    END;

    -- Limpeza final
    DELETE FROM state WHERE state LIKE 'TESTE\_%';
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '04_state: tudo OK' AS resultado,
       (SELECT count(*) FROM state)                           AS estados,
       (SELECT count(*) FROM state WHERE state LIKE 'TESTE\_%') AS restos_de_teste;  -- tem de ser 0
