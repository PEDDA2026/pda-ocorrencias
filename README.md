# PDA Ocorrências

Aplicação para reportar e acompanhar ocorrências na via pública, feita em Kotlin Multiplatform:

- **App Android**, para cidadãos e técnicos;
- **App Desktop (JVM)**, para gestores de entidades e da plataforma;
- **Servidor (Ktor)**, com base de dados PostgreSQL e mapa próprio.

## Como queres usar o projeto?

| | [Servidor já montado](./README-HOMELAB.md) | [Tudo local](./README-LOCAL.md) |
|---|---|---|
| **Indicado para** | experimentar as apps | correr ou alterar também o servidor |
| **O que corre no PC** | só as apps | apps, servidor e mapa |
| **Requisitos** | JDK 17+ e Android SDK | JDK 17+, Android SDK, Docker ou Podman, `psql`, VPN da UA e credenciais da BD |
| **Preparação** | duas linhas no `.env` | `.env` completo e geração do mapa (~20 min, só na primeira vez) |
| **Dados** | partilhados com quem usa o servidor | num schema próprio |
| **Guia** | **[README-HOMELAB.md](./README-HOMELAB.md)** | **[README-LOCAL.md](./README-LOCAL.md)** |

Para só ver o projeto a funcionar, o servidor já montado é o caminho mais rápido.

As apps são as mesmas nos dois casos: só muda o endereço do servidor no `.env`. Para trocar de modo, muda o endereço e compila outra vez.

## Onde encontrar

| Assunto | Onde |
|---|---|
| Contas de demonstração | [servidor já montado](./README-HOMELAB.md#contas-de-demonstração) · [local](./README-LOCAL.md#contas-de-demonstração) |
| Problemas ao ligar às apps | [README-HOMELAB.md](./README-HOMELAB.md#se-alguma-coisa-falhar) |
| Estrutura do projeto | [README-LOCAL.md](./README-LOCAL.md#estrutura-do-projeto) |
| Todos os comandos `./pda` | [README-LOCAL.md](./README-LOCAL.md#comandos-pda--pdaps1) |
| Variáveis do `.env` | [README-LOCAL.md](./README-LOCAL.md#variáveis-de-ambiente-env) |
| Fotografias e cópias de segurança | [README-LOCAL.md](./README-LOCAL.md#fotografias) |
| Mapa | [README-LOCAL.md](./README-LOCAL.md#mapa-tiles) |
| Migrações da base de dados | [`server/src/main/resources/bd/README.md`](./server/src/main/resources/bd/README.md) |
