# PEDDA-21 — Listagens Paginadas de Ocorrências (Feed, As Minhas, Entidade, Técnico)

Documentação consolidada de tudo o que foi criado e modificado na branch `PEDDA-21-listagens-ocorrencias` (após merge com a `main` em `5040acf`), seguindo [`docs/CONVENCOES.md`](./CONVENCOES.md).

---

## 1. Resumo dos Objetivos

1. **Funções PostgreSQL comuns a todas as listagens (sem N+1):**
   - Cada listagem devolve apenas `(id, total)` via `COUNT(*) OVER()`, com filtros opcionais (`NULL` = sem filtro) e paginação (`pageSize` por omissão `20`, máximo `50`).
   - Quando a página não está vazia, os detalhes são carregados em **3 chamadas fixas em lote** (`fn_incidents_categories`, `fn_incidents_photos`, `fn_incidents_details`), totalizando sempre **4 chamadas à BD** independentemente do tamanho da página (1 chamada quando vazia).
2. **Exclusão global de ocorrências ocultas:**
   - Ocorrências com `is_hidden = true` são excluídas de **todas** as 4 listagens e das contagens da entidade (`WHERE NOT i.is_hidden`), independentemente do papel do utilizador.
3. **Encaminhamento dinâmico da caixa da entidade:**
   - Sem tabela `incident_entity` dedicada: `fn_incidents_by_entity` e `fn_entity_incident_counts` selecionam ocorrências com **pelo menos uma categoria em comum** (`incident_category` ∩ `area_expertise`) **e** cuja `freguesia_id` (`varchar(6)`) pertence à `area_operation` da entidade, usando `EXISTS` para evitar duplicados.
4. **Pesquisa por texto, raio e ordenação:**
   - Pesquisa `ILIKE` (case-insensitive) em `title` e `description`, com escape de `\`, `%` e `_`.
   - *Nota `unaccent`:* embora a extensão `unaccent` (v1.1) esteja disponível no PostgreSQL 14 da UA, não foi instalada em `public` para manter compatibilidade segura entre os schemas isolados (`dev`, `teste`, `pda_test` via `currentSchema`).
   - Filtro por raio no feed público com pré-filtro por bounding box de `lat`/`lon` + distância Haversine em metros (sem PostGIS), e ordenação `RECENT` (omissão) ou `DISTANCE` com desempate `i.date DESC, i.id DESC`.
   - `includeClosed = false` exclui o estado `FECHADA`.
5. **Rotas alinhadas com [`docs/CONVENCOES.md`](./CONVENCOES.md) e cliente sincronizado:**
   - As rotas de listagem foram uniformizadas para inglês e passaram a devolver respostas paginadas (`Page<IncidentSummaryDto>` / `EntityIncidentsPageDto`), com o cliente `IncidentsApi` e `ApiIncidentRepository` atualizados em conformidade.

---

## 2. Rotas da API

| Listagem | Rota | Papel | Resposta |
| :--- | :--- | :--- | :--- |
| Feed público | `GET /incidents?q=&categoryId=&lat=&lon=&radiusMeters=&includeClosed=&order=&page=&pageSize=` | Público (opcional) | `Page<IncidentSummaryDto>` |
| As minhas | `GET /accounts/me/incidents?lat=&lon=&page=&pageSize=` | `CITIZEN` | `Page<IncidentSummaryDto>` |
| Caixa da entidade | `GET /entity/incidents?q=&stateId=&categoryId=&freguesiaId=&withoutTechnician=&includeClosed=&lat=&lon=&page=&pageSize=` | `ENTITY_MANAGER` (`403` sem `entityId`) | `EntityIncidentsPageDto` (`page` + `counts`) |
| Tarefas do técnico | `GET /technician/assigned-incidents?stateId=&includeClosed=&lat=&lon=&page=&pageSize=` | `TECHNICIAN` | `Page<IncidentSummaryDto>` |

---

## 3. Ficheiros Criados

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `core/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/PageDto.kt` | DTO genérico `@Serializable data class Page<T>(items, total, page, pageSize, hasMore)`. |
| `core/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/incidents/IncidentFilter.kt` | Define `IncidentSortOrder` (`RECENT`, `DISTANCE`) e `IncidentFilter` partilhado entre servidor e cliente, com `DEFAULT_PAGE = 1`, `DEFAULT_PAGE_SIZE = 20` e `MAX_PAGE_SIZE = 50`. |
| `server/src/test/kotlin/ocorrencias/grupo2/pda/estga/incidents/IncidentsListingsDatabaseTest.kt` | Testes de integração à BD real (schema `teste`, com `assumeTrue` se BD inacessível e limpeza em `finally`) cobrindo contagem fixa de chamadas (4 para páginas de 10 e 50; 1 para página vazia), paginação (`total`, `hasMore`), pesquisa em título e descrição, combinação de filtros, raio Haversine, ordenação `DISTANCE`, exclusão de `is_hidden = true` em todas as listagens/contagens, encaminhamento da entidade (`area_expertise` + `area_operation` sem duplicados), `withoutTechnician` e isolamento por autor/técnico. |

---

## 4. Ficheiros Modificados

### 4.1. Base de Dados e Núcleo (`core`)

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/bd/BaseDados.kt` | Adicionado suporte a `IntArray` em `associarParametros` (`stmt.connection.createArrayOf("integer", ...)` + `setArray`) para passagem de arrays `integer[]` às funções PostgreSQL. |
| `server/src/main/resources/bd/migration/R__incidents_functions.sql` | Removidas as versões antigas de `fn_incidents_list` e adicionadas `fn_incidents_feed`, `fn_incidents_by_author`, `fn_incidents_by_entity`, `fn_incidents_by_technician`, `fn_entity_incident_counts`, `fn_incidents_details` (ordenada por `array_position`, datas UTC `AT TIME ZONE 'UTC'`), `fn_incidents_categories` e `fn_incidents_photos`. |
| `core/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/IncidentDtos.kt` | Adicionados `StateCountDto(state, total)` e `EntityIncidentsPageDto(page, counts)`. |

### 4.2. Servidor (`server`)

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/bd/IncidentsBd.kt` | Adicionados o mapeador reutilizável `ResultSet.toIncidentSummary(...)`, a função central `SessaoBd.incidentPage(scope, filter, page, pageSize)` (1 chamada IDs + 3 em lote) e `SessaoBd.entityIncidentCounts(entityId)`. |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/repositories/IncidentListings.kt` | Adicionado `IncidentScope.ForEntity(entityId)`, atualizado `list(...)` para aceitar `IncidentFilter`/`page`/`pageSize` e devolver `Page<IncidentSummaryDto>`, e adicionado `countsForEntity(entityId)`. |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/repositories/IncidentsRepository.kt` | Atualizado `listIncidents(...)` para aceitar `IncidentFilter`/`page`/`pageSize` e delegar para `bd.incidentPage(IncidentScope.Public, ...)`. |
| `server/src/main/kotlin/ocorrencias/grupo2/pda/estga/routes/IncidentsRoutes.kt` | Atualizadas as rotas para `GET /incidents`, `GET /accounts/me/incidents`, `GET /entity/incidents` e `GET /technician/assigned-incidents`, com parsing de query params, clamp de `pageSize` a `1..50` e validação de `entityId` no gestor de entidade. |

### 4.3. Cliente (`app/shared`) e Testes

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/IncidentsApi.kt` | Atualizados os métodos e URLs (`/accounts/me/incidents`, `/technician/assigned-incidents`), adicionado `getEntityIncidents(...)` (`/entity/incidents`), suporte a `IncidentFilter` + paginação e retorno `AppResult<Page<IncidentSummaryDto>>` / `AppResult<EntityIncidentsPageDto>`. |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/incidents/IncidentRepository.kt` | Atualizado `ApiIncidentRepository.getIncidentsFeedResult` para ler `result.data.items`. |
| `server/src/test/kotlin/ocorrencias/grupo2/pda/estga/routes/IncidentsRoutesTest.kt` | Expandido para cobrir `GET /incidents`, `GET /accounts/me/incidents`, `GET /entity/incidents` e `GET /technician/assigned-incidents` (401, 403, gestor sem `entityId`, parsing de filtros e clamp de `pageSize`). |
| `server/src/test/kotlin/ocorrencias/grupo2/pda/estga/incidents/IncidentsDatabaseTest.kt` | Atualizado para descodificar `Page<IncidentSummaryDto>` na resposta de `GET /incidents`. |

---

## 5. Verificação

Comandos executados (com ligação VPN à BD PostgreSQL `14.20` da UA):

```bash
./gradlew :server:dbTeste
./gradlew :server:test --tests ocorrencias.grupo2.pda.estga.routes.IncidentsRoutesTest \
  --tests ocorrencias.grupo2.pda.estga.incidents.IncidentsDatabaseTest \
  --tests ocorrencias.grupo2.pda.estga.incidents.IncidentsListingsDatabaseTest
./gradlew check :app:desktopApp:compileKotlin :app:androidApp:assembleDebug
```

Resultados:
- Testes de ocorrências (rotas + integração à BD real): **14 passed, 0 skipped, 0 failed**.
- `:server:test`: **199 passed, 10 skipped, 0 failed**.
- `:app:shared:jvmTest`: **64 passed, 0 skipped, 0 failed**.
- `:app:shared:testAndroidHostTest`: **70 passed, 0 skipped, 0 failed**.
- `:core:jvmTest`: **20 passed, 0 skipped, 0 failed**.
- `:core:testAndroidHostTest`: **20 passed, 0 skipped, 0 failed**.
- `:app:desktopApp:test`: **10 passed, 0 skipped, 0 failed**.
- `:app:androidApp:testDebugUnitTest`: **3 passed, 0 skipped, 0 failed**.
- `:app:desktopApp:compileKotlin` e `:app:androidApp:assembleDebug`: **sucesso**.
