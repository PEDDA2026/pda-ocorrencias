# PEDDA-64 — Ecrã de Criar Conta (Android)

Documentação consolidada de tudo o que foi criado e modificado na branch `PEDDA-64-ecra-de-criar-conta`, seguindo [`docs/CONVENCOES.md`](./CONVENCOES.md) e os contratos de autenticação da [`PEDDA-22`](./PEDDA-22-README.md).

---

## 1. Resumo dos Objetivos

1. **Ecrã dedicado de registo de cidadão (separado do login):** formulário com **nome**, **email**, **password** e **confirmação da password**, com alternância de visibilidade nos campos de password.
2. **Navegação de apoio:** ligações funcionais para **"Entrar"** (regressar ao ecrã de login) e **"Continuar como visitante"** (ativar modo visitante no `AppViewModel`).
3. **Validação local por campo antes de enviar:** campos obrigatórios, limite de 100 caracteres no nome, formato válido de email (`@` e domínio, máx. 254 caracteres), password com mínimo de 8 caracteres e máximo de 72 bytes UTF-8, e confirmação igual à password.
4. **Registo e início imediato de sessão:** submissão via `AuthApi.register(name, email, password)` (`POST /contas`), conversão da resposta para `Session`, persistência em `SessionStore` no `Dispatchers.IO` e transição automática do `AppViewModel` de `DestinoApp.Login` para `DestinoApp.Publico`.
5. **Estados visuais e tratamento de erros:** bloqueio de inputs e botão com indicador durante o envio (`isSubmitting`), erros específicos por campo (`fieldErrors`) via `LabeledField`, e erros gerais do servidor/ligação (`generalError`, ex.: email duplicado `409`, sem ligação) via `MessageBanner`.

---

## 2. Ficheiros Criados

### 2.1. Apresentação Partilhada (`app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/presentation/contas/`)

| Ficheiro | Responsabilidade |
| :--- | :--- |
| `CreateAccountViewModel.kt` | Define `CreateAccountField`, `CreateAccountState(name, email, password, confirmPassword, fieldErrors, isSubmitting, generalError)` e `CreateAccountViewModel : ViewModelBase`.<br>• `updateField(field, value)`: atualiza o campo, limpa o erro do próprio campo (e o de confirmação quando a password muda) e limpa `generalError`.<br>• `createAccount()`: valida todos os campos localmente sem enviar pedido se houver erros, faz `trim()` ao nome e email, envia `AuthApi.register(...).toSessionResult()`, invoca `onAccountCreated(session)`, limpa as passwords em sucesso, impede envios concorrentes (`isSubmitting`) e trata erros de rede, HTTP do servidor e persistência da sessão. |

### 2.2. Testes

| Ficheiro | Tipo | Cobertura |
| :--- | :--- | :--- |
| `app/shared/src/commonTest/kotlin/ocorrencias/grupo2/pda/estga/presentation/contas/CreateAccountViewModelTest.kt` | Unitário (`commonTest`) | 11 testes cobrindo campos vazios, email inválido, passwords diferentes, password curta (`< 8`) e acima de 72 bytes, nome acima de 100 caracteres, limpeza de erros ao editar, registo com sucesso (`trim` + entrega de `Session` + limpeza de passwords), erro do servidor (`409` email duplicado), falta de ligação (`NoConnection`), erro ao guardar sessão (`IllegalStateException`) e bloqueio de submissões duplicadas em curso. |

---

## 3. Ficheiros Modificados

| Ficheiro | Alterações efetuadas |
| :--- | :--- |
| `app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/presentation/contas/AccountValidation.kt` | Adicionados validadores granulares por campo (`validateName`, `validateEmail`, `validateNewPassword`, `validatePasswordConfirmation`) partilhando as constantes existentes (`MAX_NAME_LENGTH`, `MAX_EMAIL_LENGTH`, `MIN_PASSWORD_LENGTH`, `MAX_PASSWORD_BYTES`, `EMAIL_REGEX`) sem quebrar os validadores já usados em `ContaPropriaViewModel` e `ProfileViewModel`. |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/CreateAccountViewModel.kt` | Substituído o protótipo antigo em `androidMain` pela factory `createCreateAccountViewModel(auth, sessionStore)` que instancia o `CreateAccountViewModel` partilhado e guarda a sessão em `SessionStore` no `Dispatchers.IO` (mesmo padrão de `createLoginViewModel`). |
| `app/shared/src/androidMain/kotlin/ocorrencias/grupo2/pda/estga/screens/CreateAccount.kt` | Refatorado `CreateAccountScreen(viewModel, onNavigateToLogin, onContinueAsGuest)` para consumir o novo `CreateAccountViewModel` partilhado, usar 4 `LabeledField` com erros por campo e toggles de visibilidade de password, exibir `generalError` em `MessageBanner`, mostrar estado de envio no botão e ligar corretamente **"Entrar"** e **"Continuar como visitante"**. |
| `app/androidApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/AppAndroid.kt` | Atualizada a rota `"createAccount"` em `NavegacaoLogin` para usar `createCreateAccountViewModel(vm.apis.auth, vm.apis.client.sessionStore)` e ligar `onContinueAsGuest = vm::continuarComoVisitante`, removendo o antigo `onAccountCreated = { navController.popBackStack() }` para permitir a transição automática para `DestinoApp.Publico` assim que a sessão é guardada. |

---

## 4. Verificação

### 4.1. Testes Automatizados e Build
Comandos executados:
```bash
./gradlew :app:shared:jvmTest
./gradlew :app:androidApp:assembleDebug
```
Resultados:
- `:app:shared:jvmTest`: **58 passed, 0 skipped, 0 failed** (incluindo os 11 testes de `CreateAccountViewModelTest`).
- `:app:androidApp:assembleDebug`: **sucesso**.

### 4.2. Verificação Manual (Definition of Done)
Validado manualmente na app Android contra o servidor local e base de dados PostgreSQL:
- Validações locais por campo bloqueiam o envio sem chamadas à API (campos vazios, email inválido, password curta, confirmação diferente).
- Email já registado apresenta o erro devolvido pelo servidor no formulário.
- Registo de novo cidadão cria o utilizador na tabela `users` com role `CIDADAO`, guarda a sessão localmente e entra autenticado imediatamente na área pública.
- Ligações **"Entrar"** e **"Continuar como visitante"** funcionam conforme esperado.
