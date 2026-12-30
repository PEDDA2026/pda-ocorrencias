# PDA Ocorrências: usar o servidor já montado

Projeto Kotlin Multiplatform com app **Android**, app **Desktop (JVM)** e **Servidor (Ktor)**.

Neste modo só se correm as apps. O servidor, a base de dados e o mapa já estão a funcionar em **`https://pda.bsilvanet.com`**, por isso não é preciso VPN da UA, credenciais da BD nem Docker.

Para correr também o servidor no próprio PC, ver [README-LOCAL.md](./README-LOCAL.md).

---

## Arranque rápido

**Requisitos:** JDK 17+ e Android SDK (vem com o Android Studio), com `ANDROID_HOME` definido.

1. Confirma que o servidor responde: <https://pda.bsilvanet.com/saude> deve mostrar `"estado":"ok"`.
2. Cria um ficheiro `.env` na raiz do projeto, só com estas duas linhas:

```env
PDA_SERVIDOR_URL_ANDROID=https://pda.bsilvanet.com
PDA_SERVIDOR_URL_DESKTOP=https://pda.bsilvanet.com
```

3. Arranca as apps:

**Linux / macOS:**
```bash
./pda desktop    # app Desktop
./pda android    # instala e abre a app Android (telemóvel por cabo ou emulador)
```

**Windows (PowerShell):**
```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\pda.ps1 desktop
.\pda.ps1 android
```

> **Não corras o `./pda setup` neste modo.** Ele prepara o servidor local: pede as credenciais da BD da UA e gera o mapa (~20 min).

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

---

## Estrutura do projeto

* [`/app/shared`](./app/shared/src) — código e UI partilhados (Compose Multiplatform) entre Android e Desktop (`commonMain`, `androidMain`, `jvmMain`).
* [`/app/androidApp`](./app/androidApp) — aplicação Android.
* [`/app/desktopApp`](./app/desktopApp) — aplicação Desktop (JVM).
* [`/core`](./core/src) — modelos e código partilhado entre apps e servidor.
* [`/server`](./server/src/main/kotlin) — servidor Ktor, acesso à BD PostgreSQL e migrações Flyway.
* [`pda`](./pda) e [`pda.ps1`](./pda.ps1) — scripts CLI para **Linux/macOS** e **Windows (PowerShell)**.

---

## Comandos úteis neste modo

| Comando | O que faz |
|---|---|
| `./pda ajuda` | Lista todos os comandos. |
| `./pda desktop` | Arranca a app Desktop. |
| `./pda android` | Instala o APK e abre a app no emulador/telemóvel. |
| `./pda apk` | Compila o APK de debug e mostra o caminho do ficheiro, para instalar noutro telemóvel. |
| `./pda emulador [avd]` | Arranca o AVD indicado ou o primeiro emulador disponível. |
| `./pda gps <lat> <lon>` | Simula GPS no emulador. |

Em Windows, substitui `./pda` por `.\pda.ps1`.

No emulador, a posição GPS define-se com `./pda gps <lat> <lon>`:

```bash
./pda gps 40.6305 -8.6575    # campus de Santiago, Aveiro
./pda gps 40.5744 -8.4436    # ESTGA, Águeda
```

Os comandos `server`, `setup`, `db-*`, `reset*`, `mapa*`, `tiles` e `limites` são do servidor local e não se usam aqui.

---

## Bom saber

- **Os dados são partilhados** por todos os que usam este servidor.
- **O login e o registo têm limite de tentativas:** cerca de 10 por minuto, 5 seguidas no máximo.
- **O endereço fica gravado na app ao compilar.** Depois de mudar o `.env`, corre outra vez `./pda desktop` ou `./pda android`.
- **O primeiro mapa na app Desktop pode demorar uns 10 segundos** a aparecer.

## Se alguma coisa falhar

| Problema | O que fazer |
|---|---|
| O `/saude` não abre | o servidor está em baixo ou não está acessível a partir da tua rede: contacta o grupo |
| A app não liga, mas o `/saude` abre | confirma o `.env` e compila outra vez; vê se o `local.properties` tem uma linha `pda.servidor`, que tem prioridade no Android |
| `429` ou login recusado várias vezes | espera um minuto |
| Android SDK não encontrado | define `ANDROID_HOME` (ex.: `~/Android/Sdk`) |
| Sem notificações | aceita a permissão de notificações na app |
