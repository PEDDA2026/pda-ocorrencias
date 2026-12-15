# PEDDA-45 — Arranque, Navegação Raiz, Serviços e Componentes do Desktop

Documentação consolidada de tudo o que foi criado e modificado na branch `PEDDA-45-arranque-e-servicos-do-desktop`, seguindo [`docs/CONVENCOES.md`](./CONVENCOES.md) e a arquitetura orientada a objetos (`UiComponent` / `ValidatableComponent`).

---

## 1. Resumo dos Objetivos

1. **Arranque da janela e ciclo de vida (`main.kt`):** configuração da janela principal com tamanho mínimo (`1024 × 700`), criação única do `ApiClient`, `Apis`, `InMemorySessionStore`, `DesktopViewModel` e `DesktopServices`, e limpeza segura de recursos ao fechar (`vm.limpar()` + `client.close()`).
2. **Navegação raiz e autenticação real (`DesktopApp.kt` + `DesktopLoginScreen` / `DesktopLoginViewModel`):** alternância entre ecrã de login, painel de **Gestor de Entidade** (`GESTOR_ENTIDADE`) e painel de **Gestor da Plataforma** (`GESTOR_PLATAFORMA`), recusando contas de `CIDADAO` e `TECNICO`.
3. **Serviços específicos do Desktop (`DesktopServices.kt` e `DesktopImageCompressor.kt`):** resolução do URL único do servidor (partilhado com `TilesApi`), abertura de links no navegador (`Desktop.browse` + fallback `xdg-open`), seleção nativa de fotos com validação e corte ao limite restante (máx. 6), e compressão via `ImageIO` (`≤ 1600 px`, JPEG `~80 %`, `≤ 5 MB`).
4. **Componentes reutilizáveis Desktop em POO (`TopBar.kt` e `Selector.kt`):** barra de topo com conta/logout e seletor genérico `Selector<T>`, ambos com `@Preview`s.
5. **Testes unitários:** cobertura para compressão de imagens, serviços Desktop e fluxo de autenticação/papéis no Desktop.

---

## 2. Ficheiros Criados

### 2.1. Raiz da App Desktop (`app/desktopApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `DesktopApp.kt` | Composable raiz `DesktopApp(vm, services)` que observa `vm.destino`, `vm.erro` e a sessão ativa (`sessionStore.session`). Alterna entre `DesktopLoginScreen`, `EntityPanel` (`DestinoDesktop.Entidade`) e `PlatformManagerPanel` (`DestinoDesktop.Gestor`), disponibiliza o diálogo *"A minha conta"* (`ProfileDialog`) e liga o botão *"Sair"* a `vm.terminarSessao()`. |

### 2.2. Serviços Desktop (`app/desktopApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/services/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `DesktopServices.kt` | Serviços da plataforma Desktop:<br>• `serverUrl` / `resolveServerUrl()`: resolve `PDA_SERVIDOR_URL` → `PDA_SERVIDOR_URL_DESKTOP` → `defaultServerBaseUrl` (mesmo endereço usado pelas APIs e por `TilesApi`).<br>• `openLink(url)`: valida `http`/`https` e abre no navegador via `Desktop.getDesktop().browse(URI)` com fallback `xdg-open` no Linux.<br>• `choosePhotos(max, parent)` + `remainingPhotoSlots(currentCount)`: usa `FileDialog` (`isMultipleMode = true`, filtro Windows `*.jpg;*.jpeg;*.png;*.webp` e `FilenameFilter` Linux/macOS), valida extensão + *magic bytes*, comprime para `LocalPhoto` e corta a lista ao máximo restante (base 6). |
| `DesktopImageCompressor.kt` | Validação e compressão de imagens com `ImageIO`:<br>• Valida extensões suportadas (`jpg`, `jpeg`, `png`, `webp`) e *magic bytes* (`SupportedImageFormat`).<br>• Redimensiona mantendo proporção para lado maior `≤ 1600 px` sem ampliar imagens menores.<br>• Converte para `TYPE_INT_RGB` (fundo branco, evitando falhas em PNG com transparência) e codifica em JPEG a `~80 %`, ajustando qualidade se necessário para respeitar o limite de `5 MB` do servidor. |

### 2.3. Componentes Desktop em POO (`app/desktopApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/components/`)

| Ficheiro | Classe POO | Classe Base | Responsabilidade |
| :--- | :--- | :--- | :--- |
| `TopBar.kt` | `TopBarComponent` + `TopBar(...)` | `UiComponent` | Barra superior com título da app, papel formatado (`Gestor de Entidade` / `Gestor da Plataforma`), botão da conta própria (`onProfileClick`) e botão de saída (`onLogoutClick`), com 3 `@Preview`s. |
| `Selector.kt` | `SelectorComponent<T>` + `Selector<T>(...)` | `ValidatableComponent` | Dropdown genérico (`items`, `selected`, `label: (T) -> String`, `onSelect: (T) -> Unit`) com título opcional, placeholder, estado vazio, validação de erro e 3 `@Preview`s (`Empty`, `Normal`, `Error`). |

### 2.4. Testes Unitários

| Ficheiro | O que testa |
| :--- | :--- |
| `app/desktopApp/src/test/kotlin/ocorrencias/grupo2/pda/estga/services/DesktopImageCompressorTest.kt` | Redimensionamento para lado maior `≤ 1600 px` (paisagem e retrato mantendo proporção), preservação de dimensões em imagens pequenas, conversão de PNG com transparência para JPEG, rejeição de ficheiros vazios/inválidos e validação de extensões. |
| `app/desktopApp/src/test/kotlin/ocorrencias/grupo2/pda/estga/services/DesktopServicesTest.kt` | Bloqueio quando `max <= 0`, corte ao máximo restante e filtragem de ficheiros inválidos/disfarçados em `choosePhotos`, cálculo de `remainingPhotoSlots`, prioridade de `resolveServerUrl` e validação de URLs em `openLink`. |
| `app/shared/src/jvmTest/kotlin/ocorrencias/grupo2/pda/estga/screens/DesktopLoginViewModelTest.kt` | Validação de campos vazios, recusa de contas `CIDADAO` sem bloquear o formulário, e login bem-sucedido de `GESTOR_ENTIDADE` e `GESTOR_PLATAFORMA` com limpeza de sessão no logout (usando `HttpServer` local). |

---

## 3. Ficheiros Modificados

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `app/desktopApp/build.gradle.kts` | Adicionadas dependências `compose.material3` e `compose.materialIconsExtended` ao módulo `desktopApp`, e `kotlin-test` + `kotlinx-coroutinesTest` para habilitar `:app:desktopApp:test`. |
| `app/desktopApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/main.kt` | Substituído o arranque estático de `DesktopLoginScreen()` pelo bootstrap completo: `DesktopServices`, `InMemorySessionStore`, `ApiClient(baseUrl = services.serverUrl, ...)`, `Apis`, `DesktopViewModel`, título `"Ocorrências"`, tamanho mínimo `1024 × 700`, `AppTheme { DesktopApp(vm, services) }` e limpeza (`vm.limpar()`, `client.close()`, `exitApplication()`) no fecho da janela. |
| `app/shared/src/jvmMain/kotlin/ocorrencias/grupo2/pda/estga/screens/DesktopLoginViewModel.kt` | Refatorizado de stub para estender `ViewModelBase` com `DesktopLoginState` (`email`, `password`, `isLoading`, `errorMessage`), executando `auth.login(email, password)` (`POST /contas/sessao`) e guardando a `Session` na `SessionStore`. |
| `app/shared/src/jvmMain/kotlin/ocorrencias/grupo2/pda/estga/screens/DesktopLoginScreen.kt` | Ligado ao `DesktopLoginViewModel` real, reutilizando os componentes partilhados `LabeledField` e `MessageBanner`, apresentando indicador de carregamento, erros da API e erros externos do `DesktopViewModel` (recusa de papéis Android). |

---

## 4. Verificação

### 4.1. Testes Automatizados (verificados após merge com `main`)
Comando executado:
```bash
./gradlew :app:desktopApp:test :app:desktopApp:compileKotlin :app:shared:jvmTest --rerun-tasks
```
Resultados:
- `:app:desktopApp:compileKotlin`: **sucesso**
- `:app:desktopApp:test`: **10 passed, 0 skipped, 0 failed**
- `:app:shared:jvmTest`: **20 passed, 0 skipped, 0 failed**

### 4.2. Guia Rápido de Verificação Manual
Com a VPN da UA ligada e os dados demo carregados (`./pda reset` se necessário):
1. Arrancar o servidor: `./pda server`
2. Arrancar a app Desktop: `./pda desktop`
3. Testar as contas demo de `sql/test/090_seeds.sql` (password: `pda12345`):
   - `gestor@pda.pt` (`GESTOR_PLATAFORMA`) → entra no **Painel de Gestor da Plataforma**.
   - `entidade1@pda.pt` (`GESTOR_ENTIDADE`) → entra no **Painel de Gestor de Entidade**.
   - `cidadao1@pda.pt` (`CIDADAO`) / `tecnico2@pda.pt` (`TECNICO`) → recusados com `"Esta conta usa a app Android"`.
   - Testar botão *"A minha conta"*, *"Sair"* e tamanho mínimo da janela (`1024 × 700`).
