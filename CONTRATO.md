# Contrato da API: app do celular-robô ↔ Cassimídia Creator

Versão 1 (28/12/2026). Os dois lados seguem este arquivo. Se mudar algo, mude aqui primeiro.

- Servidor: `https://app.cassimirocurty.tech`
- Tudo é JSON (`Content-Type: application/json`), UTF-8 e horário ISO 8601 com fuso.
- Toda resposta de erro tem o mesmo formato do resto do site:
  `{ "erro": "codigo_curto", "message": "texto simples em português", "o_que_tentar": "o que fazer" }`.

## Dois tipos de acesso

| Quem chama | Prefixo | Como se identifica |
|---|---|---|
| Site (pessoa logada) | `/api/celulares/...` | `Authorization: Bearer <token da sessão do site>` (o mesmo de hoje) |
| App do celular | `/api/app-celular/...` | `Authorization: Bearer <token_aparelho>`, recebido no pareamento |

O `token_aparelho` começa com `cel_` e tem 48 caracteres. O app guarda o token só no armazenamento cifrado do Android (EncryptedSharedPreferences). O servidor guarda apenas o hash SHA-256 do token, nunca o token em texto. Token errado, apagado ou de aparelho despareado dá 401 `aparelho_nao_pareado`: nesse caso o app volta para a tela de parear.

## Pareamento (código de 6 dígitos)

1. No site, a pessoa clica em **Parear celular**. O site chama `POST /api/celulares/parear/codigo` e mostra o código.
2. No app, a pessoa digita o código. O app chama `POST /api/app-celular/parear`.
3. O código vale 10 minutos e serve uma vez só. Depois de 5 tentativas erradas pelo mesmo IP, espera 15 minutos.

### POST /api/celulares/parear/codigo (site)
Resposta 201:
```json
{ "codigo": "482913", "expira_em": "2026-12-28T15:40:00-03:00" }
```

### POST /api/app-celular/parear (app, sem token)
Pedido:
```json
{ "codigo": "482913", "nome": "Celular 01", "modelo": "Samsung A15", "android": "14", "versao_app": "1.0.0" }
```
Resposta 201:
```json
{ "aparelho_id": "uuid", "token": "cel_xxxxxxxx...", "intervalo_sinal_s": 60 }
```
Erros:
- 400 `codigo_invalido`: código errado ou vencido;
- 429 `muitas_tentativas`.

## Sinal de vida (online/offline)

### POST /api/app-celular/sinal (app)
O app manda o sinal a cada `intervalo_sinal_s` segundos (60). Para o site, o aparelho fica **online** se o último sinal tem menos de 3 minutos.

O app descobre o país da própria internet (consulta de IP público) e manda em `pais`, no padrão ISO-3166 de 2 letras e em minúsculas. O site desenha a bandeira a partir dele.

Pedido:
```json
{ "bateria": 87, "carregando": true, "rede": "wifi", "pais": "br", "ip_publico": "189.0.0.1", "versao_app": "1.0.0",
  "contas": [ { "rede": "instagram", "usuario": "achadinhos_da_erikaa_" } ] }
```
- `contas`: as contas logadas nos apps daquele celular. É opcional: o app manda quando a lista mudar.

Resposta 200:
```json
{ "ok": true, "pausado": false, "agora": "2026-12-28T15:31:02-03:00" }
```
- `pausado: true` = a pessoa pausou este celular no site. O app não pega tarefas, mas continua mandando o sinal.

## Fila de tarefas

O tipo da versão 1 é `instagram_story_link`. Os outros já estão reservados:
- `instagram_story`, `instagram_reels`;
- `tiktok_video`, `kwai_video`;
- `shopee_video`, `mercadolivre_clip`.

Situações (status) de uma tarefa:

`na_fila` → `pega` (o app pegou) → `fazendo` → `feita` | `erro` | `cancelada`

### POST /api/app-celular/proxima (app)
O app pede a próxima tarefa. O servidor só entrega se:
- o celular não está pausado;
- já passou o intervalo sorteado desde a última tarefa do aparelho (entre `intervalo_min_s` e `intervalo_max_s`);
- a conta não bateu o `limite_dia`;
- o horário da tarefa (`quando`) já chegou.

A tarefa fica `pega` por 10 minutos. Sem progresso nesse tempo, ela volta para `na_fila` e conta uma tentativa. Depois de 3 tentativas, vira `erro`.

Resposta 200 com tarefa:
```json
{
  "tarefa": {
    "id": "uuid",
    "tipo": "instagram_story_link",
    "conta": { "rede": "instagram", "usuario": "achadinhos_da_erikaa_" },
    "midia": { "url": "https://.../arquivo.mp4?assinatura", "tipo": "video", "nome": "story.mp4", "bytes": 4812331 },
    "link": "https://s.shopee.com.br/abc",
    "texto_adesivo": "Compre aqui",
    "posicao_adesivo": "baixo_centro",
    "tentativa": 1
  },
  "espera_s": 0
}
```
Resposta 200 sem tarefa:
```json
{ "tarefa": null, "espera_s": 45, "motivo": "intervalo" }
```
- `motivo` pode ser: `vazia`, `intervalo`, `limite_dia`, `pausado`, `fora_do_horario`.
- O app espera `espera_s` segundos antes de pedir de novo. O mínimo é 15 s.
- A `midia.url` é assinada e vale 30 minutos.

### POST /api/app-celular/tarefas/:id/progresso (app)
```json
{ "etapa": "baixando_midia" }
```
Etapas possíveis:
- `baixando_midia`, `abrindo_app`, `trocando_conta`, `escolhendo_midia`;
- `adesivo_link`, `publicando`, `conferindo`.

Resposta 200 `{ "ok": true, "cancelada": false }`. Se vier `cancelada: true`, o app para e volta para a tela inicial do Instagram.

### POST /api/app-celular/tarefas/:id/concluir (app)
```json
{ "print_jpeg_base64": "/9j/4AAQ...", "detalhes": { "duracao_s": 74 } }
```
- O print vai em JPEG, com até 1,5 MB depois do base64 (qualidade 70, lado maior até 1280 px).

Resposta 200 `{ "ok": true }`.

### POST /api/app-celular/tarefas/:id/erro (app)
```json
{ "motivo": "Não achei o botão do adesivo de link.", "etapa": "adesivo_link", "codigo": "botao_nao_achado",
  "print_jpeg_base64": "/9j/4AAQ...", "pode_tentar_de_novo": true }
```
- Com `pode_tentar_de_novo: true` e menos de 3 tentativas, a tarefa volta para `na_fila`; sem isso, vira `erro`.
- Códigos sugeridos:
  - `botao_nao_achado`, `conta_nao_logada`, `midia_falhou`;
  - `sem_internet`, `instagram_bloqueou`, `link_recusado`, `outro`.

Resposta 200 `{ "ok": true, "volta_para_fila": true }`.

Regra do story com link: o story só pode ser publicado se o link entrar. Se o adesivo de link não puder ser colocado, o app **não publica**: ele manda `/erro` com `codigo: "link_recusado"` ou `"botao_nao_achado"`.

## Achar botão com IA de visão

Use quando o app não acha o botão pelo nome escrito (acessibilidade). Primeiro procure pelo texto; peça à IA só se não achar.

### POST /api/app-celular/achar-botao (app)
Pedido:
```json
{ "tarefa_id": "uuid (opcional)", "print_jpeg_base64": "/9j/4AAQ...", "descricao_do_botao": "adesivo de link na barra de adesivos" }
```
Resposta 200 (achou):
```json
{ "achou": true, "x": 540, "y": 2010, "confianca": 0.86 }
```
Resposta 200 (não achou ou sem IA):
```json
{ "achou": false, "motivo": "Nenhuma IA de visão conectada. Conecte uma IA (Claude, ChatGPT ou Gemini) em Conectar suas IAs." }
```
- `x` e `y` são o centro do botão em pixels do print enviado, com a origem no canto de cima à esquerda. Se o print foi reduzido, o app converte para o tamanho real da tela.
- Toque só com `confianca` ≥ 0,6. Abaixo disso, mande `/erro` com `codigo: "botao_nao_achado"` e o print.
- O limite é de 30 buscas por hora por celular. Passou dele: 429 `limite_visao`.
- A IA usada é a que o dono conectou em **Conectar suas IAs**, na ordem Claude, ChatGPT, Gemini. Sem nenhuma, a resposta é `achou: false`.

## Atualização do app

### GET /api/app-celular/versao (app; o token é opcional)
Resposta 200:
```json
{ "versao": "1.0.1", "codigo": 2, "url_apk": "https://.../cassimidia-celular-1.0.1.apk", "sha256": "64 letras hex" }
```
- O app compara `codigo` com o próprio `versionCode`. Se for maior, baixa o APK, confere o SHA-256 e só instala se bater.
- Sem versão cadastrada: 404 `sem_versao`. Nesse caso o app segue com a versão que tem.
- Quem cadastra é o dono, no Painel do dono, ou no servidor pelas variáveis `CEL_APP_VERSAO`, `CEL_APP_CODIGO`, `CEL_APP_URL_APK` (https) e `CEL_APP_SHA256`.

## Rotas do site (tela "Celulares")

| Método e rota | Faz | Resposta |
|---|---|---|
| `GET /api/celulares` | lista os aparelhos | `{ aparelhos: [ { id, nome, modelo, android, versao_app, status: "online"\|"offline", ultimo_sinal, pais, bateria, carregando, rede, pausado, intervalo_min_s, intervalo_max_s, limite_dia, contas: [...], hoje: { feitas, erros }, na_fila } ] }` |
| `PATCH /api/celulares/:id` | muda `nome`, `pausado`, `intervalo_min_s` (30–3600), `intervalo_max_s` (≥ min, até 7200), `limite_dia` (1–200) | o aparelho |
| `DELETE /api/celulares/:id` | despareia (o token deixa de valer; as tarefas `na_fila` viram `cancelada`) | `{ ok: true }` |
| `POST /api/celulares/:id/tarefas` | cria uma tarefa `{ tipo, conta: { rede, usuario }, media_item_id \| midia_url, link, texto_adesivo, quando? }` | 201 a tarefa |
| `GET /api/celulares/tarefas?aparelho_id=&status=&limite=` | fila e histórico (mais novos primeiro, até 100) | `{ tarefas: [ { id, aparelho_id, tipo, conta, link, status, etapa, tentativa, quando, pega_em, feita_em, erro, tem_print } ] }` |
| `POST /api/celulares/tarefas/:id/cancelar` | cancela uma tarefa `na_fila` ou `pega` | a tarefa |
| `GET /api/celulares/tarefas/:id/print` | a imagem do print (`image/jpeg`) | binário |

- Padrões de cada aparelho novo: `intervalo_min_s` 60, `intervalo_max_s` 180 e `limite_dia` 20 por conta.
- Tarefa de outro usuário responde 404, como no resto do site.
