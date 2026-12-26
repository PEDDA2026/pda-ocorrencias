# Documentação de Views e Arquitetura - PDA Ocorrências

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
- [x] **Ecrã de Alertas** (`AlertsScreen` + `AlertsViewModel`): Duas listas reais do servidor, *"Alertas de ocorrências"* (`INCIDENT_ALERT`) e *"Respostas às suas ocorrências"* (`INCIDENT_RESPONSE`), com local, título, tempo e ponto de por ler. Atualiza de 60 em 60 s enquanto o ecrã está à vista; tocar marca como lida e abre a ocorrência. Botão de engrenagem para configuração.
- [x] **Configuração de Áreas** (`ConfiguredAreasScreen` e `AddAreaScreen`, com um só `AlertAreasViewModel`): Gestão, adição e remoção de áreas de alerta geográficas (Distrito, Concelho, Freguesia) no servidor. As áreas seguidas aparecem agrupadas por concelho, com as freguesias a abrir; ao adicionar, "Todos os concelhos" e "Todas as freguesias" seguem o nível acima, e num concelho podem marcar-se uma ou várias freguesias (um pedido por freguesia).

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
  - Botão *"Editar"* para o autor, só em *"REPORTADA"*.
- [x] **Editar ocorrência** (`ReportIncidentScreen` + `ReportIncidentViewModel` em modo de edição): O mesmo formulário do reporte, preenchido com título, descrição e categorias; só envia o que mudou. A posição e as fotos não se editam.
- [x] **Respostas à Ocorrência** (`IncidentResponseScreen` + `IncidentDetailViewModel`): Todas as respostas da ocorrência, cada uma com autor, entidade, data, texto e fotos.

### G. Portal do Técnico (`ocorrencias.grupo2.pda.estga.technician`)
- [x] **Tarefas do Técnico** (`TechTasksScreen` + `FeedViewModel`): Tarefas atribuídas vindas do servidor, divididas em *"Por resolver"* e *"Concluídas"*, com pesquisa e filtros.
- [x] **Mapa do Técnico** (`TechMapScreen` + `FeedViewModel` e `IncidentsMapViewModel`): Tarefas no mapa, com os mesmos filtros da lista (`IncidentsMapContent`, partilhado com o cidadão).
- [x] **Detalhe e Resposta do Técnico** (`TechIncidentDetailScreen` + `TechnicianIncidentViewModel` e `TechResponseScreen` + `TechResponseViewModel`): Mudança de estado e respostas com fotos; sem rede a resposta fica na fila.

---

## 3. O que falta fazer (Futuro / Próximos Passos)

- [ ] **Integração Real com Repositórios de Produção**: Substituir implementações `Fake` restantes por chamadas reais aos endpoints do servidor Ktor e base de dados PostgreSQL para submissão de ocorrências, votos, validações e respostas.
- [ ] **Testes Unitários e de Integração**: Expandir a cobertura de testes em `commonTest`, `androidHostTest` e `jvmTest` para todos os ViewModels e Repositórios.
- [ ] **Expansão Desktop**: Otimizar e ligar os novos ecrãs na aplicação Desktop (`:app:desktopApp`) onde aplicável.

---

## 4. O que está feito em Desktop (`app/shared/src/jvmMain/kotlin/ocorrencias/grupo2/pda/estga`)

### A. Autenticação Desktop
- [x] **Login** (`DesktopLoginScreen` + `DesktopLoginViewModel`): Interface adaptada a ambiente desktop, que serve como ponto de entrada da plataforma.

### B. Gestor de Entidade (`/manager`)
- [x] **Arquitetura Base** (`DesktopManagerLayout`, `ManagerNavTab`): Layout global que expõe a *Top Bar* e *Side Bar* para todos os ecrãs de Gestor de Entidade.
- [x] **Mapa de Ocorrências** (`DesktopManagerMapScreen` + ViewModel): Sistema de tiles (Mapas Web Mercator) partilhado com o Android, disposto num painel duplo onde o lado esquerdo é interativo e o direito apresenta os detalhes em ecrã dividido.
- [x] **Ocorrências** (`DesktopManagerIncidentsScreen` + ViewModel): Listagem de ocorrências, painéis estatísticos (*Por Tratar*, *Em análise*) e formulário de detalhes à direita. O Formulário encontra-se 100% Data-Bound.
- [x] **Gestão de Equipas/Técnicos** (`DesktopManagerTechniciansScreen` + ViewModel): Grelha dividida com a listagem filtrável de técnicos de uma Entidade e painel direito dinâmico (Modo Criar, Detalhes e Modo de Atribuir Ocorrências).
- [x] **Gestão de Gestores** (`DesktopManagerGestoresScreen` + ViewModel): Vista semelhante à de equipa mas orientada a utilizadores do tipo Gestor, com formulários dinâmicos.
- [x] **Perfil do Gestor** (`DesktopManagerProfileScreen` + ViewModel): Formulário interativo para edição dos próprios dados.

### C. Gestor de Plataforma / Administrador (`/admin`)
- [x] **Arquitetura Base** (`DesktopAdminLayout`, `AdminNavTab`): Extensão visual do Layout principal, mas adaptada com novos menus ("Utilizadores", "Categorias", "Entidades", "Gestores da Plataforma").
- [x] **Ocorrências (Global)** (`DesktopAdminIncidentsScreen` + ViewModel): Visualização geral de ocorrências para o Administrador, incluindo opção extra de *Remover Ocorrência*.
- [x] **Utilizadores** (`DesktopAdminUsersScreen` + ViewModel): Interface para pesquisa, visualização de estatísticas, edição e ação de bloqueio sobre contas de Cidadãos.
- [x] **Categorias** (`DesktopAdminCategoriesScreen` + ViewModel): Painel para criar/editar categorias do sistema (Nome, Descrição e Raio associado).
- [x] **Entidades** (`DesktopAdminEntitiesScreen` + ViewModel): Gestão de entidades com *Multi-Select* reativo de categorias (`FlowRow` chips) e mock-up da tabela de áreas de atuação geográfica. Permite navegar para a equipa da entidade.
- [x] **Equipas / Membros** (`DesktopAdminTeamScreen` + ViewModel): Listagem da equipa de uma entidade, com *Segmented Buttons* ("Gestores da Entidade" vs "Técnicos da Entidade") num layout unificado.
- [x] **Gestores da Plataforma** (`DesktopAdminPlatformManagersScreen` + ViewModel): Visualização minimalista da lista de Administradores de topo do sistema e painel para convidar/criar novos gestores.
- [x] **Perfil do Administrador** (`DesktopAdminProfileScreen` + ViewModel): Atualização e visualização dos dados da própria conta do administrador da plataforma.

### D. Router Desktop
- [x] **Navegador** (`DesktopNavigator` & `DesktopRouter`): Implementação nativa de um `Crossfade` em Jetpack Compose adaptado às `Sealed Classes` para alternar perfeitamente entre todos os ecrãs *Manager* e *Admin* identificados acima sem dependências externas.
