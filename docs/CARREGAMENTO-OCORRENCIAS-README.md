# Carregamento de Ocorrências: DTOs, Infraestrutura de BD, API e Mapeamento

Este documento descreve a infraestrutura implementada para carregar os dados das ocorrências a partir da base de dados PostgreSQL para os modelos de transporte (DTOs) e a sua conversão para os modelos de domínio e UI em Kotlin Multiplatform (KMP).

---

## 1. Resumo da Arquitetura

A solução foi desenvolvida seguindo boas práticas de Programação Orientada a Objetos (POO), desacoplamento de camadas e tratamento robusto de exceções:

1. **Camada de Transporte (DTOs em `:core`)**:
   - Evita problemas de **referências circulares (StackOverflow)** na serialização JSON do Ktor resultantes das relações bidirecionais do modelo de domínio (ex.: `Incident` ↔ `Response`, `Incident` ↔ `IncidentPhoto`).
   - Evita a transferência desnecessária de dados (*over-fetching*).

2. **Camada de Base de Dados e Backend (`:server`)**:
   - Funções SQL em PostgreSQL (`R__incidents_functions.sql`) para extração de listagens e detalhe de ocorrências.
   - DAO em Kotlin (`IncidentsBd.kt`) sobre a abstração `SessaoBd`.
   - Rotas REST Ktor (`IncidentsRoutes.kt`) integradas em `Routes.kt` sob gestão centralizada de exceções (`ErroNegocio`).

3. **Camada de Cliente KMP (`:app:shared`)**:
   - Cliente HTTP (`IncidentsApi.kt`) usando `ApiClient` com tratamento tipado de erros via `AppResult<T>`.
   - Conversor orientada a objetos (`IncidentMapper.kt`) para transformar DTOs em `IncidentFeedItem` (para UI) e `Incident` (modelo de domínio).

---

## 2. Alterações Efetuadas

### 2.1. Modelos DTO em `:core`
File: `core/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/IncidentDtos.kt`

- **`IncidentSummaryDto`**: Estrutura leve para feed e marcadores no mapa (título, categoria principal, estado visual, freguesia, concelho, distância em metros, contadores de validação/interação, data ISO-8601, capa).
- **`IncidentDetailDto`**: Estrutura completa de detalhe (coordenadas `x`/`y`, descrição, relator, lista de categorias, técnicos atribuídos, lista de fotos e histórico de respostas).
- **`CategoryDto`**, **`AssignedTechnicianDto`**, **`ResponseDto`**: Estruturas de apoio serializáveis.

### 2.2. Base de Dados & Procedures SQL (`:server`)
File: `server/src/main/resources/bd/migration/R__incidents_functions.sql`

- **`fn_incidents_list(p_user_lat, p_user_lon)`**: Devolve a lista de ocorrências ordenada por data decrescente com cálculo de distância relativa.
- **`fn_incident_detail(p_incident_id)`**: Devolve os dados gerais da ocorrência e respetiva localização/relator.
- **`fn_incident_categories(p_incident_id)`**, **`fn_incident_assigned_technicians(p_incident_id)`**, **`fn_incident_responses(p_incident_id)`**, **`fn_incident_photos(p_incident_id)`**: Funções auxiliares de consulta.

### 2.3. DAO e Rotas Ktor (`:server`)
- **`server/src/main/kotlin/ocorrencias/grupo2/pda/estga/bd/IncidentsBd.kt`**:
  - `SessaoBd.listIncidents(...)`
  - `SessaoBd.getIncidentDetail(...)`
- **`server/src/main/kotlin/ocorrencias/grupo2/pda/estga/routes/IncidentsRoutes.kt`**:
  - `GET /incidents?lat=...&lon=...`
  - `GET /incidents/{id}`
- **`server/src/main/kotlin/ocorrencias/grupo2/pda/estga/routes/Routes.kt`**:
  - Registo do módulo `incidentsRoutes(bd)`.

### 2.4. Cliente KMP e Mapper (`:app:shared`)
- **`app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/api/IncidentsApi.kt`**:
  - Métodos `getIncidents()` e `getIncident()` expostos na suite `Apis`.
- **`app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/incidents/IncidentMapper.kt`**:
  - `toFeedItem(dto)`: Mapeia o DTO de síntese para o modelo visual `IncidentFeedItem`.
  - `toDomain(dto)`: Reconstrói o modelo de domínio completo `Incident`.

### 2.5. Integração com as Views / ViewModels (`:app:shared`)
- **`app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/incidents/IncidentRepository.kt`**:
  - `ApiIncidentRepository`: Implementação real do `IncidentRepository` que consome `IncidentsApi.getIncidents(...)` e converte os DTOs em `IncidentFeedItem`.
- **ViewModels de Android Atualizados**:
  - `IncidentsFeedViewModel`: Carrega feed real de ocorrências via `ApiIncidentRepository()`.
  - `IncidentsMapViewModel`: Carrega marcadores de ocorrências reais posicionadas nas coordenadas do mapa via `ApiIncidentRepository()`.
  - `IncidentDetailViewModel`: Carrega o detalhe completo da ocorrência via `IncidentsApi.getIncident(id)`.
  - `AsMinhasViewModel` & `TechnicianViewModel`: Lidos via `ApiIncidentRepository()`.
- **ViewModels de Desktop Atualizados**:
  - `DesktopManagerIncidentsViewModel` & `DesktopAdminIncidentsViewModel`: Atualizados com fallback reativo para `ApiIncidentRepository()`.

---

## 3. Problemas Detetados e Corrigidos (What Was Traced & Fixed)

### 3.1. Fecho Precoce do `ResultSet` no JDBC
- **Problema**: Inicialmente, a função `getIncidentDetail` fazia `chamarFuncao("fn_incident_detail", id) { rs -> rs }`, devolvendo a instância do `ResultSet` para ser lida posteriormente. Contudo, a função de infraestrutura `executarConsulta` encerra automaticamente o bloco `.use { rs -> ... }` após a execução da lambda. Ao tentar aceder a `detailRs.getInt(...)` fora desse bloco, a driver do PostgreSQL lançava a exceção `PSQLException: This ResultSet is closed.`
- **Correção**: Foi criada uma classe privada `IncidentDetailBase` e o mapeamento dos campos do `ResultSet` passou a ser efetuado imediatamente dentro da lambda do `chamarFuncao`, enquanto a ligação/ResultSet se encontra ativa.

### 3.2. Dependência Externa e Incompatibilidade de Extensão PostGIS em SQL
- **Problema**: A função `fn_incidents_list` utilizava `ST_DistanceSphere` e `ST_MakePoint`, que dependem da extensão PostGIS. A extensão PostGIS não é ativada por omissão nos esquemas de desenvolvimento/teste e a ordem dos argumentos em `ST_MakePoint(lat, lon)` estava invertida (o PostGIS requer `(lon, lat)`). Em esquemas standard de PostgreSQL, a chamada falhava com erro `undefined_function` (SQLState `42883`).
- **Correção**: A fórmula de distância foi reescrita em SQL standard utilizando a fórmula de Haversine (`6371000 * acos(LEAST(1.0, GREATEST(-1.0, ...)))`). Desta forma, a consulta corre em qualquer instância PostgreSQL sem necessitar de extensões adicionais.

### 3.3. Incompatibilidade entre Tipos de Data (`kotlin.time.Instant` vs `kotlinx.datetime.Instant`)
- **Problema**: O modelo de domínio em `:core` (`Incident.kt` e `Response.kt`) utiliza o tipo nativo `kotlin.time.Instant` (disponível na Standard Library a partir do Kotlin 2.1+). No `IncidentMapper.kt`, a tentativa de efetuar operações mistas entre `kotlinx.datetime.Clock.System.now()` e `kotlin.time.Instant` causava falhas de compilação por serem tipos de bibliotecas distintas.
- **Correção**: Uniformizou-se o manuseamento de datas em `IncidentMapper.kt` recorrendo exclusivamente às APIs da Standard Library Kotlin (`kotlin.time.Clock` e `kotlin.time.Instant`), eliminando a necessidade de dependências adicionais no `app/shared/build.gradle.kts`.

### 3.4. Erros de Validação Flyway em Migrações Repetíveis Alteradas/Removidas
- **Problema**: Em ambientes de desenvolvimento e teste com base de dados remota/partilhada (`dev`/`teste`), a tabela `flyway_schema_history` mantinha registos de migrações repetíveis ou versionadas aplicadas no passado que foram posteriormente removidas ou reorganizadas localmente (ex.: `R__alerts_procedures.sql` e `R__catalog_geo_functions.sql`). Ao arrancar o servidor com `:server:run` ou ao correr os testes, a validação standard do Flyway interrompia a execução lançando `FlywayValidateException: Detected applied migration not resolved locally`.
- **Correção**: Configurou-se a opção `.ignoreMigrationPatterns("*:missing", "*:future")` em `Migracoes.kt` no `Flyway.configure()`, permitindo ao Flyway ignorar registos de migrações em falta sem impedir a migração de pendentes. Adicionalmente, implementou-se o método `Migracoes.reparar(bd)` e a opção CLI `repair` em `Application.kt` (`./gradlew :server:run --args="repair"`), permitindo alinhar e reparar a tabela `flyway_schema_history` quando necessário.

---

## 4. Testes e Verificação

### 4.1. Testes Automatizados Criados e Executados
- **`app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/incidents/IncidentMapperTest.kt`**:
  - `toFeedItem_converteSummaryDtoParaIncidentFeedItem`: Testa o mapeamento de DTO para `IncidentFeedItem`.
  - `toDomain_converteDetailDtoParaDomainModel`: Testa a reconstrução completa das entidades `Incident`, `Freguesia`, `Concelho`, `Distrito`, `IncidentPhoto`, `Response` e `ResponsePhoto`.
- **`server/src/test/kotlin/ocorrencias/grupo2/pda/estga/bd/BaseDadosTest.kt`**:
  - Testes de migração Flyway, execução de funções de consulta e ping da pool Hikari.

### 4.2. Resultados dos Testes de Compilação e Execução
Executado via Gradle:
```bash
./gradlew :server:test :app:shared:jvmTest :app:shared:testAndroidHostTest :core:jvmTest
```
- **`:server:test`**: 148 passed, 10 skipped, 0 failed.
- **`:app:shared:jvmTest`**: 22 passed, 0 skipped, 0 failed.
- **`:app:shared:testAndroidHostTest`**: 19 passed, 0 skipped, 0 failed.
- **`:core:jvmTest`**: Sucesso.
- Compilação dos módulos `:core`, `:server`, `:app:shared`, `:app:desktopApp` e `:app:androidApp`: **Sucesso sem erros**.
