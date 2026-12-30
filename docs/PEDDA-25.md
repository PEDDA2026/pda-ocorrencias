**PEDDA-25 — API e autorização por papel(roles)**  
   
 **1. O que foi feito e porquê?**  
   
 Até aqui, ter uma conta na aplicação e conseguir identificar quem está a fazer um pedido não era suficiente para controlar aquilo que cada pessoa podia fazer. Este ticket cria a base para que o servidor consiga responder a três perguntas:  
- Quem está a fazer o pedido?  
- A conta dessa pessoa continua ativa?  
- Essa pessoa tem permissão para realizar a operação pedida?  
   
 Uma forma simples de pensar nisto é imaginar um edifício com cartões de acesso. O cartão identifica a pessoa, mas não significa que esta possa entrar em todas as salas. Além disso, se o cartão for desativado, deixa de dar acesso mesmo que ainda esteja dentro do prazo de validade.  
   
 É esta a lógica que passa a existir na API. Foi também preparada a receção de dados e fotografias no mesmo pedido, bem como o controlo de acesso às fotografias guardadas no servidor.  
 **2. Autenticação: como sabemos quem está a utilizar a aplicação?**  
   
 Quando um utilizador inicia sessão com o email e a palavra-passe, o servidor verifica as credenciais e, se estiver tudo correto, devolve um token JWT. Este token tem uma validade de uma hora e pode ser enviado nos pedidos seguintes, sem que seja necessário voltar a enviar a palavra-passe.  
   
 O token identifica a conta, mas não guarda o papel como fonte de autorização. Sempre que um pedido autenticado chega ao servidor, são consultados os dados atuais da conta na base de dados. Assim, uma alteração de papel ou um bloqueio pode ter efeito imediato, sem esperar que o token expire.  
  
|  |  |  
| - | - |  
|   |    |  
| **Ficheiro** |  **Para que serve?** |  
| `auth/JwtService.kt` |  Cria e valida os tokens JWT. |  
| `auth/AuthService.kt` |  Trata o início de sessão, verifica as credenciais e devolve o token. |  
| `auth/Authentication.kt` |  Identifica o utilizador a partir do token e verifica o estado atual da conta. |  
| `auth/ServerSession.kt` |  Representa a sessão no servidor, incluindo o identificador do utilizador, o papel e a entidade, quando aplicável. |  
| `repositories/AccountAuthLookup.kt` |  Define como obter os dados necessários para validar uma conta. |  
| `repositories/AccountsRepository.kt` |  Consulta esses dados na base de dados. |  
| `repositories/LoginAccountLookup.kt` |  Define a consulta dos dados necessários ao início de sessão. |  
| `comum/PasswordHasher.kt` |  Utilitário já existente, reutilizado para guardar e verificar palavras-passe com bcrypt. |  
| `bd/UsersBd.kt` |  Faz a ligação às funções de registo e consulta de contas na base de dados. |  
| `R__users_procedures.sql` |  Inclui as operações de registo e consulta das credenciais. |  
| `core/.../api/AuthDtos.kt` |  Define os dados trocados entre o cliente e o servidor no registo e início de sessão. |  
  
   
   
   
 As palavras-passe não são guardadas em texto simples. O servidor guarda um hash e utiliza-o para verificar as credenciais.  
   
 **3. Autorização: o que pode cada utilizador fazer?**  
   
 A autenticação permite saber quem é a pessoa. A autorização permite decidir se essa pessoa pode realizar determinada operação.  
   
 Foram considerados os quatro papéis existentes na base de dados:  
  
|  |  |  
| - | - |  
|   |    |  
| **Papel** |  **Constante no código** |  
| Cidadão |  `Roles.CITIZEN` (`CIDADAO`) |  
| Técnico |  `Roles.TECHNICIAN` (`TECNICO`) |  
| Gestor de entidade |  `Roles.ENTITY_MANAGER` (`GESTOR_ENTIDADE`) |  
| Gestor de plataforma |  `Roles.PLATFORM_MANAGER` (`GESTOR_PLATAFORMA`) |  
  
   
   
   
 Um visitante sem sessão não tem um papel atribuído. Pode aceder às funcionalidades públicas, mas não às que exigem autenticação.  
   
 O ficheiro `auth/Roles.kt` centraliza os nomes dos papéis. O ficheiro `auth/Authorization.kt` disponibiliza as funções `requireRole`, `user` e `userOrNull`, para que os brosky não tenham de repetir a lógica de autorização em cada endpoint.  
   
 **Os três tipos de acesso**  
  
|  |  |  |  
| - | - | - |  
|   |    |    |  
| **Tipo** |  **Comportamento** |  **Exemplo** |  
| Público |  Não exige sessão. |  Consultar o estado do servidor ou a fotografia predefinida. |  
| Autenticação opcional |  Permite visitantes, mas identifica e valida quem apresenta um token. |  Consultar uma fotografia, dependendo das regras de visibilidade. |  
| Autenticação obrigatória |  Exige uma sessão válida e, quando necessário, um papel específico. |  Futuras operações de gestão ou de tratamento de ocorrências. |  
  
   
   
   
 **Como utilizar nos próximos endpoints?**  
   
 Exemplos simplificados para ilustrar a utilização das funções existentes (não são novos endpoints já disponíveis):  
```  
// Apenas utilizadores com sessão válida.    
  authenticate("jwt") {    
      get("/accounts/me") {    
          val session = call.user()    
          // Consultar os dados da conta.    
      }    
  }    
      
  // Apenas técnicos.    
  requireRole(Roles.TECHNICIAN) {    
      get("/technician/example") {    
          val session = call.user()    
          // Executar a operação através da camada de negócio.    
      }    
  }    
      
  // Visitantes e utilizadores autenticados.    
  authenticate("jwt", optional = true) {    
      get("/incidents") {    
          val session = call.userOrNull()    
          // Aplicar as regras de visibilidade adequadas.    
      }    
  }    
      
   
```  
A verificação do papel é apenas a primeira camada. Por exemplo, ser técnico não significa poder alterar qualquer ocorrência: é ainda necessário verificar se o técnico está atribuído à ocorrência em questão. Essas relações devem ser verificadas pelas regras de negócio e pelas operações da base de dados.  
   
 Não existe uma hierarquia automática de papéis. Um gestor de plataforma não recebe automaticamente as permissões de um técnico.  
   
 **4. Organização da API e respostas de erro**  
   
 O ficheiro `routes/Routes.kt` centraliza o registo das rotas através de `configureRoutes`. O `Application.kt` configura os componentes necessários ao funcionamento do servidor, incluindo autenticação, acesso à base de dados e limites dos pedidos.  
   
 O `routes/AuthRoutes.kt` contém as rotas de registo e início de sessão. As rotas de mapas, geografia, estados e fotografias foram integradas na organização existente, sem duplicar o trabalho dos outros tickets.  
   
 O ficheiro `comum/Erros.kt` centraliza o tratamento de erros. Isto permite ao cliente distinguir, por exemplo, uma palavra-passe incorreta de uma conta bloqueada.  
  
|  |  |  
| - | - |  
|   |    |  
| **Código HTTP** |  **Significado** |  
| `400` |  Dados inválidos. |  
| `401` |  Credenciais incorretas ou autenticação necessária/inválida. |  
| `403` |  Conta bloqueada ou sem o papel necessário. |  
| `404` |  Recurso não encontrado ou fotografia sem permissão de acesso. |  
| `409` |  Conflito, por exemplo, um email já registado. |  
| `413` |  Pedido ou fotografia acima do limite permitido. |  
| `415` |  Formato de pedido não suportado. |  
| `503` |  Serviço de verificação de visibilidade indisponível. |  
  
   
   
   
 **5. Enviar dados e fotografias no mesmo pedido**  
   
 Ao criar uma ocorrência ou responder a uma ocorrência, a ideia é permitir que o cliente envie o texto e as fotografias de uma só vez, em vez de ter de fazer vários pedidos separados.  
   
 Foi preparada uma função genérica, `receiveMultipartRequest`, que interpreta pedidos `multipart/form-data` e valida os dados antes de estes serem guardados.  
  
|  |  |  
| - | - |  
|   |    |  
| **Campo ou limite** |  **Regra** |  
| `dados` |  Um campo JSON obrigatório, até 64 KiB. |  
| `foto0` a `foto5` |  Até seis fotografias, sem campos repetidos. |  
| Formatos |  JPEG, PNG e WebP, com verificação da assinatura do ficheiro. |  
| Tamanho por fotografia |  Até 5 MiB. |  
| Tamanho total do pedido multipart |  Até 32 MiB, incluindo os dados e a estrutura do pedido. |  
  
   
   
   
 O mecanismo permite pedidos sem fotografias. As regras de negócio de cada operação podem impor requisitos adicionais. A validação da assinatura do ficheiro não equivale a uma análise completa do conteúdo da imagem.  
  
|  |  |  
| - | - |  
|   |    |  
| **Ficheiro** |  **Para que serve?** |  
| `comum/MultipartRequest.kt` |  Recebe e valida o JSON e as fotografias. |  
| `comum/RequestLimits.kt` |  Limita o tamanho total dos pedidos multipart. |  
| `photos/PhotosStorage.kt` |  Valida, guarda, lê e elimina fotografias. Foi reforçado para escrever primeiro num ficheiro temporário e só depois disponibilizar o ficheiro final. |  
| `photos/PhotoPersistence.kt` |  Disponibiliza `withSavedPhotos`, que ajuda a coordenar a gravação das fotografias com a operação de negócio. |  
  
   
   
   
 Se a gravação de uma fotografia falhar antes de começar a operação de negócio, as fotografias já guardadas nesse pedido são removidas. Se houver confirmação de que a operação foi revertida, também é possível remover esses ficheiros. Se não for possível saber se a operação foi concluída na base de dados, os ficheiros são preservados para evitar eliminar fotografias que já estejam associadas a um registo.  
   
 Esta solução não transforma a base de dados e o sistema de ficheiros numa única transação. A integração com as operações reais e a eventual limpeza de ficheiros órfãos ainda precisam de ser tratadas. O sistema de ficheiros de produção também deverá suportar a movimentação atómica utilizada na gravação.  
   
 **6. Quem pode consultar uma fotografia?**  
   
 Conhecer o endereço de uma fotografia não deve ser suficiente para lhe aceder. É semelhante a conhecer o número de uma sala: isso não significa que se tenha autorização para entrar.  
   
 O `routes/PhotosRoutes.kt` passa a verificar a visibilidade antes de devolver uma fotografia guardada. O `repositories/PhotoVisibilityLookup.kt` define a ligação entre a rota e as futuras regras de visibilidade da base de dados.  
   
 A rota aceita visitantes e utilizadores autenticados, mas só devolve a fotografia quando a consulta de visibilidade autoriza o acesso. Uma referência inválida, uma fotografia inexistente ou uma fotografia sem autorização devolve `404`. As fotografias guardadas são devolvidas com instruções para não serem armazenadas em cache.  
   
 A fotografia predefinida continua pública em `/photos/default`. Ao contrário do comportamento anterior, `/photos/{ref}` já não devolve automaticamente a fotografia predefinida quando o ficheiro não existe ou não pode ser consultado. O cliente deverá tratar esse caso.  
   
 **Atenção:** enquanto a implementação real de `fn_foto_visivel` não estiver ligada ao servidor, os pedidos com referências válidas a fotografias guardadas devolvem `503`. Esta decisão evita disponibilizar fotografias sem verificar as permissões.  
   
 **7. Como ver isto a funcionar?**  
   
 **Ao executar o servidor**  
   
 Com a configuração da base de dados e do JWT disponível no ambiente, o servidor pode ser iniciado através de:  
```  
./gradlew :server:run    
      
   
```  
A porta predefinida é 8080, podendo ser alterada através de `PDA_PORTA`. A configuração utiliza `PDA_DB_URL`, `PDA_DB_UTILIZADOR`, `PDA_DB_PASSWORD`, `PDA_DB_SCHEMA` e `PDA_JWT_SEGREDO`. Não devem ser colocadas credenciais reais no repositório.  
   
 No navegador, é possível abrir `http://localhost:8080/saude` para verificar o estado do servidor e `http://localhost:8080/photos/default` para consultar a fotografia predefinida.  
   
 Para testar o registo e início de sessão diretamente, pode utilizar-se o terminal ou um cliente HTTP, como o Postman. Os exemplos seguintes pressupõem uma base de dados de desenvolvimento com as migrações aplicadas e a função de validação de contas disponível.  
```  
curl -i http://localhost:8080/auth/register \    
    -H 'Content-Type: application/json' \    
    -d '{"name":"Utilizador Teste","email":"teste@example.com","password":"TestPassword123!"}'    
      
  curl -i http://localhost:8080/contas/sessao \    
    -H 'Content-Type: application/json' \    
    -d '{"email":"teste@example.com","password":"TestPassword123!"}'    
      
   
```  
O primeiro pedido deverá devolver `201` e criar uma conta de cidadão. O segundo deverá devolver `200`, um token JWT e os dados básicos da conta. Se a conta já existir, o registo devolve `409`. Uma palavra-passe incorreta devolve `401`.  
   
 Nos pedidos autenticados, o cliente envia o token no cabeçalho `Authorization: Bearer <token>`.  
   
 **Na aplicação web ou móvel**  
   
 Este ticket desbloqueia a ligação do frontend ao registo e início de sessão reais, a utilização de sessões autenticadas, a proteção das futuras operações por papel e o envio de fotografias juntamente com os dados de uma ocorrência.  
   
 Quando o frontend estiver ligado a estes endpoints, será possível criar uma conta, iniciar sessão e utilizar o token nos pedidos seguintes. O frontend também poderá adaptar a interface ao papel recebido e apresentar mensagens adequadas aos erros do servidor. Esconder um botão na interface não substitui a autorização no servidor.  
   
 Não foram implementados neste ticket novos ecrãs nem a integração completa do frontend. Por isso, executar a aplicação no navegador ou no telemóvel não garante, por si só, que estas funcionalidades já estejam visíveis. As operações de criação e resposta a ocorrências também ainda não estão ligadas ao mecanismo multipart.  
   
 **8. Testes realizados**  
   
 A última execução completa dos testes terminou com **147 testes aprovados, distribuídos por 15 conjuntos de testes, sem falhas, erros ou testes ignorados**.  
   
 Foram testados, entre outros cenários, a validade dos tokens, os papéis, o registo e início de sessão, o bloqueio de contas e entidades, os limites de upload, a gravação de fotografias e o controlo de acesso às mesmas.  
   
 Os principais ficheiros de testes adicionados foram `JwtServiceTest.kt`, `AuthServiceTest.kt`, `AuthenticationTest.kt`, `AuthorizationTest.kt`, `DatabaseAuthenticationTest.kt`, `AuthRoutesTest.kt`, `MultipartRequestTest.kt`, `RequestLimitsTest.kt` e `PhotoPersistenceTest.kt`. Foram também atualizados `BaseDadosTest.kt` e `PhotosStorageAndRoutesTest.kt`.  
   
 Para executar os testes habituais:  
```  
./gradlew :server:test    
      
   
```  
Os testes de integração de autenticação com a base de dados exigem uma configuração local específica e a opção `PDA_AUTH_DB_TESTS=true`. Foram executados numa instância PostgreSQL 14/PostGIS 3.3 em Docker, com o esquema `teste` e uma implementação temporária local de `fn_conta_ativa`. Essa implementação não faz parte das migrações do projeto e não deve ser instalada na base de dados partilhada.  
   
 Os testes de visibilidade utilizam decisões simuladas. Validam o comportamento da API, mas não substituem os testes das regras reais de visibilidade na base de dados.  
   
 **9. O que ficou por implementar e porquê?**  
   
 O objetivo deste ticket era ligar as rotas HTTP às regras de negócio e aplicar a autorização adequada. Nem todas essas regras estavam disponíveis durante a implementação.  
  
|  |  |  
| - | - |  
|   |    |  
| **Dependência** |  **O que falta** |  
| PEDDA-17 — `fn_conta_ativa` |  Integrar e validar a implementação oficial. O servidor já invoca esta função; sem ela, a validação de contas não funciona corretamente. |  
| PEDDA-71 / PEDDA-23 — `fn_foto_visivel` |  Criar a implementação real de `PhotoVisibilityLookup` e ligá-la ao servidor. |  
| Operações de negócio dos restantes tickets |  Integrar as rotas de categorias, ocorrências, contas, notificações, gestão de entidades, técnicos e gestão de plataforma quando as respetivas operações estiverem disponíveis. |  
| Criação e resposta a ocorrências |  Ligar os DTOs e as operações reais ao mecanismo multipart e à gravação de fotografias. |  
| Frontend |  Ligar os ecrãs e pedidos HTTP aos endpoints e tratar os estados de erro. |  
  
   
   
   
 Não foram criadas operações fictícias em produção apenas para preencher as rotas em falta. A infraestrutura foi testada através de rotas exclusivas dos testes, para que possa ser reutilizada quando as operações reais estiverem disponíveis.  
   
 **10. Decisões a alinhar com a equipa**  
- O ticket original previa um enum `Papel` e funções com nomes em português. A implementação utiliza os nomes dos papéis da base de dados, constantes em `Roles` e as funções `requireRole`, `user` e `userOrNull`. Esta diferença deve ser acordada com a equipa.  
- Foram mantidos os caminhos existentes `/auth/register`, `/contas/sessao`, `/saude` e `/photos/{ref}`. Alguns diferem dos caminhos descritos no Jira e das convenções de nomes em inglês. Não foi feita uma renomeação geral sem acordo da equipa.  
- A alteração do comportamento de `/photos/{ref}` deve ser refletida no frontend e na documentação anterior, nomeadamente `PEDDA-42-README.md`.  
- Os limites multipart, a política de cache e as respostas `404`/`503` são decisões de implementação a comunicar à equipa.  
 **11. Em resumo**  
   
 O PEDDA-25 disponibiliza uma base comum para identificar utilizadores, validar o estado das contas, proteger endpoints por papel e receber dados com fotografias. Os restantes programadores podem reutilizar estes componentes em vez de implementar a mesma lógica em cada funcionalidade.  
   
 A infraestrutura está implementada e testada localmente. A integração completa de todas as rotas previstas no Jira continua dependente dos restantes tickets. O estado recomendado é **In Review**, com as dependências identificadas, e não a aceitação integral de todos os requisitos como concluídos.  
