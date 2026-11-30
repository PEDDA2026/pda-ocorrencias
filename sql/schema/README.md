# sql-local — scripts de teste da BD (PEDDA-18)

Scripts para criar e testar as tabelas, uma por ficheiro, **fora do
repositório** do grupo.

## Fonte: o diagrama de BD

Desde 29/11 os scripts seguem **à letra** o diagrama
`3_diagrama_base_de_dados.drawio` da pasta PDA no Drive (Documentos
Adicionais/diagramas): **mesmos nomes (inglês) e só as colunas que lá
estão**. As regras (NOT NULL, UNIQUE, CHECK, triggers) vêm da PEDDA-18 e
não acrescentam colunas. Versão usada: 29/11 17:51 (David).

- A tabela `user` do diagrama chama-se **`users`** nos scripts, porque `user` é
  palavra reservada do PostgreSQL, e a tabela `role` chama-se **`roles`**
  (escolha do grupo, para ficar igual a `users`). Colunas iguais às do diagrama.
- **Schema `dev`:** todas as tabelas ficam no schema `dev` (criado pelo
  `00_schema_dev.sql`). Cada script começa com `SET search_path TO dev;`,
  por isso não é preciso escrever `dev.` antes dos nomes.

## Tabela nova

Copiar o **`00_MODELO.sql`** para `NN_<tabela>.sql` e seguir as
instruções do cabeçalho dele. O modelo **não se corre**: tem um exemplo
de cada tipo de regra (NOT NULL, UNIQUE, CHECK, chave estrangeira,
tamanho, id automático) e o teste correspondente.

## Ordem

Correr pela ordem do número — cada tabela só aponta para tabelas com
número mais baixo.

| Ficheiro | Tabela | Depende de |
| --- | --- | --- |
| `00_MODELO.sql` | — (modelo, não correr) | — |
| `00_schema_dev.sql` | cria o schema `dev` (uma vez) | — |
| `01_roles.sql` | roles | — |
| `02_entity.sql` | entity | — |
| `03_users.sql` | users (+ trigger roles ↔ entity) | roles, entity |
| `04_state.sql` | state (com cores) | — |
| `05_category.sql` | category | — |
| `06_distrito_concelho_freguesia.sql` | distrito, concelho, freguesia (só estrutura; dados = PEDDA-14) | — |
| `07_incident.sql` | incident | state, users, freguesia |
| `08_incident_category.sql` | incident_category (ligação) | incident, category |
| `09_area_expertise.sql` | area_expertise (ligação) | entity, category |
| `10_area_operation.sql` | area_operation (ligação) | entity, freguesia |
| `11_incident_foto.sql` | incident_foto (+ trigger máx. 6 fotos) | incident |
| `12_valid_invalid.sql` | valid + invalid (+ trigger: não estar nas duas) | incident, users |
| `13_interaction.sql` | interaction = "Relevante" (upvote; 1 por pessoa e ocorrência) | incident, users |
| `14_response.sql` | response + response_foto | incident, users |
| `15_notification_place.sql` | notification_place (áreas de alerta; coluna `freguesia` = id) | users, freguesia |
| `16_assigned_technician.sql` | assignedTechnician (+ trigger: só TECNICO; vários técnicos por ocorrência) | incident, users, roles |

Com o 16 ficam todas as tabelas do diagrama (20). 

## Forma de cada script

1. **Criar** — `CREATE TABLE IF NOT EXISTS` (pode correr-se 2x).
2. **Valores fixos** — `INSERT ... ON CONFLICT DO NOTHING` (se houver).
3. **Validar** — um bloco `DO $$ ... $$` com testes `V1`, `V2`, …:
   - valores válidos são aceites;
   - cada regra (NOT NULL, UNIQUE, CHECK, chave estrangeira, tamanho,
     id automático) recusa o que deve recusar.
4. **Apagar os dados de teste** — no fim do mesmo bloco. Os dados de
   teste têm sempre o nome a começar por `TESTE_`, e a limpeza só apaga
   esses. Também corre no início, para limpar restos de uma execução
   anterior.
5. **Confirmação** — uma consulta final que mostra `NN_tabela: tudo OK`
   e `restos_de_teste = 0`.

## Notas

- **Sem `BEGIN;`/`COMMIT;`** nos scripts: se um comando der erro a meio,
  a ligação fica presa em *"current transaction is aborted"*. Se isso
  acontecer, correr `ROLLBACK;` na mesma aba.
- Os testes gastam ids (o contador não volta atrás quando se apaga),
  por isso aparecem saltos nos ids. É normal.
- Nunca testar com dados reais: usar um schema de testes
  (`CREATE SCHEMA teste; SET search_path TO teste;`).
