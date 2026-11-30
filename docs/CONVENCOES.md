# Naming & Stored Procedure Conventions

## 1. Language Rule

Everything in the codebase, database, API, and tests is written in **English**.

**Exception:** Portuguese administrative divisions remain in Portuguese across all layers (SQL, Kotlin, JSON, UI):
- `distrito` / `Distrito`
- `concelho` / `Concelho`
- `freguesia` / `Freguesia`

---

## 2. Database (PostgreSQL)

### 2.1. Tables & Columns
- **Tables:** `snake_case`, singular, in English (except `distrito`, `concelho`, `freguesia`).
    - Examples: `user`, `incident`, `category`, `entity`, `response`, `freguesia`.
- **Primary keys:** `id`.
- **Foreign keys:** `<table>_id` (e.g., `freguesia_id`, `state_id`), or `<role>_id` when multiple FKs reference the same table or when the role is clearer (e.g., `author_id`, `technician_id`).
- **Booleans:** with is prefix (`is_blocked`).

### 2.2. Stored Procedures & Functions
One database routine per API operation.

| Operation Type | SQL Object | Naming Pattern | Invocation |
| :--- | :--- | :--- | :--- |
| Read (returns rows) | `FUNCTION ... RETURNS TABLE(...)` | `fn_<object>_<detail>` (e.g., `fn_incidents_feed`) | `SELECT * FROM fn_...(...)` |
| Write returning data (e.g., new `id`) | `FUNCTION ... RETURNS ...` | `pr_<verb>_<object>` (e.g., `pr_create_incident`) | `SELECT * FROM pr_...(...)` |
| Write returning nothing | `PROCEDURE` | `pr_<verb>_<object>` (e.g., `pr_delete_user`) | `CALL pr_...(...)` |

- `Procedures.kt` abstracts both `SELECT` and `CALL` invocations.
- **Parameters:** prefix `p_`. The primary object ID is always `p_<object>_id` (e.g., `p_incident_id`), never `p_id`.
- **Local variables:** prefix `v_` (e.g., `v_incident_id`, `v_distance_km`).
- **Transactions:** Every composite write runs as a single atomic transaction inside the routine.

## 3. Kotlin (All Modules)

### 3.1. Package Structure
- **Base package:** `pt.ua.estga.ocorrencias`
- **Shorthand used in tasks:** `.../` = `src/<sourceSet>/kotlin/pt/ua/estga/ocorrencias/`
- **Feature packages (consistent across all modules):**
  `incidents`, `places`, `users`, `associativeClasses`
- **Technical layer packages (only where applicable):**
    - **Core/Shared:** `domain`, `api`, `rules`
    - **Server:** `db`, `routes`, `auth`

### 3.2. Server Layer
- **Database wrappers:** `db/<Area>Db.kt` — one function per routine, matching its name in `camelCase` without prefix:
    - `pr_create_incident` → `createIncident(...)`
    - `fn_incidents_feed` → `incidentsFeed(...)`
- **Routes:** `routes/<Area>Routes.kt` exposing `fun Route.<area>Routes()`, using the same `<Area>` name as `<Area>Db.kt`.
- **URL paths:** plural nouns, English, `kebab-case` (e.g., `/incidents/{id}/invalidations`).
    - **Exception:** role workspace prefixes stay singular: `/entity`, `/technician`, `/management`. Paths under them follow the plural rule (e.g., `/technician/assigned-incidents`).
- **JSON payloads:** `camelCase`.

### 3.3. Client & UI Layer
- **API clients:** `<Area>Api.kt` — one function per route starting with an action verb (e.g., `listIncidents`, `getIncident`, `createIncident`), returning `AppResult<T>` (or `Result<T>`).
- **ViewModels:** `<Screen>ViewModel` + `<Screen>State` (`data class`).
    - Actions use verbs (`loadFeed`, `submitIncident`).
    - Callbacks to parent composables use `on<Event>` (`onIncidentClick`, `onBack`).
- **UI Components (Compose Multiplatform):**
    - `<Name>Screen` — full screen
    - `<Role>Panel` — desktop panel
    - `<Name>Section` — section inside a panel
    - `<Name>Dialog` — modal dialog
    - Reusable components are named after what they render (e.g., `IncidentCard`, `StateBadge`).

### 3.4. Tests
- **File name:** `<File>Test.kt` in the same package as the class under test.
- **Test method names:** descriptive sentences in backticks (e.g., `` `invalidating outside radius is rejected` ``).
- 

