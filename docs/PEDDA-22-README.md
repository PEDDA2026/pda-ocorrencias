# PEDDA-22 — BD e Servidor: Contas, Áreas de Alerta, Notificações e Catálogo

Documentação consolidada de tudo o que foi criado e modificado na **PEDDA-22** (subtasks **PEDDA-89**, **PEDDA-90**, **PEDDA-91** e **PEDDA-92**), seguindo [`docs/CONVENCOES.md`](./CONVENCOES.md).

---

## 1. Resumo das Subtasks

| Subtask | Âmbito | Rotas expostas | Rotinas SQL |
| :--- | :--- | :--- | :--- |
| **PEDDA-89** | Registo de cidadão com sessão imediata | `POST /contas` (`201` com `LoginResponse`) | `pr_register_user` |
| **PEDDA-90** | Perfil, troca de password e remoção RGPD | `GET /contas/eu`, `PATCH /contas/eu`, `PUT /contas/eu/password`, `DELETE /contas/eu` | `fn_user_profile`, `fn_user_password_hash`, `pr_update_profile`, `pr_change_password`, `pr_delete_account` |
| **PEDDA-91** | Áreas de alerta (`CIDADAO`) e notificações | `GET / POST / DELETE /contas/eu/areas-alerta`, `GET /notificacoes`, `PATCH /notificacoes/{id}` | `fn_alert_areas`, `pr_follow_area`, `pr_unfollow_area`, `fn_notifications`, `pr_mark_notification_read` |
| **PEDDA-92** | Catálogo de categorias e listas geo em cascata | `GET /categorias`, `GET /geo/distritos`, `GET /geo/distritos/{id}/concelhos`, `GET /geo/concelhos/{id}/freguesias` | `fn_categories`, `fn_distritos`, `fn_concelhos`, `fn_freguesias` |

---

## 2. Base de Dados (Flyway)

### 2.1. Migrações de Esquema (`V*`)

| Ficheiro | Alteração |
| :--- | :--- |
| `server/src/main/resources/bd/migration/V10__users_nullable_password.sql` | Executa `ALTER TABLE users ALTER COLUMN password DROP NOT NULL` para permitir anonimizar contas apagadas com `password = NULL`. |
| `server/src/main/resources/bd/migration/V11__notification.sql` | Cria a tabela `notification (id, user_id, incident_id, type, message, is_read, created_at)` com FKs `ON DELETE CASCADE` e índice composto `(user_id, created_at DESC, id DESC)`. |

### 2.2. Funções e Procedures Repetíveis (`R__*`)

| Ficheiro | Rotinas | Regras de Negócio |
| :--- | :--- | :--- |
| `server/src/main/resources/bd/migration/R__users_procedures.sql` | `pr_register_user`, `fn_user_profile`, `fn_user_password_hash`, `pr_update_profile`, `pr_change_password`, `pr_delete_account` | • Registo apenas de `CIDADAO` via `roles.role = 'CIDADAO'`, email normalizado (`lower(btrim(...))`), `PD400` em nome/email inválidos e `PD409` em duplicado case-insensitive.<br>• Atualização de perfil impede email de outra conta (`PD409`) mas permite manter o próprio.<br>• Remoção RGPD numa única transação: `name = 'Utilizador apagado'`, `email = 'apagado-<id>@pda.invalid'`, `password = NULL`, `is_deleted = true`; mantém ocorrências e apaga `notification_place`, `notification` e `device`. |
| `server/src/main/resources/bd/migration/R__alerts_procedures.sql` | `fn_alert_areas`, `pr_follow_area`, `pr_unfollow_area`, `fn_notifications`, `pr_mark_notification_read` | • Áreas de alerta restritas a `CIDADAO` (`PD403`); aceita `DISTRITO`, `CONCELHO` ou `FREGUESIA` (`PD400` caso contrário, `PD404` se inexistente) e expande para freguesias em `notification_place` com `ON CONFLICT DO NOTHING` (idempotente).<br>• Remover área não seguida não dá erro.<br>• `fn_notifications` suporta filtro `p_since` (estritamente posteriores) e `p_limit` (`1..200`), ordenado do mais recente para o mais antigo.<br>• `pr_mark_notification_read` devolve `PD404` se a notificação não existir ou pertencer a outro utilizador. |
| `server/src/main/resources/bd/migration/R__catalog_geo_functions.sql` | `fn_categories`, `fn_distritos`, `fn_concelhos`, `fn_freguesias` | • Categorias ordenadas por `id` (`id, name, radius`).<br>• Distritos (29, incluindo ilhas dos Açores e Madeira — decisão O), concelhos e freguesias devolvem `(id, name)` ordenados por nome, levantando `PD404` para distrito/concelho inexistente. |

---

## 3. Ficheiros Criados

### 3.1. DTOs Partilhados (`core/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/`)

| Ficheiro | DTOs |
| :--- | :--- |
| `AlertsDtos.kt` | `AlertAreaDto`, `AlertAreaRequest`, `NotificationDto`, `MarkNotificationReadRequest` (aceita `isRead` e alias JSON `"lida"`). |
| `CategoryDtos.kt` | `CategoryDto(id, name, radiusMeters)`. |

### 3.2. Camada de Servidor (`server/src/main/kotlin/ocorrencias/grupo2/pda/estga/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `repositories/CitizenRegistrar.kt` | Interface funcional que desacopla o registo de cidadãos no `AuthService` para testes isolados sem BD. |
| `repositories/AccountProfileRepository.kt` | Interface `AccountProfileRepository` e implementação `DatabaseAccountProfileRepository` para `/contas/eu`. |
| `auth/AccountService.kt` | Validação de perfil e troca de password no servidor (nova password `< 8` chars ou `> 72` bytes → `400` antes da BD; password atual errada → `403` sem chamar `pr_change_password`). |
| `routes/AccountRoutes.kt` | Rotas autenticadas (`authenticate("jwt")`): `GET /contas/eu`, `PATCH /contas/eu`, `PUT /contas/eu/password` (`204`), `DELETE /contas/eu` (`204`). |
| `bd/AlertsBd.kt` | Wrappers `SessaoBd` para `fn_alert_areas`, `pr_follow_area`, `pr_unfollow_area`, `fn_notifications` e `pr_mark_notification_read`. |
| `repositories/AlertsRepository.kt` | Interface `AlertsRepository` e implementação `DatabaseAlertsRepository`. |
| `routes/AlertsRoutes.kt` | Rotas de áreas de alerta (`requireRole(Roles.CITIZEN)` — `DELETE` suporta query params e JSON body) e rotas autenticadas de notificações (`GET /notificacoes?desde=&limite=`, `PATCH /notificacoes/{id}`). |
| `bd/CatalogBd.kt` | Wrappers `SessaoBd` para `fn_categories`, `fn_distritos`, `fn_concelhos` e `fn_freguesias`. |
| `repositories/CatalogRepository.kt` | Interface `CatalogRepository` e implementação `DatabaseCatalogRepository`. |
| `routes/CatalogRoutes.kt` | Rotas públicas `GET /categorias`, `GET /geo/distritos`, `GET /geo/distritos/{id}/concelhos` e `GET /geo/concelhos/{id}/freguesias`. |

### 3.3. Testes (`server/src/test/kotlin/ocorrencias/grupo2/pda/estga/`)

| Ficheiro | Tipo | Cobertura |
| :--- | :--- | :--- |
| `auth/CitizenRegistrationDatabaseTest.kt` | Integração (PostgreSQL) | `POST /contas` → `201` + JWT funcional + login subsequente; `PD409` (`A@x.pt` vs `a@x.pt`); password curta (`400` sem inserir); `PD400` direto em `pr_register_user`. |
| `routes/AccountRoutesTest.kt` | Unitário / HTTP | Autenticação obrigatória (`401`), `GET / PATCH /contas/eu`, `PUT /contas/eu/password` (`400`/`403`/`204`), `DELETE /contas/eu` (revogação de token `403 CONTA_BLOQUEADA` e login `401` com `passwordHash = null`). |
| `auth/AccountLifecycleDatabaseTest.kt` | Integração (PostgreSQL) | Perfil + `PD409`, troca de password + login com nova password, remoção RGPD verificando anonimização, token antigo `403`, login `401`, ocorrência preservada com autor `"Utilizador apagado"` e limpeza de `notification_place`, `notification` e `device`. |
| `routes/AlertsRoutesTest.kt` | Unitário / HTTP | Rejeição sem sessão (`401`) e para não-cidadãos (`403 ACESSO_NEGADO`), validação de áreas e parâmetros `?desde=` / `?limite=`, `PATCH /notificacoes/{id}` com `isRead` e `lida`, e `404` para notificações de terceiros. |
| `alerts/AlertsDatabaseTest.kt` | Integração (PostgreSQL) | Expansão concelho → freguesias, idempotência, remoção e remoção de área não seguida sem erro, `PD404` em área inexistente, técnico/gestor → `PD403` e HTTP `403`, filtro `?desde=`, `?limite=`, marcar lida e notificação de outro utilizador → `PD404`. |
| `routes/CatalogRoutesTest.kt` | Unitário / HTTP | Acesso público a `/categorias` e cascata `/geo/*`, mais `404` em IDs inexistentes. |
| `geo/CatalogGeoDatabaseTest.kt` | Integração (PostgreSQL) | 13 categorias semeadas, 29 distritos ordenados incluindo Açores/Madeira, concelhos de Aveiro (inclui Ílhavo, exclui Coimbra), freguesias exclusivas de Ílhavo, e `404` / `PD404` em distrito/concelho inexistente. |

---

## 4. Ficheiros Modificados

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `core/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/AuthDtos.kt` | Adicionados `UpdateProfileRequest` e `ChangePasswordRequest`. |
| `core/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/GeoDtos.kt` | Adicionado `GeoItemDto(id, name)`. |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/bd/UsersBd.kt` | `LoginAccount.passwordHash` alterado para `String?` (login em contas apagadas devolve `401` em vez de `500`); adicionados `userProfile`, `userPasswordHash`, `updateProfile`, `changePassword` e `deleteAccount`. |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/auth/AuthService.kt` | Adicionado `register(name, email, password): LoginResponse` com validação de nome/email/password antes do hash bcrypt e da chamada à BD, emitindo JWT imediatamente. |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/routes/AuthRoutes.kt` | Substituído `POST /auth/register` por `POST /contas` → `201 LoginResponse`, agrupado com `POST /contas/sessao`. |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/routes/Routes.kt` | Registo de `accountRoutes`, `alertsRoutes` e `catalogRoutes`. |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/Application.kt` | Injeção de `CitizenRegistrar`, `AccountProfileRepository` / `AccountService`, `AlertsRepository` e `CatalogRepository` no `Application.module(...)`. |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/AuthApi.kt` | Atualizado `register` para `POST contas` (`AppResult<LoginResponse>`) e adicionados `getProfile`, `updateProfile`, `changePassword` e `deleteAccount`. |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/AlertsApi.kt` | Adicionados `listAlertAreas`, `followArea`, `unfollowArea`, `listNotifications` e `markNotificationRead`. |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/GeoApi.kt` | Adicionados `listDistritos`, `listConcelhos` e `listFreguesias`. |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/IncidentsApi.kt` | Adicionado `listCategories`. |
| `server/src/test/kotlin/ocorrencias/grupo2/pda/estga/auth/AuthServiceTest.kt` | Adicionados testes de registo (hash bcrypt, JWT e rejeição de passwords curtas/`> 72` bytes sem chamar a BD). |
| `server/src/test/kotlin/ocorrencias/grupo2/pda/estga/routes/AuthRoutesTest.kt` | Atualizado para `authRoutes` e adicionados testes HTTP para `POST /contas` (`201` + acesso protegido, `409` case-insensitive e `400` sem chamar a procedure). |

---

## 5. Verificação

### 5.1. Testes Automatizados
Comando executado (com PostgreSQL acessível para os testes de integração no schema `teste`):
```bash
./gradlew :server:test --rerun-tasks :app:shared:jvmTest :app:androidApp:compileDebugKotlin :app:desktopApp:compileKotlin
```

Resultados:
- `:server:test`: **185 passed, 10 skipped, 0 failed** *(os 10 skipped pertencem a `DatabaseAuthenticationTest`, que exige `PDA_AUTH_DB_TESTS=true`)*
- `:app:shared:jvmTest`: **20 passed, 0 skipped, 0 failed**
- `:app:androidApp:compileDebugKotlin`: **sucesso**
- `:app:desktopApp:compileKotlin`: **sucesso**

### 5.2. Notas de Alinhamento
- **Tabela `category`:** mantém o esquema atual de `V1`/`V6` `(id, category, radius)` onde o ícone emoji já faz parte do nome (`"💥 Acidente"`), pelo que `GET /categorias` devolve `{ id, name, radiusMeters }`.
- **Nomenclatura:** as rotinas SQL, DTOs e código Kotlin seguem inglês conforme [`CONVENCOES.md`](./CONVENCOES.md) (exceção para `distrito`/`concelho`/`freguesia`), e as rotas HTTP seguem os caminhos definidos na especificação (`/contas`, `/contas/eu`, `/contas/eu/areas-alerta`, `/notificacoes`, `/categorias`, `/geo/*`).
