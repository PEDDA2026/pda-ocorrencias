# PEDDA-42 — Componentes Reutilizáveis e Sistema de Fotos

Documentação consolidada de todas as alterações realizadas na branch `PEDDA-42-componentes-reutilizaveis`.

---

## 1. Resumo dos Objetivos

1. **Alinhamento de base de dados e estados:** correção de sobreposição de cores de estados, normalização dos nomes dos estados em português legível (`TÉCNICO ATRIBUÍDO`, `EM ANÁLISE`) via migração Flyway `V7`, e atualização dos seeds/repositório.
2. **Componentes UI reutilizáveis em POO:** criação de uma hierarquia orientada a objetos (`UiComponent`, `ValidatableComponent`, `EmptyStateComponent`) em `app/shared/src/commonMain`, seguindo [`docs/CONVENCOES.md`](./CONVENCOES.md), mantendo os ecrãs Mobile (`androidMain`) e Desktop (`jvmMain`) independentes mas a partilhar componentes base.
3. **Atualização dos componentes específicos de Android:** refatorização dos componentes existentes em `app/shared/src/androidMain` para seguirem o mesmo padrão POO, com textos configuráveis e `@Preview`s.
4. **Infraestrutura completa de fotos (Servidor + Cliente):** armazenamento local no servidor com fallback automático para imagem default, endpoints REST em Ktor, cliente `PhotosApi` e componentes Compose (`RemoteImage`, `PhotoCarousel` e integração em `ResponsesBlock`) sem dependências externas de imagens.

---

## 2. Base de Dados e Dados de Referência

- **`server/src/main/resources/bd/migration/V6__dados_referencia.sql`**: ajuste de cor nos dados de referência para evitar sobreposição visual entre estados.
- **`server/src/main/resources/bd/migration/V7__update_state_names.sql`**: atualização segura dos nomes na tabela `state` mantendo IDs, chaves estrangeiras e cores:
  - `TECNICO_ATRIBUIDO` → `TÉCNICO ATRIBUÍDO`
  - `EM_ANALISE` → `EM ANÁLISE`
- **`sql/test/090_seeds.sql`**, **`sql/README.md`** e **`app/shared/src/androidMain/.../incidents/IncidentRepository.kt`**: alinhados com os novos nomes dos estados.

---

## 3. Arquitetura POO e Utilitários Partilhados

### 3.1. Classes Base de UI (`UiComponent.kt`)
Localização: `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/components/UiComponent.kt`

- **`UiComponent`** *(interface)*: contrato base com `@Composable fun Render(modifier: Modifier = Modifier)`.
- **`ValidatableComponent`** *(abstract class)*: adiciona suporte a `error: String?`, propriedade `hasError` e método auxiliar `RenderError()`.
- **`EmptyStateComponent`** *(abstract class, Template Method)*: estende `ValidatableComponent` e gere o ciclo `isEmpty()` → `RenderEmpty()` / `RenderContent()` + `RenderError()`.

### 3.2. Formatação de Tempo e Modelos (`commonMain`)
- **`common/RelativeTime.kt`**:
  - Interface `TimeFormatter` e classe `RelativeTimeFormatter` (`"agora"`, `"há X min"`, `"há X h"`, `"há 1 dia"`, `"há X dias"`).
  - Funções auxiliares `relativeTime(...)` e `relativeTimeFromMinutes(...)`.
- **`incidents/IncidentStateUi.kt`** e **`incidents/IncidentFeedItem.kt`**: movidos de `androidMain` para `commonMain` para poderem ser partilhados por Mobile e Desktop.

---

## 4. Componentes UI Reutilizáveis

Todos os componentes em `commonMain` e `androidMain` disponibilizam:
- **Classe OOP** (`*Component`) para composição orientada a objetos;
- **Função `@Composable`** de conveniência com o mesmo nome sem o sufixo `Component`;
- **Textos configuráveis por omissão** no construtor (permitindo customizar mensagens entre Mobile e Desktop sem hardcodes rígidos);
- **3 `@Preview`s** por ficheiro cobrindo os estados *Vazio / Empty*, *Normal* e *Erro / Desativado*.

### 4.1. Componentes Partilhados (`app/shared/src/commonMain/.../components/`)

| Ficheiro | Classe POO | Classe Base | Descrição |
| :--- | :--- | :--- | :--- |
| `UiComponent.kt` | `UiComponent`, `ValidatableComponent`, `EmptyStateComponent` | — | Contratos base da arquitetura de UI. |
| `StateBadge.kt` | `StateBadgeComponent` | `UiComponent` | Badge visual para `IncidentStateUi` com fallback `emptyLabel`. |
| `IncidentCard.kt` | `IncidentCardComponent` | `UiComponent` | Cartão de ocorrência com `StateBadgeComponent`, badge `Novo`, categoria e título configuráveis. |
| `LabeledField.kt` | `LabeledFieldComponent` | `ValidatableComponent` | Campo de texto com rótulo, placeholder, estado `readOnly`/`enabled` e validação de erro. |
| `MessageBanner.kt` | `MessageBannerComponent` | `UiComponent` | Banner de feedback com `MessageType.ERROR` e `MessageType.SUCCESS`. |
| `CategorySelector.kt` | `CategorySelectorComponent` | `EmptyStateComponent` | Seletor múltiplo de categorias com estado vazio e erro de validação. |
| `LocalPhotosPreview.kt` | `LocalPhotosPreviewComponent` | `EmptyStateComponent` | Pré-visualização horizontal de fotos locais (`LocalPhoto`) com remoção e descodificação via `decodeToImageBitmap()`. |
| `RemoteImage.kt` | `RemoteImageComponent` | `UiComponent` | Carrega imagem remota via `PhotoSource`/`PhotosApi` (`Empty`, `Loading`, `Loaded`, `Error`). |
| `PhotoCarousel.kt` | `PhotoCarouselComponent` | `EmptyStateComponent` | Carrossel `LazyRow` de `RemoteImageComponent` com indicador `i/total`. |
| `ResponsesBlock.kt` | `ResponsesBlockComponent` | `ValidatableComponent` | Lista de respostas (`ResponseItem`), tempo relativo via `TimeFormatter` e carrossel de fotos integrado (`PhotoCarouselComponent`) quando `api != null`. |

### 4.2. Componentes Android Atualizados (`app/shared/src/androidMain/.../components/`)

| Ficheiro | Classe POO | Classe Base | Descrição |
| :--- | :--- | :--- | :--- |
| `AppBottomBar.kt` | `AppBottomBarComponent` | `UiComponent` | Barra de navegação inferior configurável (`tabs: List<MainNavTab>`). |
| `FilterChipButton.kt` | `FilterChipButtonComponent` | `UiComponent` | Chip de filtro com estados normal, selecionado, erro e `emptyLabel`. |
| `ReportIncidentFab.kt` | `ReportIncidentFabComponent` | `UiComponent` | Botão flutuante de criação de ocorrência com suporte a `enabled` e textos configuráveis. |

---

## 5. Sistema de Fotos (Servidor + Cliente)

### 5.1. Pastas, Git e Configuração
- **`server/src/main/resources/photos/default/default.jpeg`**: imagem default servida quando uma foto não existe, a referência é inválida ou vem vazia.
- **`server/src/main/resources/photos/users/.gitkeep`**: garante que o diretório `photos/users/` é versionado no Git.
- **`.gitignore`**: ignora os ficheiros enviados pelos utilizadores dentro de `server/src/main/resources/photos/users/*`, mantendo apenas `.gitkeep`.
- **`.env.exemplo`**: documentada a variável opcional `# PDA_FOTOS_DIR=server/src/main/resources/photos/users`.
- **`server/build.gradle.kts`**: configurado `tasks.processResources { exclude("photos/users/**") }` para evitar empacotar imagens locais de teste dentro do JAR do servidor.

### 5.2. Backend (`:server`)
- **`photos/PhotosStorage.kt`** (`PhotosStorage`, `LoadedPhoto`):
  - Lê o diretório a partir de `Configuracao.fotosDir` (`PDA_FOTOS_DIR`) ou usa `server/src/main/resources/photos/users` por omissão.
  - Valida formato real por *magic bytes* (**JPEG**, **PNG**, **WebP**) e tamanho máximo (**5 MB**), gerando nomes `UUID.<ext>`.
  - Proteção contra *path traversal* (`SAFE_FILENAME_REGEX` + normalização de caminho).
  - `loadOrDefault(ref)` devolve a foto pedida ou recorre automaticamente a `loadDefault()` (`photos/default/default.jpeg` do classpath).
- **`routes/PhotosRoutes.kt`** (`Route.photosRoutes(photosStorage)`):
  - `GET /photos/default` — devolve a imagem default com `Cache-Control: max-age=300`.
  - `GET /photos/{ref}` — devolve a foto correspondente (`Cache-Control: max-age=3600`) ou a imagem default (`Cache-Control: no-cache`) caso não exista.
- **`Application.kt`**: inicializa `PhotosStorage.fromConfig(config)` e regista `photosRoutes(photosStorage)` no módulo Ktor.

### 5.3. Cliente KMP (`:app:shared`)
- **`api/PhotosApi.kt`**:
  - Interface `PhotoSource` e classe `open class PhotosApi(client: ApiClient)` (exposta em `Apis.photos`).
  - `getPhoto(ref)` e `getDefaultPhoto()` fazem `GET photos/{ref}` (normalizando referências vazias para `photos/default` com encoding URL).
- **`components/RemoteImage.kt` & `components/PhotoCarousel.kt`**:
  - Sem bibliotecas externas de carregamento de imagens: descodificação direta de `ByteArray` com `ByteArray.decodeToImageBitmap()` do Compose.
  - Uso de `PhotoSource` nos construtores para permitir fakes em testes e `@Preview`s sem rede, mantendo os wrappers `@Composable` tipados com `PhotosApi`.
- **`components/ResponsesBlock.kt`**:
  - Aceita `api: PhotosApi? = null` (ou `PhotoSource?` em `ResponsesBlockComponent`) para renderizar automaticamente as fotos anexadas às respostas através do `PhotoCarouselComponent`.

---

## 6. Testes e Verificação

### Novos Ficheiros de Teste
- **`server/src/test/kotlin/ocorrencias/grupo2/pda/estga/photos/PhotosStorageAndRoutesTest.kt`**: testa `save`, `loadOrDefault`, `delete`, validação de formato/tamanho, prevenção de *path traversal* e respostas HTTP de `GET /photos/default` e `GET /photos/{ref}`.
- **`app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/common/RelativeTimeTest.kt`**: testa `RelativeTimeFormatter`, `relativeTime` e `relativeTimeFromMinutes`.
- **`app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/api/PhotosApiTest.kt`**: testa `PhotosApi.buildPhotoPath` (referência vazia/espaços, fallback `default` e encoding).

### Última Execução Verificada
Comandos executados após todas as alterações:
- `./gradlew :app:androidApp:compileDebugKotlin :app:desktopApp:compileKotlin` — **compilação com sucesso**.
- `./gradlew :core:jvmTest :server:test :app:shared:jvmTest :app:shared:testAndroidHostTest --rerun-tasks`:
  - `:server:test`: **16 passed, 0 skipped, 0 failed**
  - `:app:shared:jvmTest`: **10 passed, 0 skipped, 0 failed**
  - `:app:shared:testAndroidHostTest`: **10 passed, 0 skipped, 0 failed**
  - `:core:jvmTest`: **sucesso**
