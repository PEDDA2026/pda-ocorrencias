# Segredos locais

Tudo nesta pasta fica **fora do git**, exceto este ficheiro.

## `firebase.json`: chave para enviar notificações push

1. Consola Firebase, projeto `ocorrencias-pda` > Definições do projeto > Contas de serviço > **Gerar nova chave privada**.
2. Guardar o ficheiro aqui com o nome `firebase.json`.
3. No `.env`: `PDA_FIREBASE_CHAVE=secrets/firebase.json`

Sem a chave, o servidor arranca na mesma e não envia notificações.

**Nunca partilhar a chave num chat, num commit ou num PR:** quem a tiver pode enviar notificações em nosso nome.
Se for exposta, apagá-la na Google Cloud (IAM > Contas de serviço > Chaves) e gerar outra.

Não confundir com `app/androidApp/google-services.json`, que identifica a app Android, não é secreto e está no git.
