# PDA Ocorrências: correr tudo localmente

Projeto Kotlin Multiplatform com app **Android**, app **Desktop (JVM)** e **Servidor (Ktor)**.

Neste modo o servidor e o mapa correm no próprio PC, e a base de dados é a PostgreSQL da UA.

Para usar só as apps, com o servidor já montado, ver [README-HOMELAB.md](./README-HOMELAB.md).

---

## Arranque rápido

**Requisitos:** JDK 17+, Android SDK, Docker ou Podman, cliente `psql`, ~3 GB livres, VPN da UA (fora da rede da universidade) e as credenciais da BD.

1. Liga a **VPN da UA**.
2. Cria o `.env` na raiz do projeto, a partir de [`.env.exemplo`](./.env.exemplo), e preenche:

```env
PDA_DB_URL=jdbc:postgresql://<host>:5432/<bd>
PDA_DB_UTILIZADOR=<utilizador>
PDA_DB_PASSWORD=<password>
PDA_JWT_SEGREDO=<texto longo e aleatório>

# Schema próprio, para não mexer nos dados do grupo
PDA_DB_SCHEMA=avaliacao
PDA_TEST_SCHEMA=avaliacao

PDA_SERVIDOR_URL_ANDROID=http://127.0.0.1:8080
PDA_SERVIDOR_URL_DESKTOP=http://localhost:8080
```

3. Prepara o ambiente. Na primeira vez gera o mapa e demora ~20 min:

**Linux / macOS:**
```bash
./pda setup
```

**Windows (PowerShell):**
```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\pda.ps1 setup
```

4. Cria as tabelas e os dados de demonstração:

```bash
./pda reset
```

> **Atenção:** o `reset` apaga tudo o que estiver no schema `PDA_TEST_SCHEMA`. Se essa variável faltar, usa o `dev`, que é o do grupo. Confirma o `.env` antes.

5. Arranca o servidor e, noutro terminal, as apps:

```bash
./pda server     # servidor Ktor (porta 8080)
./pda desktop    # app Desktop
./pda android    # instala, ativa adb reverse e abre a app Android
```

Em Windows, substitui `./pda` por `.\pda.ps1`. Para confirmar o servidor: <http://localhost:8080/saude>.

As **notificações push** são opcionais: precisam da chave do Firebase, que não está no projeto (ver [`secrets/README.md`](./secrets/README.md)). Sem ela, o resto funciona.

---

## Contas de demonstração

A password é `pda12345` em todas.

| Papel | Email | App |
|---|---|---|
| Gestor da plataforma | `gestor@pda.pt` | Desktop |
| Gestor de entidade | `entidade1@pda.pt` (CM Aveiro), `entidade2@pda.pt` (CM Ílhavo), `entidade3@pda.pt` (Infraestruturas de Portugal), `entidade4@pda.pt` (Proteção Civil) | Desktop |
| Técnico | `tecnico1@pda.pt` a `tecnico4@pda.pt`, pela mesma ordem | Android |
| Cidadão | `cidadao1@pda.pt` | Android |

Também se pode criar uma conta de cidadão no registo da app. As ocorrências de demonstração ficam junto ao campus de Santiago, em Aveiro.

No emulador, a posição GPS define-se com `./pda gps <lat> <lon>`:

```bash
./pda gps 40.6305 -8.6575    # campus de Santiago, Aveiro
./pda gps 40.5744 -8.4436    # ESTGA, Águeda
```

---

## Estrutura do projeto

* [`/app/shared`](./app/shared/src) — código e UI partilhados (Compose Multiplatform) entre Android e Desktop (`commonMain`, `androidMain`, `jvmMain`).
* [`/app/androidApp`](./app/androidApp) — aplicação Android.
* [`/app/desktopApp`](./app/desktopApp) — aplicação Desktop (JVM).
* [`/core`](./core/src) — modelos e código partilhado entre apps e servidor.
* [`/server`](./server/src/main/kotlin) — servidor Ktor, acesso à BD PostgreSQL e migrações Flyway.
* [`pda`](./pda) e [`pda.ps1`](./pda.ps1) — scripts CLI para **Linux/macOS** e **Windows (PowerShell)**.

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
| `./pda mapa` | Gera o mapa e os limites administrativos se faltarem ou estiverem estragados (1x, ~20 min) e arranca o contentor de tiles. |
| `./pda tiles` | Volta a gerar o mapa com dados novos do OpenStreetMap. |
| `./pda limites` | Volta a gerar os limites de distritos, concelhos e freguesias (CAOP2025 da DGT). |
| `./pda mapa-teste` | Verifica o mapa: ficheiros, contentor, `.env`, `/tiles` e `/geo/freguesia` pela API (só lê, não altera nada). |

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
| `PDA_FOTOS_DIR` | Não | `server/src/main/resources/photos/users` | Pasta local de fotos, com uma subpasta por schema (ver [Fotografias](#fotografias)) |
| `PDA_TILES_INTERNO_URL` | Não | — (sem ela `/tiles` dá 503) | Endereço interno do contentor de tiles: `http://127.0.0.1:8081/styles/pda` (ver [Mapa](#mapa-tiles)) |
| `PDA_FREGUESIAS_FICHEIRO` | Não | — (sem ela `/geo/freguesia` dá 503) | Polígonos das freguesias: `mapa/dados/freguesias.geojsonl` (ver [Freguesia de um ponto](#freguesia-de-um-ponto)) |
| `PDA_FIREBASE_CHAVE` | Não | — (sem ela não se enviam notificações) | Chave da conta de serviço do Firebase: `secrets/firebase.json`, **nunca no git** (ver [`secrets/README.md`](./secrets/README.md)) |
| `PDA_MIN_VOTOS_FALSO_REPORTE` | Não | `10` | Mínimo de votos combinados (validações + invalidações) para sinalizar uma ocorrência como "Possível Falso Reporte" |
| `PDA_PERCENTAGEM_INVALIDACOES_FALSO_REPORTE` | Não | `20` | Percentagem mínima de invalidações no total de votos para sinalizar como "Possível Falso Reporte" (`GET /management/incidents?flagged=true`) |
| `PDA_SERVIDOR_URL_ANDROID` | Não | `http://127.0.0.1:8080` | URL do servidor na app Android |
| `PDA_SERVIDOR_URL_DESKTOP` | Não | `http://localhost:8080` | URL do servidor na app Desktop |

Ao compilar o Android, `-Ppda.servidor=<url>` tem prioridade sobre `pda.servidor` no `local.properties` da raiz e sobre `PDA_SERVIDOR_URL_ANDROID` no `.env`. A API e o mapa usam este endereço. Para um APK de release, indica um endereço HTTPS.

Por exemplo, para testar com um servidor da rede local:

```sh
./gradlew :app:androidApp:assembleDebug -Ppda.servidor=http://192.168.1.20:8080
```

---

## Fotografias

Cada schema (`PDA_DB_SCHEMA`) guarda as suas fotografias numa subpasta de `PDA_FOTOS_DIR`, para que os dados de teste e de demonstração não se misturem com os outros. Na BD fica só o nome do ficheiro.

```text
<PDA_FOTOS_DIR>/
├── dev/          # fotografias do schema dev
├── pda_demo/     # fotografias do schema pda_demo
└── *.jpeg, …     # anteriores a esta estrutura: só leitura, o servidor não as altera nem apaga
```

**Cópia de segurança:** a BD e as fotografias só fazem sentido juntas. Faz primeiro a da BD e logo a seguir a da pasta: assim todas as fotografias referidas na cópia da BD existem na cópia da pasta, salvo as apagadas entre as duas. Para uma cópia exata, para o servidor antes.

```bash
pg_dump --schema=dev --format=custom --file=pda-dev.dump "<ligação à BD>"
tar -czf pda-fotos.tar.gz -C "<PDA_FOTOS_DIR>" .
```

Para repor, usa as duas cópias do mesmo momento e mantém o nome do schema, que é também o da subpasta.

---

## Mapa (tiles)

O mapa é servido **pela API**: as apps pedem `GET /tiles/{z}/{x}/{y}.png` (ou `@2x.png`, 512 px) ao mesmo endereço das outras rotas, com `Apis.tiles.getTile(z, x, y, highDensity)`. O servidor vai buscar o PNG a um contentor `tileserver-gl` que só escuta em `127.0.0.1:8081` — não se abre na firewall.

O contentor desenha os PNG com o estilo **`pda`** (`mapa/estilos/pda.json`), que junta duas fontes declaradas em `mapa/config.json`:

| Ficheiro (em `mapa/dados/`, fora do git) | O quê | Fonte | Gerado por |
|---|---|---|---|
| `portugal.mbtiles` (~400 MB) | mapa base: ruas, edifícios, nomes, água… | OpenStreetMap ([Geofabrik](https://download.geofabrik.de/europe/portugal.html)) | `./pda tiles` (Planetiler) |
| `caop2025.mbtiles` (~32 MB) | linhas dos distritos (z5+), concelhos (z8+) e freguesias (z11+, tracejado) | [CAOP2025 da DGT](https://www.dgterritorio.gov.pt/cartografia/cartografia-tematica/caop) | `./pda limites` (GDAL + tippecanoe) |
| `freguesias.geojsonl` (~100 MB) | polígonos das 3259 freguesias, lidos pelo **servidor** | CAOP2025 da DGT | `./pda limites` |

**Primeira vez:** o `./pda setup` trata do mapa sozinho (ou, mais tarde, `./pda mapa`). Precisa de Docker ou Podman, ~3 GB livres e ~20 min:

1. descarrega o OpenStreetMap de Portugal da Geofabrik e confirma-o com o `.md5` que ela publica;
2. converte-o em `mapa/dados/portugal.mbtiles` com o Planetiler, num contentor;
3. descarrega da DGT os 3 zips da CAOP2025 (continente, Açores, Madeira; ~140 MB) para `mapa/dados/caop/`;
4. converte-os para lat/lon com o GDAL (`mapa/limites/converter.sh`) e gera os tiles com o tippecanoe (`mapa/limites/tiles.sh`), ambos em contentores — a imagem do tippecanoe é criada 1x a partir de `mapa/limites/tippecanoe/Dockerfile` (~2 min);
5. completa o `.env` (`PDA_TILES_INTERNO_URL` com o estilo `pda` e `PDA_FREGUESIAS_FICHEIRO`);
6. arranca o contentor `pda-tiles` e pede-lhe um tile do campus da UA — só diz OK se vier com ruas.

**Dia a dia:** `./pda server` confirma que o contentor do mapa está a correr (arranca-o se for preciso) e avisa se faltar alguma variável no `.env`. Testar no browser: <http://localhost:8080/tiles/12/1949/1546.png> (Aveiro, com limites).

Sem as variáveis, sem os ficheiros ou com o contentor parado, `/tiles` e `/geo/freguesia` respondem **503** e o resto da API funciona normalmente. O mapa nunca impede o servidor de arrancar.

**Se o mapa não aparecer:** `./pda mapa-teste` verifica os ficheiros, o contentor, o `.env`, o `/tiles` e o `/geo/freguesia` pela API (se o servidor estiver a correr) e diz o que fazer em cada caso:

| Problema | Comando |
|---|---|
| Sem mapa ou sem limites, ficheiro estragado, falta uma variável no `.env`, contentor parado ou 503 | `./pda mapa` (e reiniciar o `./pda server`) |
| `.env` ainda com `.../styles/basic-preview` (estilo antigo, já não existe) | `./pda mapa` (troca-o por `.../styles/pda`) |
| Mapa incompleto (tile de teste vazio) ou mapa gerado inválido | `./pda tiles` |
| Limites estragados ou zip da DGT corrompido | `./pda limites` |
| `O contentor 'pda-tiles' não é desta pasta` | `docker rm -f pda-tiles` (não tem dados) e `./pda mapa` |

No Windows os comandos são os mesmos com `.\pda.ps1`. Nos outros casos, o aviso do `mapa-teste` diz o comando.

Para atualizar com dados mais recentes: `./pda tiles` (OpenStreetMap) e `./pda limites` (CAOP). Quando a DGT publicar uma CAOP nova (ex.: 2026), mudam os nomes dos zips em `LIMITES_ZIPS` (`pda` e `pda.ps1`) e em `mapa/limites/converter.sh`.

Atribuição obrigatória quando se mostra o mapa: © OpenMapTiles © OpenStreetMap contributors · Limites: © DGT — CAOP2025.

### Freguesia de um ponto

`GET /geo/freguesia?lat=..&lon=..` diz em que freguesia fica um ponto (ex.: a posição GPS de uma ocorrência). É **pública** e não usa a BD nem o contentor: o servidor lê `PDA_FREGUESIAS_FICHEIRO` **uma vez no arranque** (~2 s, ~60 MB de memória) e cada pedido é uma conta em memória (JTS: índice `STRtree` + "ponto dentro de polígono").

```console
$ curl "http://localhost:8080/geo/freguesia?lat=40.6303&lon=-8.6575"
{"id":"010517","name":"Glória e Vera Cruz","officialName":"União das freguesias de Glória e Vera Cruz",
 "concelhoId":"0105","concelhoName":"Aveiro","distritoId":"01","distritoName":"Aveiro"}
```

- Os ids são as **chaves da BD** (`freguesia.id`, `concelho.id`, `distrito.id`; códigos DICOFRE oficiais): servem diretamente para criar a ocorrência.
- **404** → o ponto não fica em nenhuma freguesia (mar, fora de Portugal): a app pede ao cidadão para escolher. **400** → `lat`/`lon` em falta ou fora dos limites. **503** → servidor sem os limites.
- No cliente: `Apis.geo.getFreguesia(lat, lon): AppResult<FreguesiaDto>`.
- Código: `server/.../geo/LocalizadorFreguesias.kt`, `server/.../routes/GeoRoutes.kt`, `core/.../api/GeoDtos.kt`.

---

## Comandos Gradle úteis

- **Desktop (hot reload):** `./gradlew :app:desktopApp:hotRun --auto`
- **Testes por módulo:**
  - Android: `./gradlew :app:shared:testAndroidHostTest`
  - Desktop: `./gradlew :app:shared:jvmTest`
  - Server: `./gradlew :server:test`
