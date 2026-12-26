# PEDDA-52 — Localização e Permissões no Momento Certo

Documentação consolidada do que foi criado e modificado na tarefa `PEDDA-52-localizacao-e-permissoes-no-momento-certo`, seguindo [`docs/CONVENCOES.md`](./CONVENCOES.md) e evoluindo a base de localização já introduzida nos PRs #26 (`PEDDA-38`) e #28 (`PEDDA-48`).

---

## 1. Resumo dos Objetivos

1. **Permissões apenas no momento certo (RNF03):** a app nunca pede localização ao abrir; o pedido acontece só quando o utilizador aciona uma funcionalidade que precisa de posição (*Perto de mim*, filtro de raio, centrar mapa 📍, *Reportar* e *Validar/Invalidar*), continuando automaticamente a ação após concessão. Sem localização em segundo plano (`ACCESS_BACKGROUND_LOCATION` não é declarada).
2. **Posição atual vs. última conhecida (`LocationManager`, sem Google Play Services):**
   - `currentLocation(requirePrecise)`: liga o GPS via `LocationManagerCompat.getCurrentLocation(...)` com `CancellationSignal` e timeout de 10 s (tenta `GPS_PROVIDER` e, sem resposta, recorre a `NETWORK_PROVIDER`); usado em **reportar** e **validar/invalidar**.
   - `lastKnownLocation()`: usa `LocationManager.getLastKnownLocation(...)` sem ligar o GPS para poupar bateria; usado no filtro **"perto de mim"**, na distância inicial do feed/detalhe e ao **centrar o mapa** (📍).
3. **Compatibilidade com Android anterior ao 11:** migração de `LocationTracker` para `LocationManagerCompat` e `ContextCompat`, e redução de `android-minSdk` de `30` para `26` (suporta API 26–29).
4. **Localização aproximada vs. precisa:** `ACCESS_FINE_LOCATION` e `ACCESS_COARSE_LOCATION` são sempre pedidas juntas (obrigatório a partir do Android 12). Se for concedida **só aproximada**:
   - serve para *"perto de mim"*, filtro de raio, distância visual e centrar mapa;
   - **reportar** e **validar/invalidar** bloqueiam a ação e mostram `"É preciso localização precisa."`.
5. **Recusa permanente ("Abrir definições"):** quando `shouldShowRequestPermissionRationale` é falso após recusa, é apresentado um diálogo com botão **"Abrir definições"** (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`).
6. **Mensagens distintas por motivo de falha:**
   - **Sem permissão:** `"Sem permissão de localização."` (ou contextual por ação no feed/mapa).
   - **Só aproximada em ação precisa:** `"É preciso localização precisa."`
   - **Localização desligada (`!LocationManagerCompat.isLocationEnabled`):** `"Liga a localização."`
   - **Sem sinal / timeout:** `"Sem sinal de GPS, tenta ao ar livre."` (e `"Sem sinal de GPS."` no botão 📍 do mapa quando `lastKnownLocation()` está vazio).

---

## 2. Ficheiros Criados

### 2.1. Domínio / Resultado Partilhado (`app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/geo/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `LocationResult.kt` | Define o `sealed interface LocationResult` (`Success(coordinate, accuracyMeters)`, `PermissionDenied`, `PrecisePermissionRequired`, `LocationDisabled`, `NoSignal`) e `toErrorMessage()` com as constantes de mensagem partilhadas pelos ViewModels e ecrãs. |

### 2.2. Permissões Reutilizáveis Android (`app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/components/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `LocationPermissions.kt` | Centraliza o mecanismo reutilizável de permissões de localização:<br>• `LOCATION_PERMISSIONS`: `ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION`.<br>• `rememberRequestPermissions(permissions, onGranted, onDenied)`: wrapper sobre `rememberLauncherForActivityResult(RequestMultiplePermissions())`.<br>• `resolveLocationPermissionOutcome(...)`: função pura de decisão (concedida, precisa obrigatória, recusa temporária vs. permanente).<br>• `rememberLocationPermissionRequester(onDeniedMessage)` e `LocationPermissionRequester`: gate reutilizável com suporte a `requirePrecise`, continuação automática da ação pendente, diálogo de explicação (*rationale*) e diálogo **"Abrir definições"** (`Settings.ACTION_APPLICATION_DETAILS_SETTINGS`) em recusa permanente. |

### 2.3. Testes

| Ficheiro | Tipo | Cobertura |
| :--- | :--- | :--- |
| `app/shared/src/androidHostTest/kotlin/ocorrencias/grupo2/pda/estga/components/LocationPermissionsTest.kt` | Unitário (`androidHostTest`) | Cobre `resolveLocationPermissionOutcome` e `LocationPermissionRequester`: permissão precisa, só aproximada com `requirePrecise = false` vs. `true` (recusa temporária e permanente), recusa total temporária vs. permanente e execução imediata vs. pedido de upgrade para precisa. |

---

## 3. Ficheiros Modificados

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `gradle/libs.versions.toml` | `android-minSdk` alterado de `"30"` para `"26"` para permitir instalação e execução em dispositivos/emuladores Android < 11 (API 26–29). |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/incidents/LocationTracker.kt` | Adicionados `hasPrecisePermission()`, `isLocationEnabled()` e `lastKnownLocation()`; `currentLocation(requirePrecise)` migrado para `LocationManagerCompat.getCurrentLocation(...)`, `LocationManagerCompat.isLocationEnabled(...)`, `ContextCompat.getMainExecutor(context)`, `CancellationSignal` e `withTimeoutOrNull(10_000)` tentando `GPS_PROVIDER` com fallback para `NETWORK_PROVIDER`, devolvendo `LocationResult`. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/components/FeedFilterBar.kt` | Removido o antigo `LocationPermissionGate` / `rememberLocationPermissionGate` acoplado ao feed/mapa (substituído por `LocationPermissions.kt`). |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/presentation/incidents/FeedViewModel.kt` | Adicionado suporte a `lastKnownLocation: (suspend () -> LocationResult)?` para o carregamento inicial e filtro *"perto de mim"* sem ligar o GPS, expondo as mensagens distintas de `LocationResult` em `errorMessage`. |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/presentation/incidents/IncidentDetailViewModel.kt` | Adicionados `currentLocationResult`, `lastKnownLocationResult` e `showActionError(message)`; `refreshDistance(showErrorOnFailure)` usa `lastKnownLocationResult` para não ligar o GPS ao abrir o detalhe; validação/invalidação expõe as mensagens exatas de `LocationResult` em `actionErrorMessage`. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/ReportIncidentViewModel.kt` | `currentLocation` migrado para `suspend () -> LocationResult`, adicionado `showError(message)` e mapeamento direto das mensagens de erro de `LocationResult` no envio. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/ReportIncidentScreen.kt` | Substituído o launcher local por `rememberLocationPermissionRequester` com `requirePrecise = true`, bloqueando reporte sem localização precisa e oferecendo **"Abrir definições"** em recusa permanente. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/IncidentDetailScreen.kt` | Substituído o launcher local por `rememberLocationPermissionRequester`: `requirePrecise = true` em **Validar** e **Invalidar**, `requirePrecise = false` ao ativar distância visual (`refreshDistance(showErrorOnFailure = true)`). |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/IncidentsMapContent.kt` | Migrado para `rememberLocationPermissionRequester` (`requirePrecise = false`); botão 📍 usa `tracker.lastKnownLocation()` sem ligar o GPS e mostra `"Sem sinal de GPS."` se vazio ou a mensagem de `LocationResult` (ex.: `"Liga a localização."`). |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/IncidentsFeedScreen.kt` | Migrado de `rememberLocationPermissionGate` para `rememberLocationPermissionRequester` (`requirePrecise = false`). |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/technician/TechTasksScreen.kt` | Migrado de `rememberLocationPermissionGate` para `rememberLocationPermissionRequester` (`requirePrecise = false`). |
| `app/androidApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/RaizViewModel.kt` | Instância partilhada de `LocationTracker` ligada aos ViewModels: `lastKnownLocation` no feed e tarefas do técnico; `currentLocation(requirePrecise = true)` no reporte; `currentLocation(requirePrecise = true)` + `lastKnownLocation` no detalhe. |
| `app/shared/src/androidHostTest/kotlin/ocorrencias/grupo2/pda/estga/screens/ReportIncidentViewModelTest.kt` | Atualizado para `LocationResult` e adicionado teste para todos os motivos de falha e mensagens distintas. |
| `app/shared/src/androidHostTest/kotlin/ocorrencias/grupo2/pda/estga/photos/PhotoSelectionViewModelTest.kt` | Atualizado o construtor de `ReportIncidentViewModel` para devolver `LocationResult`. |
| `app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/presentation/incidents/IncidentDetailViewModelTest.kt` | Adicionado teste verificando que `loadDetail` usa `lastKnownLocationResult` (sem ligar GPS) e que `validateIncident()` e `refreshDistance(showErrorOnFailure = true)` apresentam as 4 mensagens distintas de `LocationResult`. |
| `app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/presentation/incidents/FeedViewModelTest.kt` | Adicionado teste verificando `lastKnownLocation` no filtro *"perto de mim"* e as mensagens distintas de `LocationResult`. |

---

## 4. Decisões Técnicas

- **Evolução incremental sobre `LocationTracker` (Opção A):** manteve-se a convenção inglesa e a estrutura existente em `app/shared/src/androidMain` (`LocationTracker.kt` + `LocationPermissions.kt`) com `LocationResult` em `commonMain`, evitando quebrar assinaturas legadas nos testes existentes enquanto todos os ecrãs em `:app:shared` partilham o mesmo mecanismo de permissões.
- **Botão 📍 do mapa sem ligar GPS:** utiliza `lastKnownLocation()`; se não existir última posição em cache devolve `"Sem sinal de GPS."` em vez de ativar o recetor GPS.

---

## 5. Verificação

### 5.1. Testes Automatizados, Build e Lint
Comandos executados:
```bash
./gradlew :app:androidApp:assembleDebug :app:androidApp:lintDebug :app:shared:jvmTest :app:shared:testAndroidHostTest
```
Resultados:
- `:app:androidApp:assembleDebug`: **sucesso**
- `:app:androidApp:lintDebug`: **sucesso** (compatibilidade verificada com `minSdk = 26`)
- `:app:shared:jvmTest`: **213 passed, 0 skipped, 0 failed**
- `:app:shared:testAndroidHostTest`: **204 passed, 0 skipped, 0 failed**

### 5.2. Checklist de Verificação Manual (Definition of Done)
Para validar em instalação limpa (emulador API 26–29 e Android 12+):
- [ ] Abrir a app não pede qualquer permissão de localização.
- [ ] Tocar em **Reportar**, **Validar**, **Perto de mim** ou 📍 pede permissão no momento e, ao aceitar, continua a ação automaticamente.
- [ ] Recusar mostra aviso sem bloquear a app; na recusa permanente aparece o diálogo com **"Abrir definições"** apontando para as definições da app.
- [ ] Concedendo apenas **localização aproximada** (Android 12+): *"Perto de mim"* e centrar mapa funcionam; **Reportar** e **Validar** mostram `"É preciso localização precisa."` e não continuam.
- [ ] Com a localização do dispositivo desligada: mostra `"Liga a localização."`.
- [ ] Sem sinal GPS: mostra `"Sem sinal de GPS, tenta ao ar livre."` (e `"Sem sinal de GPS."` no botão 📍 do mapa).
- [ ] Funciona em dispositivo ou emulador com **Android anterior ao 11 (API 26–29)**.
