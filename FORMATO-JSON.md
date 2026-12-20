# Formato JSON (celular ⇄ computador)

O app usa **o mesmo formato do `dados.json` do programa do computador**
(`~/.config/postits/dados.json`, versão 1.3 do programa):

- O arquivo exportado pelo celular pode substituir o `dados.json` sem conversão.
- O celular importa o `dados.json` do computador como ele está.

```json
{
  "versao": 1,
  "fluxoPadrao": ["Protocolo", "Análise", "Ajustes", "Assinatura", "Fim"],
  "config": { "autostart": true, "tela": "principal" },
  "postits": [
    {
      "id": "pmxouc6wz4sp5c",
      "titulo": "12.345/2026",
      "subtitulo": "1º Termo Aditivo ao Contrato 018/2026",
      "data": "2026-12-15",
      "cor": "#ffe873",
      "etapas": [
        { "id": "emxouc6wz0unzr", "nome": "Protocolo" },
        { "id": "emxouc6wz14mz5", "nome": "Jurídico" }
      ],
      "atual": "emxouc6wz14mz5",
      "tramite": "Em análise no Jurídico",
      "grupo": "gmxq1a2b3c",
      "marcadores": ["m-urgente"],
      "fixado": null
    }
  ],
  "grupos": [
    { "id": "gmxq1a2b3c", "nome": "Contratos 2026", "cor": "#5aa9e6", "recolhido": false }
  ],
  "marcadores": [
    { "id": "m-urgente", "nome": "Urgente", "cor": "#e03131" },
    { "id": "m-prazo", "nome": "Prazo", "cor": "#f08c00" }
  ]
}
```

| Campo | Significado |
|---|---|
| `titulo` | número do processo |
| `subtitulo` | instrumento (aparece como “Instrumento” nos dois programas) |
| `data` | `aaaa-mm-dd`, data da última mudança |
| `cor` | `#rrggbb` |
| `etapas[].id` | identificador da etapa |
| `atual` | `id` da etapa atual, ou `null` |
| `fixado`, `config` | usados só pelo computador; o celular guarda e devolve sem mexer |
| `fluxoPadrao` | etapas do fluxo padrão: post-its novos começam com elas |
| `grupos` | pastas: `nome`, `cor` da fita (`#rrggbb`) e `recolhido` |
| `marcadores` | bandeirinhas: `nome` (até 30 letras) e `cor`. Sem a chave no arquivo, valem as 5 padrão (Urgente, Prazo, Aguardando, Importante, Revisar) |
| `grupo` | `id` da pasta do post-it, ou `null` |
| `marcadores` (no post-it) | `id`s das bandeirinhas coladas nele |

As regras são as mesmas do computador: um `grupo` que não existe vira `null`, e
marcadores repetidos ou inexistentes saem do post-it.

### Campos da sincronização pelo Google Drive

O arquivo local também guarda os campos que a sincronização usa (a regra completa fica
na `SINCRONIZACAO.md` do programa do computador). Todos os tempos são em milissegundos
desde 1970 (UTC).

| Campo | Significado |
|---|---|
| `mod` (post-it, pasta, marcador) | quando o item mudou pela última vez, neste aparelho ou noutro |
| `fluxoMod` | quando o `fluxoPadrao` mudou |
| `apagados` | `id → quando foi apagado`, para post-its, pastas e marcadores. Entradas com mais de 90 dias saem |
| `ordemMod` | `{ "postits", "grupos", "marcadores" }`: quando a ordem de cada lista foi mudada |

- `apagados` e `ordemMod` só aparecem quando têm algo. Um arquivo sem eles volta igual.
- O celular marca as mudanças sozinho a cada gravação, comparando com o que estava no
  arquivo: item novo ou diferente ganha `mod`, item que sumiu vai para `apagados`.
  Mudar só o `fixado` não conta.
- Na primeira abertura da versão com sincronização, o que não tem `mod` recebe a data
  do arquivo local.

O arquivo do Drive (`postits-sync.json`) é este mesmo formato sem `config` e sem `fixado`,
que são de cada aparelho.

## Como o celular importa

- **Mesclar:**
  - Um post-it do arquivo que já existe no celular é trocado pelo do arquivo.
    "Já existe" quer dizer mesmo `id` ou, se o id não bater, mesmo número de processo.
  - Pastas e marcadores seguem a mesma regra, pelo `id` ou pelo nome. Os post-its que
    só existiam no celular passam a apontar para a pasta e os marcadores do arquivo.
  - O fluxo padrão do arquivo vale, se o arquivo trouxer um.
  - Os que não existem são acrescentados no fim.
  - Os demais ficam como estão.
  - Os widgets continuam apontando para o processo e para a pasta certos.
- **Substituir:** fica só o que veio no arquivo. O que um arquivo antigo não trouxer
  (marcadores, fluxo padrão) continua o do celular.

## Leitura tolerante

Para arquivos de outras origens, o app também aceita:

- a lista solta na raiz (`[ {...}, {...} ]`);
- as chaves `notas`, `items` ou `processos` no lugar de `postits`;
- `numero` / `number` / `title` no lugar de `titulo`;
- etapas como texto simples (`["Protocolo", "Ajustes"]`);
- etapa atual por índice (`"etapaAtual": 2`) ou por nome (`"atual": "Ajustes"`);
- `"atual": true` dentro da etapa;
- datas `dd/mm/aaaa` ou `dd/mm`;
- cor sem `#` ou com 3 dígitos.
