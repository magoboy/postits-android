# Post-its para Android: como gerar, instalar e usar

## Instalar no celular (e nunca mais se preocupar com APK)

1. No celular, baixe o [Postits.apk da última versão](https://github.com/magoboy/postits-android/releases/latest/download/Postits.apk) e abra.
2. Se o Android pedir, permita a instalação pelo navegador e toque em **Instalar** (ou **Atualizar**).
3. Abra o Post-its. Na janela **Atualizações**, toque em **Permitir** e ligue **Permitir desta fonte** para o Post-its.

Daí em diante o app se atualiza sozinho. Ele procura versão nova ao abrir e a cada hora, quando há internet:

- **Android 12 ou mais novo:** a versão nova entra sem perguntar, depois de alguns minutos com o app fechado. Na abertura seguinte, o app diz para qual versão mudou.
- **Android 10 e 11:** o app avisa que a versão está pronta; toque em **Atualizar** e confirme.

Os post-its e os widgets continuam como estão. Se houver um post-it aberto sem salvar, a atualização espera.
Em ⋮ → **Atualizações** dá para ver a versão instalada, procurar e atualizar na hora, ou desligar.

## Testar direto pelo celular

1. Abra [Releases](https://github.com/magoboy/postits-android/releases) e procure **Post-its (teste)** do branch que quer testar.
2. Em **Assets**, toque em **Postits-teste.apk**. Abra o download e confirme a instalação. Se o Android pedir, permita a instalação pelo navegador apenas enquanto precisar.
3. Abra **Post-its (teste)**. Na tela inicial, os widgets são **Lista de processos (teste)**, **Um post-it (teste)** e **Resumo dos post-its (teste)**.

O teste fica ao lado do app oficial e começa com dados de exemplo. Para testar com uma cópia dos seus processos, exporte o JSON pelo app oficial e importe no **Post-its (teste)**. As alterações ficam separadas.

Para atualizar, baixe o APK da mesma pré-release depois que o GitHub Actions terminar.
O workflow reaproveita a assinatura de depuração enquanto ela estiver no cache do branch.
Se o Android recusar a atualização por mudança de assinatura, exporte primeiro o JSON do teste e reinstale apenas **Post-its (teste)**. Mantenha o app oficial instalado.

## Usar o app

### Post-it novo: a folha rápida

Toque em **Novo post-it**. Abre uma folha em branco para escrever direto no papel: número do processo, instrumento, etapa (do fluxo padrão) e trâmite. Ao lado ficam as bandeirinhas: toque para colar ou tirar. Embaixo, escolha a cor e a pasta. **Criar** grava; **Editor completo** abre a tela inteira com o que já foi escrito.

A cor e a pasta da última folha ficam lembradas para a próxima, como no computador.

Atalhos para a folha rápida:

- toque e segure o ícone do app e escolha **Novo post-it**;
- o **+** do widget de lista. Se o widget mostra uma pasta, o post-it já nasce nela;
- **Novo post-it nesta pasta**, no menu ⋮ de cada pasta.

### Pastas (grupos)

As pastas do programa do computador aparecem na **Lista** como abas de papel pardo, com a fita colorida, o nome e quantos post-its têm. Os post-its sem pasta ficam em **Sem grupo**.

- **Criar:** menu ⋮ do app → **Nova pasta**. Também dá para criar pelo editor ou pela folha rápida.
- **Abrir e recolher:** toque na pasta.
- **Renomear, trocar a fita, subir, descer ou apagar:** menu ⋮ da pasta. Ao apagar uma pasta, os post-its dela **não** são apagados; vão para **Sem grupo**.
- **Pôr um post-it numa pasta:** no editor, em **Pasta**; ou segure o post-it na lista e escolha **Mudar de pasta…**.
- **Mover para cima e para baixo** troca o post-it de lugar com o vizinho da mesma pasta.

### Marcadores (bandeirinhas)

São as bandeirinhas coloridas que saem da beirada direita do post-it: **Urgente**, **Prazo**, **Aguardando**, **Importante** e **Revisar** vêm prontas.

- **Colar ou tirar:** no editor (seção **Marcadores**), na folha rápida, ou segurando o post-it na lista → **Marcadores…**.
- **Renomear, trocar a cor, criar ou apagar:** menu ⋮ do app → **Marcadores**. A mudança vale para todos os post-its; apagar um marcador tira a bandeirinha de todos.
- **Filtrar:** o segundo seletor no alto da tela mostra só os post-its com um marcador.

### Etapas e fluxo padrão

- **Mudar a etapa sem abrir o editor:** toque na bolinha da etapa na linha do tempo do post-it. A data vira hoje. Aparece **Desfazer** por alguns segundos.
- No editor, **Usar fluxo padrão** troca as etapas pelas do fluxo padrão, e **Salvar como fluxo padrão** guarda as etapas deste post-it como o novo padrão. Post-its novos começam com o fluxo padrão. Ele é o mesmo `fluxoPadrao` do programa do computador e vai junto no JSON.
- O campo **Instrumento** é o mesmo do computador (por exemplo, “1º Termo Aditivo ao Contrato 012/2026”).

### Tablet

Em telas largas (tablet, ou celular grande deitado) o app mostra a lista à esquerda e o editor à direita, como o editor do computador. Toque num post-it para editar ao lado. No tablet, o editor **grava sozinho** a cada pausa, sem botão Salvar. A **Lista** vira uma grade de colunas quando há espaço, e as outras visualizações também usam a largura toda.

## Escolher a visualização

Use o primeiro seletor no alto da tela inicial para mudar a organização dos processos. O app lembra a escolha neste aparelho.

- **Lista** mostra os post-its completos, separados por pasta. Segure um deles para mudar a ordem, a pasta ou os marcadores.
- **Por etapa** agrupa pelo nome da etapa atual. Deslize para os lados para ver mais colunas e role dentro de cada uma. Processos sem etapa marcada ficam em **Sem etapa**.
- **Mural** distribui as notas em uma grade adaptada à largura da tela. No papel, o fundo é de cortiça.
- **Por tempo** coloca os processos mais antigos primeiro. Os grupos mostram 30 dias ou mais, 15 a 29 dias, menos de 15 dias e datas futuras. A contagem usa dias corridos desde a última mudança registrada. Ela não representa prazo legal.
- **Compacta** mostra número, etapa, tempo, marcadores e uma linha de trâmite.
- **Painel** resume o total, os processos sem mudança há 30 dias ou mais e a distribuição por etapa. Toque em um indicador ou na barra de uma etapa para filtrar. Use **Limpar filtro** para voltar ao conjunto completo.

Em qualquer visualização, toque num processo para editar. A ordem gravada só muda quando você reordena a lista. As preferências de tela e dos widgets ficam fora do JSON compartilhado com o computador.

### Tema

Toque no ícone de lua ou sol para escolher **Claro**, **Escuro** ou **Automático** (acompanha o Android).

## Versão oficial

O jeito normal é deixar o GitHub publicar e o app se atualizar (veja o começo). Os passos abaixo servem para gerar e instalar à mão. Um APK gerado aqui tem número menor que os publicados, então não entra por cima de uma versão publicada.

## 1. Gerar o APK no Linux (Zorin/Ubuntu)

É preciso ter o Android SDK em `~/Android/sdk` (o caminho está em `local.properties`)
e um JDK 17 ou 21 completo, com `javac`. O JDK 21 que já está em `~/Android` serve.

```bash
cd postits-android
```

```bash
JAVA_HOME=~/Android/jdk-21.0.12.1+1 ./gradlew assembleRelease
```

Com a chave configurada, o APK sai em `app/build/outputs/apk/release/app-release.apk`, já assinado.
Sem ela, a compilação de release gera um APK sem assinatura.
A primeira compilação baixa dependências e demora alguns minutos. As seguintes levam menos de um minuto.

Para abrir no Android Studio: **File → Open** → pasta `postits-android`.

### A chave de assinatura: guarde uma cópia

O app é assinado com `assinatura/postits.jks`, e a senha está em `keystore.properties`.
**Faça backup desses dois arquivos** (pendrive, nuvem pessoal). O Android só instala uma
versão nova *por cima* da atual se ela vier assinada com a mesma chave. Sem ela, para atualizar
seria preciso desinstalar, o que apaga os post-its do celular. Exporte o JSON antes, nesse caso.

## 2. Passar o APK para o celular

Qualquer um destes caminhos serve:

- **Cabo USB:** conecte o celular, escolha "Transferência de arquivos" na notificação e copie
  `Postits.apk` para a pasta `Download` do celular.
- **Mensagem para você mesmo:** envie o arquivo pelo Telegram ("Mensagens salvas"), e-mail ou Google Drive
  e abra no celular.
- **adb** (com depuração USB ligada no celular): instala direto, sem os passos 3 e 4.

  ```bash
  ~/Android/sdk/platform-tools/adb install -r Postits.apk
  ```

## 3. Permitir a instalação

1. No celular, abra o `Postits.apk` pelo app **Arquivos** (ou pelo app onde ele chegou).
2. O Android avisa que esse app não pode instalar apps desconhecidos. Toque em **Configurações**
   e ligue **Permitir desta fonte**.
3. Volte e toque em **Instalar**.

Se o Play Protect alertar sobre um risco, interrompa a instalação e confira a origem do arquivo.

## 4. Pôr o widget na tela inicial

**Pelo app (mais fácil):**

- **Lista com todos:** abra o Post-its, toque no menu ⋮ e escolha **Pôr a lista na tela inicial**.
- **Um post-it só:** abra o post-it e toque em **Pôr este post-it na tela inicial**.
  O widget nasce na cor do post-it.
- **Resumo:** no menu ⋮, escolha **Pôr o resumo na tela inicial**.

**Pela tela inicial:**

1. Toque e segure num espaço vazio da tela inicial.
2. Toque em **Widgets** e procure **Post-its**.
3. Arraste **Lista de processos**, **Um post-it** ou **Resumo dos post-its**. No segundo, selecione o processo. Se a configuração abrir, escolha o estilo (ou o desenho, no resumo) e toque em **Salvar widget**.

### Personalizar os widgets

No menu ⋮ do app, toque em **Configurar widgets** e escolha o widget que quer mudar. Também é possível usar o botão de configuração do próprio Android quando disponível. Cada widget guarda seu estilo separadamente. No widget de lista, **Quais post-its** permite mostrar só uma pasta: o título do widget passa a ser o nome da pasta.

- **Padrão** mantém o tamanho adaptável e o trâmite.
- **Etapa atual** destaca a etapa com o número do processo.
- **Parados há mais tempo** ordena a lista pela última mudança e inclui a contagem de dias. O Android controla o horário das atualizações periódicas.
- **Grade** mostra mini post-its na lista. A partir de 260 dp de largura, aparecem duas colunas. Se vir só uma, aumente a largura do widget.

No widget **Resumo dos post-its** (4×2), escolha um dos quatro desenhos e, em **Quais post-its**, todos ou só uma pasta:

- **Mural de bolso** mostra os post-its em miniatura, com cor, bandeirinhas, etapa e dias na etapa. O último quadro cria um post-it ou, se não couberem todos, abre o app.
- **Esteira por etapa** conta quantos processos há em cada etapa do fluxo. Cada post-it é uma ficha na cor dele; os parados ficam com contorno vermelho.
- **Parados há mais tempo** lista os processos pelos dias sem mudança. A partir de 7 dias, a contagem fica vermelha.
- **Placar e destaque** mostra quantos estão em andamento, parados e urgentes, e o post-it que mais precisa de atenção (urgente primeiro, depois o mais parado), com o trâmite.

O resumo se ajusta ao tamanho: em widget maior cabem mais post-its e mais detalhes.

As bandeirinhas dos marcadores aparecem como pontinhas coloridas ao lado do número. As letras são desenhadas com as fontes do app e têm descrição para leitores de tela.

**Uso:**

- **Tamanho:** toque e segure o widget e arraste as bordas.
  - Pequeno: mostra só número e trâmite.
  - Maior: mostra instrumento, data e a linha de etapas.
- **Rolar:** a lista rola quando não cabe.
- **Tocar num processo** abre o editor dele. O **+** cria um post-it novo.

## 5. Levar os dados entre o celular e o computador

- **Celular → computador:**
  1. No app, toque no menu ⋮ e escolha **Exportar JSON**.
  2. No computador, feche o programa Post-its.
  3. Ponha o arquivo no lugar de `~/.config/postits/dados.json` e abra o programa de novo.

  O arquivo já vem no formato do `dados.json` (versão 1.3 do programa): pastas, marcadores
  e fluxo padrão vão junto. As posições dos post-its fixados na tela e as configurações do
  computador são preservadas.
- **Computador → celular:**
  1. Copie `~/.config/postits/dados.json` para o celular.
  2. No app, toque no menu ⋮, escolha **Importar JSON** e depois **Mesclar** ou **Substituir**.

  **Mesclar** reconhece os processos pelo número, e as pastas e marcadores pelo nome, e
  atualiza esses; os novos são acrescentados e os demais ficam como estão.

Detalhes do formato: `FORMATO-JSON.md`.

## Observações

- Tudo fica só no celular, a não ser que você ligue a sincronização com o Google Drive. A internet serve para ela e para procurar versão nova do app. Desinstalar o app apaga os dados, então exporte antes.
- Funciona do Android 10 em diante.
- Fontes: Caveat e Patrick Hand, ambas sob a SIL Open Font License, embutidas no app.
