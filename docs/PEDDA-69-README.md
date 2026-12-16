# PEDDA-69 — Editar a Própria Conta (Desktop)

Documentação consolidada de tudo o que foi criado e modificado na branch `PEDDA-69-editar-a-propria-conta-desktop`, seguindo [`docs/CONVENCOES.md`](./CONVENCOES.md) e os contratos da [`PEDDA-22`](./PEDDA-22-README.md).

---

## 1. Resumo dos Objetivos

1. **Edição unificada para ambos os papéis Desktop (`GESTOR_ENTIDADE` e `GESTOR_PLATAFORMA`):** acesso pelo ícone de conta no topo para abrir o painel *"Editar Conta"* no lugar da secção ativa, regressando à secção anterior ao cancelar.
2. **Alteração de nome, email e password (decisão T / PEDDA-73):** atualização de perfil via `PATCH /contas/eu` e, quando preenchidos os campos de password, alteração via `PUT /contas/eu/password` exigindo **password atual**, **nova password** (mín. 8 caracteres, máx. 72 bytes) e **confirmação**.
3. **Validação local e erros do servidor no formulário:** confirmação diferente, campos inválidos ou falta de password atual são bloqueados no cliente sem enviar pedidos; erros do servidor (`409` email em uso, `403` password atual errada, sem ligação) são exibidos no formulário sem terminar a sessão.
4. **Sincronização de sessão:** ao guardar nome/email com sucesso, a `SessionStore` é atualizada preservando o token JWT e sem reiniciar a navegação Desktop.

---

## 2. Ficheiros Criados

### 2.1. Apresentação Partilhada (`app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/presentation/contas/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `ContaPropriaViewModel.kt` | Define `ContaPropriaCampo`, `ContaPropriaEstado(nome, email, passwordAtual, novaPassword, confirmacao, aGuardar, erro, sucesso)` e `ContaPropriaViewModel : ViewModelBase`.<br>• `alterar(campo, valor)`: atualiza o campo e limpa mensagens anteriores de erro/sucesso.<br>• `cancelar()`: restaura `nome`/`email` para o último estado guardado e limpa passwords/mensagens sem chamadas à API.<br>• `aplicar()`: valida localmente nome, email e regras de password (não envia pedidos se `novaPassword != confirmacao`), chama `AuthApi.updateProfile`, atualiza a `SessionStore`, e se houver nova password chama `AuthApi.changePassword`, limpando os campos de password no sucesso e protegendo contra submissões concorrentes (`aGuardar`). |

### 2.2. UI Desktop (`app/desktopApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/contas/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `ContaPropriaSeccao.kt` | Composable `@Composable fun ContaPropriaSeccao(vm, aoFechar)` que renderiza o painel *"Editar Conta"* reutilizando `LabeledField` e `MessageBanner` (erro e sucesso), com secção opcional de alteração de password (3 campos com alternância de visibilidade), indicador de carregamento em `aGuardar` e botões **Cancelar** / **Aplicar**. |

### 2.3. Testes

| Ficheiro | Tipo | Cobertura |
| :--- | :--- | :--- |
| `app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/presentation/contas/ContaPropriaViewModelTest.kt` | Unitário (`commonTest`) | Estado inicial, `cancelar()` sem chamadas à API, validações locais (nome vazio, email inválido, confirmação diferente, password curta, password atual em falta), atualização só de perfil, atualização de perfil + password, erro `409` sem chamar `changePassword`, erro `403` preservando perfil já sincronizado, falha de ligação e proteção contra cliques concorrentes (`aGuardar`). |
| `app/shared/src/jvmTest/kotlin/ocorrencias/grupo2/pda/estga/screens/ContaPropriaIntegrationTest.kt` | Integração HTTP (`jvmTest`) | Testes com `HttpServer` local + `ApiClient` + `AuthApi` + `InMemorySessionStore`: `PATCH /contas/eu` (`200`) + `PUT /contas/eu/password` (`204`) preservando o token na sessão; `403` de password atual errada e `409` de email repetido propagando a mensagem do servidor sem limpar a sessão. |

---

## 3. Ficheiros Modificados

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `app/shared/src/jvmMain/kotlin/ocorrencias/grupo2/pda/estga/navigation/DesktopNavigator.kt` | Adicionado registo de `previousScreen` (secção anterior ao perfil) e método `goBack()` para regressar à secção de origem ao fechar/cancelar *"Editar Conta"*. |
| `app/desktopApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/DesktopApp.kt` | Chave alterada de `key(vm, destino, session?.user)` para `key(vm, destino, session?.user?.id)` para evitar recriação do router e perda de estado quando o nome/email da sessão são atualizados; passados `apis` e `sessionStore` ao `DesktopRouter`. |
| `app/desktopApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/DesktopRouter.kt` | Substituídos os ecrãs mock de perfil em `DesktopScreen.ManagerProfile` e `DesktopScreen.AdminProfile` pela `ContaPropriaSeccao` ligada ao `ContaPropriaViewModel` (com limpeza em `DisposableEffect`), dentro de `DesktopManagerLayout` e `DesktopAdminLayout`, e fecho via `navigator.goBack()`. |

---

## 4. Verificação

### 4.1. Testes Automatizados
Comando executado:
```bash
./gradlew :app:shared:jvmTest :app:desktopApp:test :app:desktopApp:compileKotlin :app:androidApp:compileDebugKotlin --rerun-tasks
```
Resultados:
- `:app:shared:jvmTest`: **36 passed, 0 skipped, 0 failed**
- `:app:desktopApp:test`: **10 passed, 0 skipped, 0 failed**
- `:app:desktopApp:compileKotlin`: **sucesso**
- `:app:androidApp:compileDebugKotlin`: **sucesso**

### 4.2. Verificação Manual (Definition of Done)
Validado manualmente no Desktop contra o servidor local para **Gestor de Entidade** e **Gestor da Plataforma**:
- Alteração de nome, email e password (com password atual) seguida de logout e novo login com os novos dados.
- Erro visível no formulário para email já usado (`409`) e password atual errada (`403`).
- Confirmação diferente bloqueada localmente sem enviar pedido.
- Cancelar não altera dados e regressa à secção anterior.

### 4.3. Nota de Design (Figma)
O protótipo do Figma apresentava apenas um campo de password; conforme a decisão T (`PEDDA-73`), foram implementados os 3 campos (**password atual**, **nova password** e **confirmação**) alinhados com as regras do servidor (`PEDDA-22`).
