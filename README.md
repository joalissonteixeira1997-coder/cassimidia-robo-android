# Cassimídia Robô (app do celular Android)

É o robô que fica no celular e posta o que a API não deixa, começando pelo **story com link no Instagram**.
Depois vêm o Kwai, o TikTok com produto na vitrine e o Shopee Vídeo. Cada celular usa a própria internet (chip ou Wi-Fi).

O app não pede senha de rede social nenhuma. Você entra nas contas pelo próprio app do Instagram no celular, uma vez só. O robô só toca nos botões, igual a uma pessoa.

---

## 1. Gerar o arquivo de instalação (APK)
Escolha um dos dois jeitos.

**Jeito fácil: GitHub (não instala nada no PC)**
1. Ponha esta pasta `android` num repositório **privado** do GitHub.
2. Abra a aba **Actions** › **Gerar APK** › **Run workflow**.
3. Espere uns 5 minutos. Em **Artifacts**, baixe o `cassimidia-robo-apk`. Dentro dele está o `app-debug.apk` (ou o `app-release.apk`, se a chave estiver configurada).

**Jeito do PC: Android Studio**
1. Instale o Android Studio (grátis).
2. Clique em **Open** e escolha esta pasta `android`. Ele baixa o que falta sozinho.
3. Use o menu **Build › Build APK(s)**.

> **Chave de assinatura:** a atualização sozinha só funciona se toda versão sair com a **mesma chave**. Guarde o arquivo `.jks` e as senhas fora do projeto, nunca no GitHub aberto. No GitHub, eles ficam em **Settings › Secrets**: `CC_KEYSTORE_B64`, `CC_KEYSTORE_SENHA` e `CC_KEY_SENHA`.

## 2. Instalar no celular
1. Mande o APK para o celular (WhatsApp para você mesmo, Drive ou cabo).
2. Toque no arquivo. Se o celular perguntar, permita **instalar apps desta fonte** e toque em **Instalar**.
3. Abra o **Cassimídia Robô**.

## 3. Conectar ao site (sem senha)
1. No site, abra **Celulares › Parear celular**. Aparece um código de 6 números, que vale 10 minutos.
2. No app, digite o código e toque em **Conectar**.

## 4. Deixar tudo verde (uma vez só)
1. **Acessibilidade do robô** › **Ligar** › procure "Cassimídia Robô" › ligue. São os "dedos" do robô.
2. **Instalar atualizações sozinho** › **Permitir**. Assim o robô se atualiza sem você fazer nada.
3. **Bateria sem restrição** › **Permitir**. Assim o celular não desliga o robô.
4. Toque em **Ligar o robô**. Ele fica na notificação e liga sozinho quando o celular reinicia.

## 5. Antes da primeira tarefa
- Abra o **Instagram** no celular e entre em todas as contas que vão postar stories. O app troca de conta sozinho.
- Deixe o celular no carregador e com a tela sem senha, ou com o bloqueio desligado enquanto o robô trabalha.

## Como o robô posta um story com link
1. Recebe a tarefa do site: conta, foto ou vídeo, link e horário.
2. Baixa a mídia para a galeria.
3. Abre o Instagram na conta certa.
4. Toca em **Seu story** e escolhe a mídia mais nova.
5. Toca nas figurinhas e escolhe **LINK**.
6. Cola o link e o texto, e toca em **Concluído**.
7. Põe o adesivo embaixo, no centro.
8. Publica em **Seu story**.
9. Confere, tira um print e avisa o site (deu certo ou deu erro).
10. Espera o intervalo que o site manda (padrão de **1 a 3 minutos**) antes do próximo, para não parecer robô.

Os botões são achados pelo **nome escrito** (em português ou inglês). Se o Instagram mudar o botão, entra o **plano B**: o robô manda o print para a IA do site, que diz onde tocar.

## Próximos fluxos: postar com produto afiliado (reservados)
Já têm o tipo de tarefa reservado e o passo a passo provável em `FLUXOS_PRODUTO.md`:
- Shopee Vídeo com até 6 produtos (`shopee_video_produto`);
- Mercado Livre Clips (`mercadolivre_clip_produto`);
- TikTok Shop com produto na vitrine, link curto colado como vem e o mesmo produto quando o vídeo for repostado (`tiktok_video_produto`);
- Reels do Instagram com produto (`instagram_reels_produto`);
- YouTube Shorts com produto do YouTube Shopping (`youtube_shorts_produto`);
- Reel do Facebook com link de afiliado, que só sai pelo app ou pelo navegador porque a API não tem (`facebook_reel_afiliado`).

Por enquanto, o robô recusa esses tipos com o aviso "ainda não está pronto" e não posta nada.

## Arquivos
- `app/src/main/java/tech/cassimirocurty/robo/`
  - `MainActivity.kt`: a tela
  - `RoboService.kt`: a fila e o intervalo
  - `acessibilidade/RoboAcessibilidade.kt`: achar e tocar nos botões, e tirar o print
  - `acessibilidade/Dedos.kt`: o plano B com a IA
  - `fluxos/InstagramStoryLink.kt`: o passo a passo do story com link
  - `fluxos/EmBreve.kt`: os tipos reservados (Kwai, TikTok, Shopee, Mercado Livre, Reels e story sem link)
  - `midia/Galeria.kt`: baixar a mídia para a galeria
  - `atualizacao/`: atualização sozinha, com conferência do SHA-256
- `FLUXOS_PRODUTO.md`: campos e passo a passo dos fluxos com produto afiliado.
- `API.md`: resumo das rotas que o app usa. O contrato oficial é o `CONTRATO.md`.

## Limites que você precisa saber
- **Print da tela** só funciona do Android 11 em diante. No 8 ao 10, o robô posta normal, mas não manda o print nem usa o plano B.
- Na **primeira atualização** o Android pode pedir para confirmar. O robô toca em "Atualizar" sozinho. Do Android 12 em diante, as próximas atualizações instalam sem perguntar.
- A Google Play não aceita apps assim. A instalação é pelo APK, como o robô do PC.
