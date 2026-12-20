# Post-its (Android)

App para acompanhar processos administrativos como post-its, com widgets na tela inicial.
Tem as mesmas funções do programa do computador: pastas, marcadores (bandeirinhas), fluxo
padrão, folha rápida e troca de etapa tocando na linha do tempo. Em tablet, lista e editor
ficam lado a lado. Sincroniza com o programa do computador pelo Google Drive (pasta
escondida do app, permissão só `drive.appdata`), pelo menu "Sincronizar com Google Drive".

## Widgets

- **Lista de processos**: todos os post-its ou só uma pasta, em quatro estilos (padrão, etapa atual,
  parados há mais tempo e grade).
- **Um post-it**: um processo só, no papel da cor dele.
- **Resumo dos post-its** (4×2): um painel para acompanhar tudo de relance, com quatro desenhos:
  - **Mural de bolso**: os post-its em miniatura, com cor, bandeirinhas, etapa e dias na etapa;
  - **Esteira por etapa**: quantos processos há em cada etapa do fluxo;
  - **Parados há mais tempo**: a lista pelos dias sem mudança;
  - **Placar e destaque**: em andamento, parados e urgentes, e o post-it que mais precisa de atenção.

  Processo parado é o que está há 7 dias ou mais sem mudança; ele aparece em vermelho.

Tocar num processo de qualquer widget abre a edição dele. O desenho e a pasta de cada widget se
trocam em ⋮ → **Configurar widgets**.

## Atualização automática

Cada mudança que entra na `main` é compilada, testada, assinada e publicada pelo GitHub em
[Releases](https://github.com/magoboy/postits-android/releases/latest). O app instalado procura a versão
nova ao abrir e a cada hora, baixa, confere e instala:

- **Android 12 ou mais novo**: instala sozinho, depois de alguns minutos com o app fechado;
- **Android 10 e 11**: o app avisa que a versão está pronta, e o Android pede um toque para instalar.

Na primeira vez é preciso permitir que o Post-its instale apps (o próprio app mostra onde). Em
⋮ → **Atualizações** dá para ver a versão, atualizar na hora ou desligar.

Kotlin + Jetpack Compose (app) e RemoteViews (widgets). Android 10 ou mais novo.

- Como gerar o APK, instalar e pôr o widget: [COMO-INSTALAR.md](COMO-INSTALAR.md)
- Formato JSON compartilhado com o programa do computador: [FORMATO-JSON.md](FORMATO-JSON.md)

A chave de assinatura (`keystore.properties` e `assinatura/`) não está no repositório: o GitHub a lê dos
segredos `ASSINATURA_JKS_BASE64` e `ASSINATURA_PROPERTIES`. Os processos dos exemplos são fictícios.
Sem ela, `./gradlew assembleRelease` gera um APK sem assinatura; para testar, use `./gradlew assembleDebug`.
