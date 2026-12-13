o# Documentação de Views e Arquitetura - PDA Ocorrências

Este documento descreve o funcionamento das implementações de interface gráfica (Views), componentes reutilizáveis, o que já se encontra concluído e o que está planeado para desenvolvimentos futuros.

---

## 1. Arquitetura e Padrões de Programação (POO)

O projeto segue rigorosamente os princípios de **Orientação a Objetos (POO)**, **SOLID** e **Clean Architecture** em Kotlin Multiplatform (`:app:shared`):
- **ViewModels Reativos**: Cada ecrã possui um `ViewModel` dedicado que extende `ViewModel` e expõe um `StateFlow<UiState>` imutável. As atualizações de estado ocorrem de forma atômica (`.update { it.copy(...) }`).
- **Padrão Repositório**: Interfaces como `IncidentRepository` e `StateRepository` desacoplam a camada de apresentação da origem dos dados (Base de Dados / API vs Mocks).
- **Componentes Modulares (*Stateless*)**: Blocos visuais genéricos (ex: `IncidentCard`, `CategorySelector`, `RemoteImage`, `AppBottomBar`, `ReportIncidentFab`) recebem dados e lambdas de callback por parâmetro, garantindo alta coesão e testabilidade.

---

## 2. O que está feito (Implementado)

### A. Autenticação e Conta
- [x] **Login** (`LoginScreen` + `LoginViewModel`): Autenticação de utilizadores.
- [x] **Criar Conta** (`CreateAccountScreen` + `CreateAccountViewModel`): Registo de novos utilizadores.

### B. Módulo de Cidadão (Feed e Mapa)
- [x] **Feed de Ocorrências** (`IncidentsFeedScreen`): Listagem de ocorrências, barra de pesquisa, filtros e barra de navegação inferior (`AppBottomBar`).
- [x] **Mapa de Ocorrências** (`IncidentsMapScreen` + `IncidentsMapViewModel`):
  - Integração com a `TilesApi` (projeção Web Mercator exata).
  - Grelha $10 \times 10$ de tiles para cobertura total de ecrãs de alta resolução.
  - Arrastamento fluido (*Drag Panning*) estilo imagem e Zoom focado no centro ou via duplo clique (*Double Tap*).
  - Geolocalização GPS atual do dispositivo Android e botão de foco rápido (📍).

### C. Reportar Ocorrência
- [x] **Ecrã de Reporte** (`ReportIncidentScreen` + `ReportIncidentViewModel`):
  - Scroll vertical em todo o ecrã.
  - Campos de Título e Descrição.
  - Seleção múltipla de categorias pré-carregadas da base de dados (`CategorySelector`).
  - Permissões e acesso nativo à **Câmara** e **Galeria** para anexar até 6 fotos.
  - Carrossel horizontal com suporte a *swipe / scroll horizontal* para pré-visualização das fotos.

### D. Módulo de Alertas e Configuração de Áreas
- [x] **Ecrã de Alertas** (`AlertsScreen` + `AlertsViewModel`): Placeholders para *"Altertas Ocorrências"* e *"Respostas às suas ocorrências"*, com botão de engrenagem para configuração.
- [x] **Configuração de Áreas** (`ConfiguredAreasScreen` e `AddAreaScreen`): Gestão, adição e remoção de áreas de alerta geográficas (Distrito, Concelho, Freguesia).

### E. Módulo de Perfil e Gestão de Conta
- [x] **Perfil** (`PerfilScreen` + `PerfilViewModel`): Dados do utilizador (Nome, Email), botões de Trocar password, Logout (redireciona para o login) e Apagar conta.
- [x] **Trocar Password** (`ChangePasswordScreen`): Campos seguros para password atual, nova password e confirmação.
- [x] **Apagar Conta** (`DeleteAccountScreen`): Ecrã de confirmação de eliminação irreversível de conta.

### F. Módulo "As minhas ocorrências" e Detalhes
- [x] **As minhas ocorrências** (`AsMinhasScreen` + `AsMinhasViewModel`): Listagem das ocorrências submetidas pelo utilizador com cartões `IncidentCard` e FAB de reportar.
- [x] **Detalhe da Ocorrência** (`IncidentDetailScreen` + `IncidentDetailViewModel`):
  - Badge de estado *"REPORTADA"* e botão *"Respostas"*.
  - Carrossel horizontal de até 6 fotos default (`PhotosApi.DEFAULT_REF`).
  - Informações completas (categoria, descrição, local, autor, encaminhamento, validações, voto e distância).
  - Botões *"Invalidar"* e *"Validar"*.
- [x] **Respostas à Ocorrência** (`IncidentResponseScreen` + `IncidentResponseViewModel`): Visualização da resposta da entidade técnica com nome do técnico, entidade, texto e fotos.

### G. Portal do Técnico (`ocorrencias.grupo2.pda.estga.technician`)
- [x] **Tarefas do Técnico** (`TechTasksScreen` + `TechnicianViewModel`): Listagem de tarefas divididas em *"Por resolver"* e *"Concluídas"*, com barra inferior do técnico.
- [x] **Mapa do Técnico** (`TechMapScreen`): Vista cartográfica para técnicos.
- [x] **Detalhe e Resposta do Técnico** (`TechIncidentDetailScreen` e `TechResponseScreen`): Ecrãs isolados em package dedicado para gestão de estados de ocorrência e submissão de respostas técnicas.

---

## 3. O que falta fazer (Futuro / Próximos Passos)

- [ ] **Integração Real com Repositórios de Produção**: Substituir implementações `Fake` restantes por chamadas reais aos endpoints do servidor Ktor e base de dados PostgreSQL para submissão de ocorrências, votos, validações e respostas.
- [ ] **Testes Unitários e de Integração**: Expandir a cobertura de testes em `commonTest`, `androidHostTest` e `jvmTest` para todos os ViewModels e Repositórios.
- [ ] **Expansão Desktop**: Otimizar e ligar os novos ecrãs na aplicação Desktop (`:app:desktopApp`) onde aplicável.
