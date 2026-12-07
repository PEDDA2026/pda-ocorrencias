# PDA Ocorrências

Projeto Kotlin Multiplatform direcionado a **Android**, **Desktop (JVM)** e **Servidor (Ktor)**.

## Estrutura do projeto

* [`/app/shared`](./app/shared/src) — código e UI partilhados (Compose Multiplatform) entre Android e Desktop (`commonMain`, `androidMain`, `jvmMain`).
* [`/app/androidApp`](./app/androidApp) — aplicação Android.
* [`/app/desktopApp`](./app/desktopApp) — aplicação Desktop (JVM).
* [`/core`](./core/src) — modelos e código partilhado entre apps e servidor.
* [`/server`](./server/src/main/kotlin) — servidor Ktor, acesso à BD PostgreSQL e migrações Flyway.
* [`pda`](./pda) e [`pda.ps1`](./pda.ps1) — scripts CLI para **Linux/macOS** e **Windows (PowerShell)**.

---

## Arranque rápido

1. Liga a **VPN da UA** (se estiveres fora da rede da universidade).
2. Corre o setup na raiz do projeto:

**Linux / macOS:**
```bash
./pda setup
```

**Windows (PowerShell):**
```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\pda.ps1 setup
```

Se ainda não existir `.env`, o `setup` cria-o a partir de [`.env.exemplo`](./.env.exemplo). Preenche as credenciais da BD e volta a correr `setup`.

3. Arranca o servidor e a app:
```bash
./pda server     # servidor Ktor (porta 8080)
./pda desktop    # app Desktop
./pda android    # instala, ativa adb reverse e abre a app Android
```

---

## Comandos (`./pda` / `.\pda.ps1`)

| Comando | O que faz |
|---|---|
| `./pda ajuda` | Lista todos os comandos (aliases: `help`, `-h`, `--help`). |
| `./pda setup` | Verifica JDK 17+, Android SDK e ADB, cria `.env` se faltar e testa a BD. |
| `./pda db-teste` | Testa a ligação à BD da UA (versão, extensões, permissões e `fn_ping`). |
| `./pda db-migrar` | Aplica as migrações Flyway pendentes (esquema, limites OSM, referência e procedures). |
| `./pda hash-password <pw>` | Gera o hash BCrypt de uma password para usar nas sementes. |
| `./pda reset` | Repõe o schema de testes (`PDA_TEST_SCHEMA`, omissão `dev`): migrações + sementes. |
| `./pda reset-demo` | Repõe o schema de demonstração (`PDA_DEMO_SCHEMA`, omissão `pda_demo`; pede confirmação). |
| `./pda server` | Arranca o servidor Ktor com o `.env` carregado. |
| `./pda desktop` | Arranca a app Desktop com o `.env` carregado. |
| `./pda apk` | Compila o APK de debug e mostra o caminho do ficheiro gerado. |
| `./pda emulador [avd]` | Arranca o AVD indicado ou o primeiro emulador disponível. |
| `./pda android` | Instala o APK, configura `adb reverse` e abre a app no emulador/telemóvel. |
| `./pda gps <lat> <lon>` | Simula GPS no emulador (ex.: `./pda gps 40.574 -8.444`). |
| `./pda ip` | Mostra o IP local do PC para ligar telemóveis físicos. |
| `./pda testes` | Corre todas as verificações e testes do projeto (`./gradlew check`). |
| `./pda mapa` | Gera o mapa de Portugal se faltar ou estiver estragado (1x, ~15 min) e arranca o contentor de tiles. |
| `./pda tiles` | Volta a gerar o mapa com dados novos do OpenStreetMap. |
| `./pda mapa-teste` | Verifica o mapa: ficheiro, contentor, `.env` e `/tiles` pela API (só lê, não altera nada). |

Notas:
- Em **Windows**, substitui `./pda` por `.\pda.ps1` (os nomes dos comandos são idênticos).
- `reset` e `reset-demo` requerem o cliente `psql` no `PATH`; `reset` bloqueia automaticamente se o schema contiver `demo`.
- Em `gps <lat> <lon>`, o script envia automaticamente `<lon> <lat>` ao `adb emu geo fix`.

---

## Variáveis de ambiente (`.env`)

Modelo em [`.env.exemplo`](./.env.exemplo):

| Variável | Obrigatória | Omissão | Uso |
|---|---|---|---|
| `PDA_DB_URL` | Sim | — | URL JDBC do PostgreSQL da UA |
| `PDA_DB_UTILIZADOR` | Sim | — | Utilizador da BD |
| `PDA_DB_PASSWORD` | Sim | — | Password da BD |
| `PDA_JWT_SEGREDO` | Sim | — | Segredo para tokens JWT |
| `PDA_DB_SCHEMA` | Não | `dev` | Schema usado pelo servidor e migrações |
| `PDA_TEST_SCHEMA` | Não | `dev` | Schema reposto por `reset` |
| `PDA_DEMO_SCHEMA` | Não | `pda_demo` | Schema reposto por `reset-demo` |
| `PDA_PORTA` | Não | `8080` | Porta HTTP do servidor (`server`, `android`, `ip`) |
| `PDA_FOTOS_DIR` | Não | `./fotos` | Pasta local de fotos |
| `PDA_TILES_INTERNO_URL` | Não | — (sem ela `/tiles` dá 503) | Endereço interno do contentor de tiles, ex.: `http://127.0.0.1:8081/styles/basic-preview` (ver [Mapa](#mapa-tiles)) |
| `PDA_SERVIDOR_URL_ANDROID` | Não | `http://127.0.0.1:8080` | URL do servidor na app Android |
| `PDA_SERVIDOR_URL_DESKTOP` | Não | `http://localhost:8080` | URL do servidor na app Desktop |

---

## Mapa (tiles)

O mapa é servido **pela API** (`PEDDA-57`): as apps pedem `GET /tiles/{z}/{x}/{y}.png` (ou `@2x.png`, 512 px) ao mesmo endereço das outras rotas, com `Apis.tiles.getTile(z, x, y, highDensity)`. O servidor vai buscar o PNG a um contentor `tileserver-gl` que só escuta em `127.0.0.1:8081` — não se abre na firewall.

**Primeira vez:** o `./pda setup` trata do mapa sozinho (ou, mais tarde, `./pda mapa`). Precisa de Docker ou Podman, ~3 GB livres e ~15 min:

1. descarrega o OpenStreetMap de Portugal da [Geofabrik](https://download.geofabrik.de/europe/portugal.html) e confirma-o com o `.md5` que ela publica;
2. converte-o em `mapa/dados/portugal.mbtiles` (~400 MB, fora do git) com o Planetiler, num contentor;
3. arranca o contentor `pda-tiles` e pede-lhe um tile do campus da UA — só diz OK se vier com ruas.

**Dia a dia:** `./pda server` confirma que o contentor do mapa está a correr (arranca-o se for preciso) e avisa se faltar `PDA_TILES_INTERNO_URL` no `.env`. Testar no browser: <http://localhost:8080/tiles/10/487/385.png> (Aveiro).

Sem a variável ou com o contentor parado, `/tiles` responde **503** e o resto da API funciona normalmente. O mapa nunca impede o servidor de arrancar.

**Se o mapa não aparecer:** `./pda mapa-teste` verifica o ficheiro, o contentor, o `.env` e o `/tiles` pela API (se o servidor estiver a correr) e diz o que fazer em cada caso:

| Problema | Comando |
|---|---|
| Sem mapa, ficheiro estragado, falta `PDA_TILES_INTERNO_URL` no `.env`, contentor parado ou `/tiles` com 503 | `./pda mapa` (e reiniciar o `./pda server`) |
| Mapa incompleto (tile de teste vazio) ou mapa gerado inválido | `./pda tiles` |
| `O contentor 'pda-tiles' não é desta pasta` | `docker rm -f pda-tiles` (não tem dados) e `./pda mapa` |

No Windows os comandos são os mesmos com `.\pda.ps1`. Nos outros casos, o aviso do `mapa-teste` diz o comando.

Para atualizar o mapa com dados mais recentes: `./pda tiles`.

Atribuição obrigatória quando se mostra o mapa: © OpenMapTiles © OpenStreetMap contributors.

---

## Comandos Gradle úteis

- **Desktop (hot reload):** `./gradlew :app:desktopApp:hotRun --auto`
- **Testes por módulo:**
  - Android: `./gradlew :app:shared:testAndroidHostTest`
  - Desktop: `./gradlew :app:shared:jvmTest`
  - Server: `./gradlew :server:test`

---

## O que falta atualizar futuramente

- **Mapa / tiles (`PEDDA-57`):** falta testar o `.\pda.ps1 mapa` / `setup` / `server` num Windows com o Docker Desktop.
- **Testes de API (`PEDDA-26`):** adicionar o subcomando `api-testes` para a coleção de regressão.
- **Validação em Windows (`PEDDA-56`):** testar `.\pda.ps1` numa máquina Windows limpa (com e sem VPN da UA).
- **Nota sobre `db-geo` (`PEDDA-14`):** já integrado na migração Flyway [`V3__dados_osm.sql`](./server/src/main/resources/bd/migration/V3__dados_osm.sql), aplicada automaticamente em `db-migrar` e `reset`.
