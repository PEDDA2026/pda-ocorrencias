# PEDDA-48 — Arranque da aplicação Android

A PEDDA-48 configura o arranque da app Android, a ligação ao servidor e a recuperação da sessão. A app escolhe o ecrã inicial conforme a sessão e o papel, mantém o estado ao rodar o dispositivo e comunica à raiz quando fica visível ou passa para segundo plano.

O login real usa o endpoint da **PEDDA-25**. A base de decisão por papel complementa a **PEDDA-38**. O suporte de ciclo de vida está ligado, mas nesta versão ainda não há uma operação periódica de produção. A abertura de uma ocorrência por notificação continua dependente da integração da **PEDDA-54**.

## Manifest, permissões e rede

O [manifest principal](../app/androidApp/src/main/AndroidManifest.xml) declara:

| Declaração | Finalidade |
| --- | --- |
| `INTERNET` | Ligar à API, incluindo o serviço de tiles do mapa. |
| `ACCESS_COARSE_LOCATION` e `ACCESS_FINE_LOCATION` | O botão 📍 pede acesso ao tocar. O mapa aceita localização aproximada ou precisa e mostra um aviso quando a posição está indisponível. |
| `POST_NOTIFICATIONS` | Preparar o manifest para as notificações Android. O pedido de permissão e o fluxo push pertencem à PEDDA-54. |
| `singleTop` na `MainActivity` | Permitir que um novo intent seja entregue à atividade que já está no topo da pilha. A navegação a partir desse intent ainda tem de ser integrada. |
| `FileProvider` privado | Preparar URIs para partilha de ficheiros. A autoridade é `${applicationId}.fileprovider` e os caminhos estão limitados aos subdiretórios `photos/` do cache e do armazenamento interno. |

O ecrã de reporte delega a captura à câmara do sistema através de `TakePicturePreview` e usa `PickVisualMedia` para escolher uma imagem. A app não declara `CAMERA`, `READ_MEDIA_IMAGES` ou `READ_EXTERNAL_STORAGE`. O seletor concede acesso à imagem escolhida. O `FileProvider` está configurado, mas o fluxo atual ainda devolve uma pré-visualização e não grava uma fotografia de resolução completa por esse provider. A integração do ficheiro de fotografia e da fila pertence aos fluxos seguintes.

Cada variante tem a sua configuração de rede:

- [Debug](../app/androidApp/src/debug/res/xml/rede_debug.xml) permite HTTP para testar no emulador ou com um IP da rede local.
- [Release](../app/androidApp/src/release/res/xml/rede_release.xml) desativa HTTP sem cifra e inclui uma regra de bloqueio explícita para `localhost`. Usa um endereço HTTPS numa instalação de release.

O [build Android](../app/androidApp/build.gradle.kts) gera `BuildConfig.SERVIDOR_URL` pela seguinte ordem de prioridade:

1. Propriedade Gradle `-Ppda.servidor=<url>`.
2. Chave `pda.servidor` no `../local.properties` da raiz.
3. Variável `PDA_SERVIDOR_URL_ANDROID` no `.env`.
4. Valor de desenvolvimento `http://127.0.0.1:8080`.

O endereço é fixado na compilação. O `RaizViewModel` passa-o ao cliente HTTP partilhado. As chamadas à API e ao mapa da PEDDA-57 usam o mesmo endereço.

## Login e sessão persistente

O ecrã de login chama `POST /contas/sessao` através de `AuthApi`. Durante o pedido, o formulário bloqueia novos envios. Em caso de erro, mostra a mensagem e mantém o ecrã. Quando o servidor aceita as credenciais, o Android guarda a sessão e a raiz seleciona o destino. A opção **Continuar como visitante** abre a área pública sem criar uma sessão.

O [SharedPreferencesSessionStore](../app/androidApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/api/SharedPreferencesSessionStore.kt) implementa a interface partilhada `SessionStore`. Usa o contexto da aplicação e mantém um `StateFlow` com a sessão em memória.

| Chave em `pda_session.xml` | Conteúdo |
| --- | --- |
| `token` | JWT devolvido pelo servidor. |
| `user` | JSON com ID, nome, email e papel devolvidos no login. |

A app não guarda a palavra-passe, o campo `expiresIn` nem a pilha de navegação neste ficheiro. O ficheiro está nas preferências privadas da app. A gravação e a limpeza usam `commit()` para confirmar a escrita no disco. O login e o fim de sessão fazem a operação de escrita fora da thread da interface. Um ficheiro com dados em falta ou um JSON inválido é tratado como ausência de sessão.

A sessão está excluída dos backups pelas [regras do Android 11 e anteriores](../app/androidApp/src/main/res/xml/backup_rules.xml) e do backup na cloud e das transferências entre dispositivos pelas [regras do Android 12 ou superior](../app/androidApp/src/main/res/xml/data_extraction_rules.xml).

O cliente envia o token em `Authorization: Bearer …` nos pedidos dirigidos à API configurada. As respostas alteram a sessão da seguinte forma:

| Situação | Comportamento |
| --- | --- |
| Terminar sessão no Perfil ou na área técnica | Limpa a sessão local. A raiz muda para o login. |
| `401` num pedido que enviou o token, salvo `CREDENCIAIS_INVALIDAS` | Limpa a sessão se o token rejeitado ainda for o da conta atual. |
| `403 CONTA_BLOQUEADA` num pedido autenticado | Aplica a mesma limpeza ao token utilizado no pedido. |
| `403 ACESSO_NEGADO` | Mantém a sessão e devolve o erro à funcionalidade que fez o pedido. |
| Credenciais incorretas no login | Mostra o erro no formulário. |

Verificar o token ainda em uso evita que uma resposta atrasada de uma sessão anterior apague uma sessão entretanto criada. A validade do JWT é verificada pelo servidor. A app reage à rejeição de um pedido, dado que não guarda `expiresIn` nem tem um temporizador de expiração local.

## Raiz Android, navegação e estado dos ecrãs

A [MainActivity](../app/androidApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/MainActivity.kt) obtém o [RaizViewModel](../app/androidApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/RaizViewModel.kt) com `by viewModels()` e entrega o conteúdo a [AppAndroid](../app/androidApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/AppAndroid.kt). A raiz cria o armazenamento da sessão, o cliente HTTP, o conjunto de APIs e o `AppViewModel` uma vez durante a vida da atividade. O Android conserva a raiz na rotação. Ao libertá-la, a app cancela o trabalho dos modelos e fecha o cliente HTTP.

O [AppViewModel](../app/shared/src/commonMain/kotlin/ocorrencias/grupo2/pda/estga/presentation/raiz/AppViewModel.kt) observa a sessão. O `AppAndroid` apresenta o destino correspondente:

| Sessão ou papel | Destino Android |
| --- | --- |
| Sem sessão | Login, com acesso voluntário como visitante. |
| `CIDADAO` | Área pública de ocorrências. |
| `TECNICO` | Área técnica. |
| `GESTOR_ENTIDADE` ou `GESTOR_PLATAFORMA` | Aviso para usar a aplicação desktop, com opção de terminar sessão. |
| Papel desconhecido | Login. |

Cada área mantém a sua própria pilha. Uma mudança do destino da raiz descarta os ecrãs e modelos da área anterior. Uma nova execução do processo recupera a sessão do disco e abre o ecrã inicial do destino correspondente. Dentro do mesmo processo, rodar o dispositivo conserva a pilha e o estado.

O `RaizViewModel` é o único modelo de apresentação Android obtido pelo mecanismo de ViewModel do Android. Os modelos dos ecrãs passam a estender `ViewModelBase` e são fornecidos pelo [registo da raiz](../app/androidApp/src/main/kotlin/ocorrencias/grupo2/pda/estga/ModelosDeEcra.kt), que os associa às entradas da pilha. Ao remover uma entrada, o modelo é libertado e o respetivo trabalho cancelado. Alguns valores locais dos formulários usam `rememberSaveable`. No reporte, o resultado da submissão simulada fica no estado do modelo, permitindo que a interface recriada o observe.

Foi também criada a base partilhada de `DesktopViewModel` prevista na PEDDA-38. Esta base encaminha os gestores, recusa cidadão e técnico e limpa a sessão incompatível. O arranque desktop ainda não foi ligado a essa raiz neste trabalho.

## Perfil

O separador **Perfil** usa diretamente o nome e o email da sessão atual. Os dados aparecem em campos só de leitura e continuam disponíveis quando a app recupera a sessão. Como visitante, vê-se um convite para iniciar sessão em vez de dados de exemplo.

**Trocar password** e **Apagar conta** são ecrãs existentes. O primeiro ainda só regressa ao Perfil ao carregar em Guardar, e o segundo ainda não executa uma eliminação real. Estas operações precisam de integração com a API antes de serem consideradas funcionais.

## Pausa e retoma do ciclo periódico

A atividade usa `repeatOnLifecycle(STARTED)`. Quando fica visível chama `retomar()`. Quando sai desse estado, o bloco é cancelado e chama `pausar()` no `finally`. Os logs de debug com a tag `CicloAndroid` mostram as duas transições.

Quando o `AppViewModel` recebe uma operação de sincronização, combina a visibilidade com a sessão. A operação corre de imediato para uma sessão Android elegível e volta a correr 20 segundos após cada execução. Sair do primeiro plano, perder a sessão ou mudar de conta cancela a operação anterior. A retoma não cria execuções concorrentes.

A raiz Android ainda não recebe uma operação de sincronização em produção. Além dos testes com uma operação simulada, a pausa e retoma foram verificadas no emulador com uma consulta temporária de leitura à API. O fluxo push da PEDDA-54 é independente do ciclo periódico.

## Executar e validar

No Mac, com acesso à base de dados da UA pela rede da universidade ou pela VPN e com a configuração local preenchida:

```bash
./pda server
```

Noutro terminal, com o emulador aberto:

```bash
./pda android
```

O comando instala debug, configura o encaminhamento `adb reverse` e abre a aplicação. Se o Android Studio lançar a app diretamente para um emulador recém-iniciado, pode ser necessário repor esse encaminhamento, por exemplo com `adb reverse tcp:8080 tcp:8080`. Para testar por IP na rede local, recompila debug com a propriedade do servidor apontada para esse IP.

Verificações Gradle:

```bash
./gradlew :app:androidApp:assembleDebug :app:androidApp:assembleRelease \
  :app:shared:jvmTest :app:shared:testAndroidHostTest :server:test
```

Na revisão final, a execução conjunta destas tarefas Gradle terminou com sucesso.

| Verificação | Evidência |
| --- | --- |
| Persistência e fim de sessão | A área de ocorrências abriu após reiniciar o emulador e arrancar a app num processo novo. Depois de terminar sessão, forçar o fecho e reabrir manteve a app no login. |
| Backup e transferência | Numa validação anterior, o Android restaurou um ficheiro de controlo, mantendo `pda_session.xml` excluído. A confirmação de escrita foi verificada em processos distintos. |
| Rotação | No emulador, um título escrito no formulário de reporte permaneceu após rodar. O detalhe de uma ocorrência também ficou aberto. |
| Visibilidade e tráfego HTTP | Num build de teste temporário, o ciclo chamou `GET /states` com sessão iniciada. O servidor respondeu `200` com a app visível, não recebeu novos pedidos durante cerca de 46 segundos em segundo plano e voltou a responder ao regressar à app e após a rotação. Depois de rodar, os pedidos mantiveram o intervalo de cerca de 20 segundos. A consulta temporária foi retirada no fim. |
| Fotografias | No reporte de teste, a captura e uma imagem escolhida no seletor chegaram ao formulário sem a app pedir as permissões removidas. O reporte foi fechado sem submissão. |
| Localização | No emulador, recusar a permissão manteve o mapa utilizável. Com localização aproximada, uma posição simulada em Lisboa levou a pedidos de tiles dessa zona. Com a localização do dispositivo desligada, o mapa mostrou o aviso de posição indisponível. |
| Perfil | Como visitante, o Perfil abriu com a opção de iniciar sessão e sem dados de exemplo. Com a sessão de cidadão recuperada, o Perfil apresentou o nome e o email da conta. |
| Sessão no cliente | O teste JVM cobre o cabeçalho Bearer, a limpeza em `401` e `403 CONTA_BLOQUEADA` e a conservação da sessão em `403 ACESSO_NEGADO`. |
| Raízes e ciclo | Os testes partilhados cobrem os destinos por papel, o regresso ao login, a recusa de contas Android no desktop e a pausa e retoma sem operações em paralelo. |

## O que falta para fechar a PEDDA-48

### Validação que já se pode fazer

- **Técnico:** iniciar sessão com uma conta de teste e confirmar que a app abre nas tarefas do técnico.
- **Gestor:** iniciar sessão com uma conta de teste, confirmar o aviso para usar a aplicação desktop e verificar que **Terminar sessão** devolve ao login.

Os destinos por papel já têm cobertura nos testes partilhados. Estes passos confirmam o comportamento na app instalada.

### Integrações que dependem de outros fluxos

- **Fila offline:** ligar a operação de sincronização quando estiver disponível e validar o fluxo completo de guardar uma operação sem internet e enviá-la quando a ligação regressa. A pausa e retoma com tráfego HTTP já foram verificadas em separado com `GET /states`.
- **Toque numa notificação:** quando a PEDDA-54 estiver pronta, confirmar que a app abre o detalhe correto, incluindo quando já está aberta e recebe o intent através de `onNewIntent()`.
