# PEDDA-52 — Localização e Permissões no Momento Certo

Documentação consolidada do que foi criado e modificado na tarefa `PEDDA-52-localizacao-e-permissoes-no-momento-certo`, seguindo [`docs/CONVENCOES.md`](./CONVENCOES.md) e evoluindo a base de localização já introduzida nos PRs #26 (`PEDDA-38`) e #28 (`PEDDA-48`).

---

## 1. Resumo dos Objetivos

1. **Permissões apenas no momento certo (RNF03):** a app nunca pede localização ao abrir; o pedido acontece só quando o utilizador aciona uma funcionalidade que precisa de posição (*Perto de mim*, filtro de raio, centrar mapa 📍, *Reportar* e *Validar/Invalidar*), continuando automaticamente a ação após concessão — mesmo que o ecrã rode durante o pedido ou haja duplo toque rápido. Sem localização em segundo plano (`ACCESS_BACKGROUND_LOCATION` não é declarada).
2. **Posição atual vs. última conhecida (`LocationManager`, sem Google Play Services):**
   - `currentLocation(requirePrecise)`: liga o GPS via `LocationManagerCompat.getCurrentLocation(...)` com `CancellationSignal` e timeout de 10 s (tenta `GPS_PROVIDER` e, sem resposta, recorre a `NETWORK_PROVIDER`); usado em **reportar** e **validar/invalidar**.
   - `lastKnownLocation(maxAgeMs)`: lê `LocationManager.getLastKnownLocation(...)` ignorando posições com mais de 5 minutos e, quando não há posição recente em cache, pede uma única posição ao `NETWORK_PROVIDER` (sem nunca ligar o GPS); usado no filtro **"perto de mim"**, na distância inicial do feed/detalhe e ao **centrar o mapa** (📍).
3. **Compatibilidade com Android anterior ao 11:** migração de `LocationTracker` para `LocationManagerCompat` e `ContextCompat`, e redução de `android-minSdk` de `30` para `26` (suporta API 26–29).
4. **Localização aproximada vs. precisa:** `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION` são sempre pedidas juntas (obrigatório a partir do Android 12). Se for concedida **só aproximada**:
   - serve para *"perto de mim"*, filtro de raio, distância visual e centrar mapa;
   - **reportar** e **validar/invalidar** bloqueiam a ação e mostram `"É preciso localização precisa."`.
5. **Recusa permanente ("Abrir definições"):** quando há recusa permanente (comparando `shouldShowRequestPermissionRationale` antes e depois do pedido, mais histórico de recusa prévia, para não abrir "Abrir definições" se o utilizador apenas fechar o diálogo inicial sem escolher), é apresentado um diálogo com botão **"Abrir definições"** (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`).
6. **Mensagens distintas por motivo de falha:**
   - **Sem permissão:** `"Sem permissão de localização."` (ou contextual por ação no feed/mapa).
   - **Só aproximada em ação precisa:** `"É preciso localização precisa."`
   - **Localização desligada (`!LocationManagerCompat.isLocationEnabled`):** `"Liga a localização."`
   - **Sem sinal / timeout:** `"Sem sinal de GPS, tenta ao ar livre."` (e `"Sem sinal de GPS."` no botão 📍 do mapa quando não há última posição nem resposta da rede).

---

## 2. Ficheiros Criados

### 2.1. Domínio / Resultado Partilhado (`app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/geo/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `LocationResult.kt` | Define o `sealed interface LocationResult` (`Success(coordinate, accuracyMeters)`, `PermissionDenied`, `PrecisePermissionRequired`, `LocationDisabled`, `NoSignal`) e `toErrorMessage()` com as constantes de mensagem partilhadas pelos ViewModels e ecrãs. |

### 2.2. Permissões Reutilizáveis Android (`app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/components/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `LocationPermissions.kt` | Centraliza o mecanismo reutilizável de permissões de localização:<br>• `LOCATION_PERMISSIONS`: `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION`.<br>• `rememberRequestPermissions(permissions, onGranted, onDenied)`: wrapper sobre `rememberLauncherForActivityResult(RequestMultiplePermissions())`.<br>• `LocationPermissionCoordinator` + `SavedPendingLocationRequest`: máquina de estados pura com ação pendente guardada por chave em `rememberSaveable` (sobrevive à rotação durante o diálogo do sistema e de explicação), proteção contra duplos toques enquanto há um pedido ativo, e deteção de recusa permanente sem falsos positivos ao fechar o primeiro diálogo sem escolher.<br>• `rememberLocationPermissionRequester(...)`, `rememberSingleActionLocationRequester(...)` e `FeedLocationAction`: gates reutilizáveis com suporte a `requirePrecise`, continuação automática da ação, diálogo de explicação (*rationale*) e diálogo **"Abrir definições"** (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`). |

### 2.3. Testes

| Ficheiro | Tipo | Cobertura |
| :--- | :--- | :--- |
| `app/shared/src/androidHostTest/kotlin/ocorrencias/grupo2/pda/estga/components/LocationPermissionsTest.kt` | Unitário (`androidHostTest`) | Cobre decisões de permissão (precisa, só aproximada, recusa temporária vs. permanente), sobrevivência da ação pendente à rotação durante o diálogo do sistema e de explicação (P2), proteção contra duplo toque rápido (P3) e fecho do primeiro diálogo sem escolher sem falso "Abrir definições" (P5). |
| `app/shared/src/androidHostTest/kotlin/ocorrencias/grupo2/pda/estga/incidents/LocationTrackerTest.kt` | Unitário (`androidHostTest`) | Cobre `currentLocation` (fallback GPS → `NETWORK_PROVIDER`, falhas distintas) e `lastKnownLocation` (cache recente sem ligar providers, cache vazia ou expirada > 5 min a recorrer apenas a `NETWORK_PROVIDER` sem ligar GPS, e `NoSignal`). |

---

## 3. Ficheiros Modificados

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `gradle/libs.versions.toml` | `android-minSdk` alterado de `"30"` para `"26"` para permitir instalação e execução em dispositivos/emuladores Android < 11 (API 26–29). |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/incidents/LocationTracker.kt` | Adicionados `hasPrecisePermission()`, `lastKnownLocation(maxAgeMs)` (com limite de 5 min e fallback para `NETWORK_PROVIDER` sem ligar GPS) e `LocationBackend` interno testável; `currentLocation(requirePrecise)` migrado para `LocationManagerCompat.getCurrentLocation(...)`, `LocationManagerCompat.isLocationEnabled(...)`, `ContextCompat.getMainExecutor(context)`, `CancellationSignal` e `withTimeoutOrNull(10_000)` tentando `GPS_PROVIDER` com fallback para `NETWORK_PROVIDER`, devolvendo `LocationResult`. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/components/FeedFilterBar.kt` | Removido o antigo `LocationPermissionGate` / `rememberLocationPermissionGate` acoplado ao feed/mapa (substituído por `LocationPermissions.kt`). |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/presentation/incidents/FeedViewModel.kt` | Unificado para usar apenas `lastKnownLocation: suspend () -> LocationResult`; relê a última posição conhecida em cada ativação de *"perto de mim"* / raio (com fallback apenas para posições recentes ≤ 5 min) e expõe as mensagens distintas de `LocationResult`. |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/presentation/incidents/IncidentDetailViewModel.kt` | Unificado para `currentLocation: suspend () -> LocationResult` e `lastKnownLocation: suspend () -> LocationResult`; adicionado `showActionError(message)`; `refreshDistance(showErrorOnFailure)` usa `lastKnownLocation` para não ligar o GPS ao abrir o detalhe; validação/invalidação expõe as mensagens exatas de `LocationResult`. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/ReportIncidentViewModel.kt` | `currentLocation` migrado para `suspend () -> LocationResult`, adicionado `showError(message)` e mapeamento direto das mensagens de erro de `LocationResult` no envio. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/ReportIncidentScreen.kt` | Substituído o launcher local por `rememberSingleActionLocationRequester` com `requirePrecise = true` (sobrevive à rotação e bloqueia duplo toque), bloqueando reporte sem localização precisa e oferecendo **"Abrir definições"** em recusa permanente. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/IncidentDetailScreen.kt` | Substituído o launcher local por `rememberLocationPermissionRequester` com `DetailLocationAction` guardável: `requirePrecise = true` em **Validar** e **Invalidar**, `requirePrecise = false` ao ativar distância visual (`refreshDistance(showErrorOnFailure = true)`). |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/IncidentsMapContent.kt` | Migrado para `rememberLocationPermissionRequester` com `FeedLocationAction` (`requirePrecise = false`); botão 📍 chama `tracker.lastKnownLocation()` em corrotina (sem ligar GPS, com fallback para `NETWORK_PROVIDER` se cache vazia/expirada) e mostra `"Sem sinal de GPS."` ou a mensagem de `LocationResult`. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/IncidentsFeedScreen.kt` | Migrado para `rememberLocationPermissionRequester` com `FeedLocationAction` (`requirePrecise = false`). |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/technician/TechTasksScreen.kt` | Migrado para `rememberLocationPermissionRequester` com `FeedLocationAction` (`requirePrecise = false`). |
| `app/androidApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/RaizViewModel.kt` | Instância partilhada de `LocationTracker` ligada aos ViewModels: `lastKnownLocation` no feed e tarefas do técnico; `currentLocation(requirePrecise = true)` no reporte; `currentLocation(requirePrecise = true)` + `lastKnownLocation` no detalhe. |
| `app/shared/src/androidHostTest/kotlin/ocorrencias/grupo2/pda/estga/screens/ReportIncidentViewModelTest.kt` | Atualizado para `LocationResult` e adicionado teste para todos os motivos de falha e mensagens distintas. |
| `app/shared/src/androidHostTest/kotlin/ocorrencias/grupo2/pda/estga/photos/PhotoSelectionViewModelTest.kt` | Atualizado o construtor de `ReportIncidentViewModel` para devolver `LocationResult`. |
| `app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/presentation/incidents/IncidentDetailViewModelTest.kt` | Migrado para a assinatura unificada com `LocationResult` e adicionados testes de sucesso (distância via `lastKnownLocation`, validação via `currentLocation`) e de falhas distintas. |
| `app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/presentation/incidents/FeedViewModelTest.kt` | Migrado para a assinatura unificada com `LocationResult` e adicionados testes de releitura em *"perto de mim"* após mudar de local, expiração do fallback e falhas distintas. |
| `compose.yaml` *(ambiente dev)* | Adicionada a flag `,z` aos volumes read-only do servidor de tiles para compatibilidade com SELinux (Fedora); sem efeito em sistemas sem SELinux. |

---

## 4. Decisões Técnicas

- **Evolução incremental sobre `LocationTracker` (Opção A):** manteve-se a convenção inglesa e a estrutura existente em `app/shared/src/androidMain` (`LocationTracker.kt` + `LocationPermissions.kt`) com `LocationResult` em `commonMain`, unificando os ViewModels para um único caminho baseado em `LocationResult`.
- **Última conhecida sem beco sem saída nem posições obsoletas:** `lastKnownLocation()` ignora posições em cache com mais de 5 minutos e recorre a uma leitura única no `NETWORK_PROVIDER` quando não existe posição recente, mantendo o GPS desligado. No botão 📍 do mapa, se mesmo assim não houver posição, apresenta `"Sem sinal de GPS."`.
- **Sobrevivência à rotação e proteção contra duplo toque:** as ações pendentes são guardadas por chave serializável em `rememberSaveable` (em vez de lambdas em `remember`) e pedidos concorrentes são ignorados enquanto existe um pedido em curso.

---

## 5. Verificação

### 5.1. Testes Automatizados e Build
Comandos executados:
```bash
./gradlew :core:jvmTest :core:testAndroidHostTest :app:shared:jvmTest :app:shared:testAndroidHostTest :app:androidApp:testDebugUnitTest :app:androidApp:assembleDebug :app:desktopApp:compileKotlin
```
Nota sobre compatibilidade com API 26 (`minSdk = 26`): `:app:androidApp:lintDebug` apenas analisa `:app:androidApp` (não analisa o código principal de `:app:shared`); a compatibilidade em `:app:shared` foi garantida usando `LocationManagerCompat` / `ContextCompat` e confirmada na análise do bytecode do APK (nenhuma chamada a APIs acima da 26 no nosso código).

### 5.2. Checklist de Verificação Manual (Definition of Done)
Para validar em instalação limpa (emulador API 26–29 / Huawei P30 e Android 12+):
- [ ] Abrir a app não pede qualquer permissão de localização.
- [ ] Tocar em **Reportar**, **Validar**, **Perto de mim** ou 📍 pede permissão no momento e, ao aceitar, continua a ação automaticamente.
- [ ] Rodar o ecrã com o pedido de permissão (ou explicação) aberto e aceitar continua a ação normalmente.
- [ ] Duplo toque rápido em **Reportar** e aceitar envia normalmente, sem abrir **"Abrir definições"**.
- [ ] Recusar mostra aviso sem bloquear a app; recusar permanentemente apresenta **"Abrir definições"**; fechar o primeiro diálogo sem escolher não abre **"Abrir definições"**.
- [ ] Concedendo apenas **localização aproximada** (Android 12+): *"Perto de mim"* e centrar mapa funcionam; **Reportar** e **Validar** mostram `"É preciso localização precisa."` e não continuam.
- [ ] Com a localização do dispositivo desligada: mostra `"Liga a localização."`; ligando de novo e voltando a tocar em *"Perto de mim"* ou 📍 obtém posição via rede sem precisar de ligar o GPS.
- [ ] Mudar de sítio com a app aberta e tocar em *"Perto de mim"* usa a posição nova.
- [ ] Sem sinal GPS em reporte/validação: mostra `"Sem sinal de GPS, tenta ao ar livre."` em ~10 s.
- [ ] Funciona em dispositivo ou emulador com **Android anterior ao 11 (API 26–29)**.
