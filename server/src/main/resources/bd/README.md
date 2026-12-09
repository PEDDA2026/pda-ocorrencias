# Base de Dados e Migrações (Flyway)

Este guia explica como evoluir o esquema da base de dados e criar *stored procedures* / funções no servidor Ktor.

## Regra
- **Nunca alterar tabelas, colunas ou procedures à mão** no pgAdmin / DbGate em `dev` ou `demo` — tudo passa por ficheiros SQL em `migration/` e pelo Git.
- **Nunca escrever `SET search_path TO dev;`** nos ficheiros de migração — o Flyway aplica-os automaticamente no schema definido em `PDA_DB_SCHEMA` (`dev`, `teste` ou `demo`).
- **Nunca editar um ficheiro `V<n>__*.sql` depois de já ter sido aplicado** — o Flyway valida o *checksum* em cada arranque e recusa arrancar se o ficheiro for adulterado.

---

## Onde ficam os ficheiros

```text
server/src/main/
├── resources/bd/
│   ├── README.md                              ← este guia
│   └── migration/
│       ├── V1__esquema_inicial.sql            ← tabelas, índices, triggers e valores fixos
│       ├── V2__migrar_para_dicofre.sql        ← distrito/concelho/freguesia com códigos DICOFRE
│       ├── V3__dados_osm.sql                  ← limites administrativos de Portugal (OSM)
│       ├── V8__freguesias_caop2025.sql        ← códigos e nomes oficiais das freguesias (CAOP2025)
│       └── R__fn_ping.sql                     ← funções / stored procedures (repetíveis)
└── kotlin/ocorrencias/grupo2/pda/estga/
    ├── Application.kt                         ← arranque: Migracoes.migrar(bd) → bd.ping() → Ktor
    ├── comum/Erros.kt                         ← traduz ERRCODE 'PD4xx'/'PD5xx' para HTTP JSON
    └── bd/
        ├── BaseDados.kt                       ← pool HikariCP, executarSelect, chamarProcedure, chamarFuncao, transacao
        ├── Migracoes.kt                       ← Flyway (migrar e verificar)
        └── Procedures.kt                      ← wrappers Kotlin sobre SessaoBd (ou bd/<Area>Bd.kt)
```

---

## `V<n>__*.sql` vs `R__*.sql`

*(Atenção aos **dois underscores** `__` obrigatórios no nome do ficheiro.)*

| Tipo | Para quê? | Quantas vezes corre? | Pode ser editado depois? |
| :--- | :--- | :--- | :--- |
| **`V2__descricao.sql`** (*Versioned*) | Criar/alterar **tabelas, colunas, constraints, índices** | Só **1 vez** (por ordem numérica) | **Não** (erro de *checksum*) |
| **`R__nome.sql`** (*Repeatable*) | **Funções e *stored procedures*** (`CREATE OR REPLACE`) | Sempre que o conteúdo mudar | **Sim** |

---

## Fluxo 1 — Alterar tabelas ou colunas (`V2__...sql`)

Um ficheiro `V2` contém **apenas a alteração nova** (nunca repete o `V1`).

1. Criar o ficheiro seguinte em `server/src/main/resources/bd/migration/`, por exemplo `V2__add_prioridade_incident.sql`:
   ```sql
   ALTER TABLE incident
       ADD COLUMN IF NOT EXISTS prioridade integer NOT NULL DEFAULT 1;
   ```
2. Arrancar o servidor (`./gradlew :server:run`) ou correr os testes (`./gradlew :server:test`).
   - O Flyway aplica automaticamente o `V2` no schema ativo e atualiza `flyway_schema_history`.
3. Fazer `git commit` e `git push`. Quando os colegas fizerem `git pull` e arrancarem o servidor, o `V2` aplica-se sozinho.

*(Se dois colegas criarem `V2__...` em branches diferentes ao mesmo tempo, basta renomear o segundo para `V3__...` antes do merge.)*

---

## Fluxo 2 — Criar uma leitura (`SELECT` com `fn_*`)

Convenção ([`docs/CONVENCOES.md`](../../../../docs/CONVENCOES.md)): leituras usam `FUNCTION ... RETURNS TABLE(...)` com prefixo `fn_`.

### 1. SQL em `server/src/main/resources/bd/migration/R__categories.sql`
```sql
CREATE OR REPLACE FUNCTION fn_categories_list()
RETURNS TABLE (
    id       integer,
    category varchar,
    radius   integer
)
LANGUAGE sql
AS $$
    SELECT c.id, c.category, c.radius
    FROM category c
    ORDER BY c.category;
$$;
```

### 2. Wrapper Kotlin sobre `SessaoBd` (ex.: `bd/CategoriesBd.kt`)
```kotlin
package ocorrencias.grupo2.pda.estga.bd

suspend fun SessaoBd.listCategories(): List<CategoryDto> =
    chamarFuncao("fn_categories_list") { rs ->
        CategoryDto(
            id = rs.getInt("id"),
            name = rs.getString("category"),
            radius = rs.getInt("radius"),
        )
    }
```
- `chamarFuncao("fn_categories_list")` executa automaticamente `SELECT * FROM fn_categories_list()`.
- Se tiver parâmetros (ex.: `p_category_id`), basta passá-los a seguir ao nome: `chamarFuncao("fn_category_by_id", id) { ... }.firstOrNull()`.

### 3. Rota no Ktor (ex.: `routes/CategoriesRoutes.kt` ou `Application.kt`)
```kotlin
get("/categories") {
    call.respond(HttpStatusCode.OK, bd.listCategories())
}
```

*(Nota: se precisares de um `SELECT` ad-hoc sem criar função `fn_*`, por exemplo em testes, podes usar `bd.executarSelect("SELECT ... WHERE id = ?", id) { rs -> ... }`.)*

---

## Fluxo 3 — Criar uma escrita (`PROCEDURE` / `FUNCTION` `pr_*`)

Convenção:
- Escrita **sem retorno** → `PROCEDURE pr_<verbo>_<objeto>` → chamar com `chamarProcedure(...)`.
- Escrita **com retorno** (ex.: devolver o novo `id`) → `FUNCTION pr_<verbo>_<objeto> RETURNS ...` → chamar com `chamarFuncao(...)`.
- Parâmetros começam por `p_`, variáveis locais por `v_`.
- Erros de negócio usam `ERRCODE = 'PD400'`, `'PD403'`, `'PD404'` ou `'PD409'` — o `Erros.kt` traduz automaticamente para o código HTTP e JSON `{"codigo": ..., "mensagem": "..."}`.

### 1. SQL em `server/src/main/resources/bd/migration/R__users_procedures.sql`
```sql
CREATE OR REPLACE PROCEDURE pr_block_user(p_user_id integer)
LANGUAGE plpgsql
AS $$
BEGIN
    UPDATE users SET is_blocked = true WHERE id = p_user_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Utilizador não encontrado' USING ERRCODE = 'PD404';
    END IF;
END;
$$;
```
*(Se algum dia mudares os parâmetros ou o tipo de retorno de uma função já existente, coloca `DROP FUNCTION IF EXISTS nome(tipos);` antes do `CREATE OR REPLACE`.)*

### 2. Wrapper Kotlin sobre `SessaoBd` (ex.: `bd/UsersBd.kt`)
```kotlin
package ocorrencias.grupo2.pda.estga.bd

suspend fun SessaoBd.blockUser(userId: Int) {
    chamarProcedure("pr_block_user", userId)
}
```
Como é extensão de `SessaoBd`, pode ser usada sozinha (`bd.blockUser(5)`) ou agrupada numa transação atómica:
```kotlin
bd.transacao {
    blockUser(5)
    // outras operações na mesma transação — se alguma falhar, faz rollback automático
}
```

### 3. Rota no Ktor
```kotlin
post("/users/{id}/block") {
    val id = call.parameters["id"]?.toIntOrNull()
        ?: throw ErroNegocio(400, "ID inválido")
    bd.blockUser(id)
    call.respond(HttpStatusCode.NoContent)
}
```

---

## Comandos úteis

- **Arrancar o servidor** (corre `Migracoes.migrar(bd)` + `bd.ping()` antes de abrir HTTP):
  ```sh
  ./gradlew :server:run
  ```
- **Correr todos os testes** (inclui testes Flyway + BD no schema `teste`):
  ```sh
  ./gradlew :server:test
  ```
- **Testar ligação à BD da UA:**
  ```sh
  ./pda db-teste
  ```
- **Ver histórico de migrações no pgAdmin / DbGate:**
  ```sql
  SELECT installed_rank, version, description, script, checksum, installed_on, success
  FROM dev.flyway_schema_history
  ORDER BY installed_rank;
  ```
