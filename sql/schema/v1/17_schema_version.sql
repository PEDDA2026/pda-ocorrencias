-- =====================================================================
-- 17_schema_version.sql — tabela schema_version (INFRAESTRUTURA; PEDDA-18)
-- =====================================================================
-- O que é: regista que versões da ESTRUTURA da BD já foram aplicadas
-- (uma linha por alteração). A versão atual da BD = a mais alta.
-- Objetivo (PEDDA-18, "Pronto quando"): o servidor lê a versão mais
-- alta ao arrancar e RECUSA arrancar se não for a que espera — assim
-- nunca corre contra uma BD desatualizada. (O servidor ainda não faz
-- esta verificação: é um passo à parte, no código Kotlin.)
--
-- Este script regista a versão 1 (estrutura base: v1/01–17). Cada
-- versão seguinte é uma pasta vN/ com só as alterações, e o seu
-- primeiro script acaba com
--     INSERT INTO schema_version (version) VALUES (N);
-- Versões: 1 = estrutura base; 2 = código DICOFRE em texto + dados OSM.
--
-- NÃO está no diagrama de BD: não é um dado da aplicação, é
-- infraestrutura pedida pela PEDDA-18 ("versao_esquema: versao,
-- aplicada_em"). Nomes em inglês para ficar igual ao resto.
--
-- Colunas:
--     schema_version: version (PK), applied_at
--
-- Depende de: nenhuma.
--
-- Resultado esperado: a última consulta mostra "17_schema_version: tudo OK"
-- e versao_atual = 1 (numa BD nova; 2 se já correu a v2).
-- Se uma validação falhar, o script para com "Vn FALHOU: ..." e nada
-- do que a validação fez fica na BD (o bloco DO é desfeito inteiro).
-- =====================================================================


-- ---------------------------------------------------------------------
-- 0. Schema: tudo o que este script cria/usa fica no schema dev
-- ---------------------------------------------------------------------
SET search_path TO dev;


-- ---------------------------------------------------------------------
-- 1. Criar a tabela
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS schema_version (
    version    integer PRIMARY KEY CHECK (version > 0),  -- = número da pasta vN/
    applied_at timestamptz NOT NULL DEFAULT now()
);


-- ---------------------------------------------------------------------
-- 2. Valores fixos: as versões já aplicadas nesta BD
-- ---------------------------------------------------------------------
-- ON CONFLICT DO NOTHING: correr o script outra vez não muda a data
-- em que cada versão foi registada.
INSERT INTO schema_version (version) VALUES
    (1)    -- estrutura base: v1/01–17
ON CONFLICT (version) DO NOTHING;


-- ---------------------------------------------------------------------
-- 3. Validar os campos e 4. apagar os dados de teste
-- ---------------------------------------------------------------------
-- Dados de teste: versões a partir de 900001 (nunca serão reais).
DO $$
DECLARE
    v schema_version%ROWTYPE;
BEGIN
    DELETE FROM schema_version WHERE version >= 900001;

    -- V1: registar uma versão é aceite, com data automática
    INSERT INTO schema_version (version) VALUES (900001) RETURNING * INTO v;
    IF v.applied_at IS NULL THEN
        RAISE EXCEPTION 'V1 FALHOU: applied_at não foi preenchida';
    END IF;
    RAISE NOTICE 'V1 OK: versão registada (%)', v.applied_at;

    -- V2: a mesma versão 2x é recusada (chave primária) — é o que impede
    --     aplicar o mesmo script duas vezes
    BEGIN
        INSERT INTO schema_version (version) VALUES (900001);
        RAISE EXCEPTION 'V2 FALHOU: aceitou a mesma versão 2x';
    EXCEPTION WHEN unique_violation THEN
        RAISE NOTICE 'V2 OK: versão repetida recusada';
    END;

    -- V3: versão 0 ou negativa é recusada (CHECK)
    BEGIN
        INSERT INTO schema_version (version) VALUES (0);
        RAISE EXCEPTION 'V3 FALHOU: aceitou version = 0';
    EXCEPTION WHEN check_violation THEN
        RAISE NOTICE 'V3 OK: version = 0 recusada';
    END;

    -- V4: versão NULL é recusada (chave primária ⇒ NOT NULL)
    BEGIN
        INSERT INTO schema_version (version) VALUES (NULL);
        RAISE EXCEPTION 'V4 FALHOU: aceitou version NULL';
    EXCEPTION WHEN not_null_violation THEN
        RAISE NOTICE 'V4 OK: version NULL recusada';
    END;

    -- V5: "versão atual" = a mais alta registada
    INSERT INTO schema_version (version) VALUES (900002);
    IF (SELECT max(version) FROM schema_version) <> 900002 THEN
        RAISE EXCEPTION 'V5 FALHOU: max(version) devia ser 900002';
    END IF;
    RAISE NOTICE 'V5 OK: a versão atual é a mais alta';

    -- Limpeza final
    DELETE FROM schema_version WHERE version >= 900001;
    RAISE NOTICE 'Limpeza feita: dados de teste apagados';
END $$;


-- ---------------------------------------------------------------------
-- 5. Confirmação final (só chega aqui se todas as validações passaram)
-- ---------------------------------------------------------------------
SELECT '17_schema_version: tudo OK' AS resultado,
       (SELECT max(version) FROM schema_version)                       AS versao_atual,     -- 1 (ou mais, se já correram versões seguintes)
       (SELECT max(applied_at) FROM schema_version WHERE version < 900001) AS aplicada_em,
       (SELECT count(*) FROM schema_version WHERE version >= 900001)   AS restos_de_teste;  -- tem de ser 0
