# Postar com produto afiliado pelo celular (reservado, ainda não feito)

Estes fluxos já têm o **tipo de tarefa reservado** no app (`fluxos/Fluxo.kt`). Por enquanto, cada um responde `/erro` com "ainda não está pronto" e `pode_tentar_de_novo: false`, sem postar nada.

O passo a passo abaixo é o **provável**. Ele precisa ser conferido no celular, tela por tela, antes de programar. Os botões serão achados pelo nome escrito (PT/EN), com o plano B do print + IA.

## Campos comuns da tarefa (além dos do CONTRATO.md)
```json
{
  "tipo": "shopee_video_produto",
  "conta": { "rede": "shopee", "usuario": "..." },
  "midia": { "url": "https://...mp4", "tipo": "video" },
  "legenda": "texto do post com #hashtags",
  "produtos": [ { "link": "https://s.shopee.com.br/abc", "id": "123456789", "texto": "Fone bluetooth" } ]
}
```
- `produtos[].link`: o link do produto **como vem**, link curto inclusive. O robô cola esse texto, sem trocar nada.
- `produtos[].id`: o id do produto na loja, quando o site souber. Ajuda a achar o produto certo na busca do app.
- `produtos[].texto`: o nome ou o texto do produto, usado para a busca e para conferir se marcou o certo.
- Quando todo fluxo termina, antes de publicar, ele confere se **todos os produtos entraram**. Se algum não entrar, **não publica** e manda `/erro` com `codigo: "link_recusado"`.

---

## 1. Shopee Vídeo com produto: `shopee_video_produto`
- App: `com.shopee.br`. Limite: até **6 produtos** por vídeo.
1. Baixa o vídeo para a galeria.
2. Abre a Shopee na conta certa: **Eu** › nome da conta.
3. **Shopee Vídeo** › **+** (Criar) › **Galeria** › escolhe o vídeo mais novo › **Avançar**.
4. **Adicionar produtos** (ou **Produtos**) › aba **Afiliados** / **Meus links**.
5. Para cada produto (até 6), cola o link ou busca pelo `texto`/`id` › marca o certo › **Adicionar**.
6. **Confirmar** › cola a `legenda` › **Publicar**.
7. Confere em **Eu › Meus vídeos**, tira o print e avisa o site.

## 2. Mercado Livre Clips com produto: `mercadolivre_clip_produto`
- App: `com.mercadolibre`, no perfil de criador/afiliado (Programa de Afiliados e Criadores).
1. Baixa o vídeo.
2. Abre o Mercado Livre › **Você** › **Afiliados e Criadores** / **Clips**.
3. **Criar clip** › **Galeria** › vídeo mais novo › **Avançar**.
4. **Adicionar produto** › cola o link do produto ou busca pelo `texto`/`id` › escolhe › **Adicionar**.
5. Escreve a `legenda` › **Publicar**.
6. Confere, tira o print e avisa o site.

## 3. TikTok com produto na vitrine (TikTok Shop): `tiktok_video_produto`
- Apps: `com.zhiliaoapp.musically` ou `com.ss.android.ugc.trill`, numa conta com TikTok Shop de afiliado.
- **Lembrar o produto:** o site manda junto o produto que o vídeo já usou antes. Se o mesmo `media_item_id` for postado de novo, o site repete os `produtos`. O app não guarda nada.
1. Baixa o vídeo.
2. Abre o TikTok na conta certa: **Perfil** › nome no topo › troca de conta.
3. **+** › **Galeria** › vídeo mais novo › **Avançar**.
4. Na tela de publicar: **Adicionar link** › **Produtos** (TikTok Shop).
5. Na **vitrine** ou em **Adicionar produtos**, cola o link curto **como vem** ou busca pelo `texto`/`id` › **Adicionar**. Se pedir, ajusta o nome do produto (`texto`).
6. Cola a `legenda` › **Publicar**.
7. Confere no perfil (o vídeo com o carrinho laranja), tira o print e avisa o site.

## 4. Reels do Instagram com produto: `instagram_reels_produto`
- App: `com.instagram.android`, numa conta com loja ou afiliado aprovado. No computador **não aparece** a opção de marcar produto.
1. Baixa o vídeo.
2. Abre o Instagram na conta certa.
3. **+** › **Reel** › vídeo mais novo › **Avançar** › **Avançar**.
4. **Marcar produtos** (ou **Marcar pessoas** › **Produtos**) › busca pelo `texto`/`id` › escolhe › **Concluído**.
5. Cola a `legenda`. Sem marcação de produto disponível, o link vai no 1º comentário, como no robô do PC.
6. **Compartilhar** › confere, tira o print e avisa o site.

## 5. YouTube Shorts com produto (YouTube Shopping): `youtube_shorts_produto`
- App: `com.google.android.youtube`, num canal com YouTube Shopping / afiliados aprovado.
1. Baixa o vídeo (vertical, até 60 s).
2. Abre o YouTube no canal certo (foto do perfil › **Trocar de conta**).
3. **+** › **Criar um Short** › **Galeria** › vídeo mais novo › **Avançar**.
4. **Adicionar detalhes**: título com `#Shorts` › **Produtos** › **Adicionar produtos** › busca pelo `texto`/`id` › **Concluído**.
5. Escolhe a visibilidade › **Enviar Short**.
6. Confere em **Seus vídeos**, tira o print e avisa o site.

## 6. Reel do Facebook com link de afiliado: `facebook_reel_afiliado`
- A **API oficial não tem** esse campo: só existem description, title, place e privacy. Por isso vai pelo app (`com.facebook.katana`) ou pelo navegador.
1. Baixa o vídeo.
2. Abre o Facebook no perfil ou na página certa (menu › **trocar para a página**).
3. **Reel** › **Criar** › vídeo mais novo › **Avançar**.
4. **Adicionar ligação de afiliados** (banner de afiliado) › cola o `link` **como vem** › **Salvar**.
5. Cola a `legenda` › **Compartilhar agora**.
6. Confere, tira o print e avisa o site.
- Se o banner de afiliado não aparecer na conta, o site pode mandar o link no 1º comentário pela rota normal do robô do PC.

---

## O que o site precisa aceitar (tipos novos)
- `shopee_video_produto`, `mercadolivre_clip_produto`, `tiktok_video_produto`;
- `instagram_reels_produto`, `youtube_shorts_produto`, `facebook_reel_afiliado`.
- Campos novos na tarefa: `legenda` (texto) e `produtos` (lista de `{link, id, texto}`; na Shopee, até 6).
- Regra: com produto que não entrou, não publica (`/erro` com `link_recusado`).
- Novas redes em `conta.rede`: `shopee`, `mercadolivre`, `tiktok`, `youtube`, `facebook`.

---

## 0.3.0 — Shopee Vídeo e ML Clips de verdade: `shopee_video_post` e `ml_clips_post`
Código: `fluxos/LojaVideoPost.kt` (os nomes dos botões de cada app ficam em `SHOPEE` e `MERCADO_LIVRE`).
O site cria essas tarefas pelos menus **SHOPEE VÍDEO** e **MERCADO LIVRE CLIPS** (rotas `/api/celular-lojas/*`).

Campos a mais na tarefa (`/proxima`): `legenda`, `produtos: [{link, id, texto}]` (1 produto), `app`
e **`mapear_primeiro`** (true enquanto o dono não liberou a conta; se faltar, o app trata como true).

### Modo "mapear primeiro" (1ª vez de cada conta)
- Faz todos os passos e manda o print + árvore de cada um: `POST /api/app-celular/tarefas/:id/passo`
  `{ passo, nome, pacote, largura, altura, arvore, print_jpeg_base64 }` → `{ ok, cancelada }`.
- Para ANTES de publicar, descarta e responde `/erro` com `codigo: "mapeado_conferir"`, `pode_tentar_de_novo: false`.
- Nunca toca em botão de publicar (lista `PUBLICAR`) e não usa o plano B da IA nesse modo.
- O dono vê as fotos em **Agendados e enviados › Ver as fotos do teste** e toca em **Liberar**: a conta
  fica `roteiro_ok` e a tarefa volta para a fila, agora sem `mapear_primeiro`.

### Etapas e códigos novos
Etapas: `abrindo_criador`, `legenda`, `vinculando_produto`, `mapeando` (além das antigas).
Códigos de erro: `mapeado_conferir`, `produto_nao_vinculado`, `app_bloqueou`, `conta_limitada`.

### Falta testar num celular real (ainda NÃO foi testado)
1. Instalar o APK 0.3.0, parear, ligar uma conta Shopee e uma ML no site e mandar 1 post de cada (vai ser teste).
2. Conferir as fotos: se algum passo veio `_nao_achado`, trocar os nomes dos botões em `SHOPEE` / `MERCADO_LIVRE`.
3. Shopee: confirmar onde fica o criador de vídeo (aba Vídeo › câmera/+) e a tela de vincular produto por link de afiliado.
4. ML: confirmar o caminho Você › Afiliados e Criadores › Clips › Criar clip (pode exigir conta de criador aprovada).
5. Conferir se o campo de colar o link aceita o link curto (s.shopee.com.br / meli.la) e qual texto prova que o produto entrou.
6. Só depois liberar e fazer 1 post real por conta, olhando o celular.
