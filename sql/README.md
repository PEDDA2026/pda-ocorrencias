# Guia Rápido: PostgreSQL (`psql`), Seeds e Reset de Schemas

Este guia explica passo a passo como carregar dados de teste/demonstração com o script `./pda` e como inspecionar a base de dados com o `postgresql-client` (`psql`).

---

## 1. Pré-requisitos

1. **Ligar à VPN da UA** (se estiver fora da rede da universidade).
2. **Instalar o cliente `psql`** (Linux/Ubuntu/Debian):
   ```bash
   sudo apt install postgresql-client
   ```
3. **Configurar o ficheiro `.env`** na raiz do projeto (copiar de `.env.exemplo`):
   ```env
   PDA_DB_URL=jdbc:postgresql://estga-dev.ua.pt:5432/pda-2026-gr2
   PDA_DB_UTILIZADOR=pda-2026-gr2
   PDA_DB_PASSWORD=<password>
   PDA_DB_SCHEMA=dev
   PDA_JWT_SEGREDO=<segredo-jwt>
   ```
   > ⚠️ **Atenção ao formato do URL:** é `jdbc:postgresql://<host>:5432/<base_de_dados>`, ou seja, **`estga-dev.ua.pt` antes de `:5432/`** e **`pda-2026-gr2` depois**.

4. **Testar a ligação:**
   ```bash
   ./pda db-teste
   ```
   Deve terminar com `Resultado: OK`.

---

## 2. Repor e popular schemas (`./pda`)

| Comando | O que faz |
| :--- | :--- |
| `./pda db-teste` | Testa a ligação à BD, permissões e `fn_ping()`. |
| `./pda hash-password <pw>` | Gera um hash BCrypt compatível com `users.password`. |
| `./pda reset` | Apaga e recria o schema alvo (`PDA_TEST_SCHEMA`, por omissão `dev`), aplica as migrações Flyway (`V1`..`V4`, `R__fn_ping`), carrega `sql/test/090_seeds.sql` e corre `CALL pr_seed_demo()`. |
| `./pda reset-demo` | Faz o mesmo no schema de demonstração (`PDA_DEMO_SCHEMA`, por omissão `pda_demo`), pedindo confirmação (`demo`). |

> 🛡️ **Proteção:** `./pda reset` recusa executar se `PDA_TEST_SCHEMA` for igual a `PDA_DEMO_SCHEMA` ou contiver `demo`.

### Validar idempotência e integridade das seeds
Depois de correr `./pda reset`:
```bash
bash -c 'set -a && source .env && set +a && PGPASSWORD="$PDA_DB_PASSWORD" psql "${PDA_DB_URL#jdbc:}" -U "$PDA_DB_UTILIZADOR" -v ON_ERROR_STOP=1 -c "SET search_path TO dev, public;" -f sql/test/090_seeds_test.sql'
```
Deve imprimir:
`NOTICE:  PASS: 090_seeds_test (4 roles, 4 states, 13 categories, 4 entities, 15 users, 4 incidents, idempotent)`

---

## 3. Ligar ao `psql` e verificar os dados

### Opção A — Entrar no modo interativo (sem abrir o paginador `less`)
Na raiz do projeto, correr **sem escrever `psql` antes do `set -a`**:

```bash
set -a && source .env && set +a
PGPASSWORD="$PDA_DB_PASSWORD" psql "${PDA_DB_URL#jdbc:}" -U "$PDA_DB_UTILIZADOR" -P pager=off
```

*(O `-P pager=off` evita que o `psql` abra o `less` em listas grandes, permitindo colar SQL à vontade.)*

Já dentro do prompt `pda-2026-gr2=>`:

```sql
-- Listar todos os schemas
\dn

-- Escolher o schema a consultar (ex.: dev ou pda_demo)
SET search_path TO dev, public;

-- Listar tabelas do schema ativo
\dt

-- Ver estrutura e triggers de uma tabela
\d users

-- Listar funções e stored procedures
\df
```

#### Consultas úteis para confirmar os dados
```sql
-- 1. Contagens gerais
SELECT 'roles' AS tabela, count(*) FROM roles
UNION ALL SELECT 'state', count(*) FROM state
UNION ALL SELECT 'category', count(*) FROM category
UNION ALL SELECT 'entity', count(*) FROM entity
UNION ALL SELECT 'users', count(*) FROM users
UNION ALL SELECT 'incident', count(*) FROM incident;

-- 2. Utilizadores, papéis e entidades (password demo: pda12345)
SELECT u.id, u.name, u.email, r.role, e.name AS entidade
FROM users u
JOIN roles r ON r.id = u.role_id
LEFT JOIN entity e ON e.id = u.entity_id
ORDER BY u.id;

-- 3. Categorias e raios (em metros)
SELECT id, category, radius FROM category ORDER BY id;

-- 4. Ocorrências, estados, categorias e freguesia
SELECT i.id, i.title, s.state, c.category, f.name AS freguesia
FROM incident i
JOIN state s ON s.id = i.state_id
LEFT JOIN incident_category ic ON ic.incident_id = i.id
LEFT JOIN category c ON c.id = ic.category_id
LEFT JOIN freguesia f ON f.id = i.freguesia_id
ORDER BY i.id;
```

Para sair do `psql`:
```sql
\q
```

### Opção B — Comando direto de uma linha (sem entrar no prompt)
```bash
bash -c 'set -a && source .env && set +a && PGPASSWORD="$PDA_DB_PASSWORD" psql "${PDA_DB_URL#jdbc:}" -U "$PDA_DB_UTILIZADOR" -P pager=off -c "SELECT u.id, u.email, r.role FROM dev.users u JOIN dev.roles r ON r.id = u.role_id ORDER BY u.id;"'
```

---

## 4. Problemas comuns

- **`connection to server on socket "/var/run/postgresql/.s.PGSQL.5432" failed`**  
  As variáveis do `.env` não foram carregadas nessa sessão do terminal (ou escreveu-se `psql` antes de `set -a`). Corra primeiro:
  ```bash
  set -a && source .env && set +a
  ```
  e confirme com `echo "${PDA_DB_URL#jdbc:}"` que imprime `postgresql://estga-dev.ua.pt:5432/pda-2026-gr2`.

- **`Examine:` / `lessecho` / `syntax error near unexpected token '('` ao colar SQL**  
  Um comando anterior (`\dt`, `\d`, etc.) abriu o paginador `less` (`-- More --` / `(END)`). Carregue em `Ctrl+C` ou `q` para sair do `less` e corra `\pset pager off` (ou ligue logo com `-P pager=off`).
