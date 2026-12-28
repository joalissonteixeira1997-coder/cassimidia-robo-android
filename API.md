# Rotas do site que o app usa

O contrato oficial é o **`CONTRATO.md` (versão 1)**, que também está nesta pasta (cópia de `../CONTRATO.md`): o app segue esse arquivo.
Se precisar mudar alguma coisa, mude primeiro lá.

Em resumo, todas as rotas ficam em `https://app.cassimirocurty.tech/api/app-celular/...` e usam `Authorization: Bearer cel_...`. A única exceção é `parear`, que não leva token.

| O app chama | Quando | Arquivo do app |
|---|---|---|
| `POST /parear` `{codigo, nome, modelo, android, versao_app}` | tela de conectar | `MainActivity.kt` → `SiteApi.parear` |
| `POST /sinal` `{bateria, carregando, rede, pais, ip_publico, versao_app}` | a cada `intervalo_sinal_s` (60 s) | `RoboService.kt` |
| `POST /proxima` | sem tarefa: espera `espera_s` (mínimo 15 s) | `RoboService.kt` |
| `POST /tarefas/:id/progresso` `{etapa}` | a cada etapa; se vier `cancelada: true`, para | `RoboService.kt` + fluxos |
| `POST /tarefas/:id/concluir` `{print_jpeg_base64, detalhes:{duracao_s}}` | deu certo | `RoboService.kt` |
| `POST /tarefas/:id/erro` `{motivo, etapa, codigo, print_jpeg_base64, pode_tentar_de_novo}` | deu erro | `RoboService.kt` |
| `POST /achar-botao` `{print_jpeg_base64, procurar, largura, altura}` → `{achou, x, y}` | plano B (IA de visão) | `acessibilidade/Dedos.kt` |
| `GET /versao` → `{versao_code, versao_nome, apk_url, sha256}` | de 6 em 6 horas | `atualizacao/Atualizador.kt` |

As duas últimas, `achar-botao` e `versao`, são as únicas que o CONTRATO.md v1 ainda não descrevia. Elas foram pedidas ao site com estes mesmos nomes.

## Detalhes do lado do app
- **Etapas** mandadas em `progresso`:
  - `baixando_midia`, `abrindo_app`, `trocando_conta`;
  - `escolhendo_midia`, `adesivo_link`, `publicando`, `conferindo`.
- **Códigos de erro** que o app usa:
  - `botao_nao_achado`, `conta_nao_logada`, `midia_falhou`;
  - `sem_internet`, `link_recusado`, `outro`.
- **Regra do story com link:** se o adesivo de link não entrar, o app descarta o story sem publicar e manda `/erro` com `link_recusado` ou `botao_nao_achado`.
- **Print:** JPEG com qualidade 70 e lado maior até 1280 px, em base64. Só existe do Android 11 em diante; no 8 ao 10, o campo vai sem print.
- **País da internet:** o app consulta `https://ipinfo.io/json` uma vez por hora e manda `pais` (2 letras, minúsculas) e `ip_publico`. Se a consulta falhar, o sinal vai sem esses campos.
- **Token:** fica cifrado com uma chave do Android Keystore (AES-GCM), no mesmo nível do EncryptedSharedPreferences, sem biblioteca de fora. Se o site responder 401, o app apaga o token e volta para a tela de parear.
- **Intervalo entre posts:** quem decide é o site (`espera_s`, entre `intervalo_min_s` e `intervalo_max_s`, padrão de 60 a 180 s). O app não sorteia intervalo nenhum.
- **Tipos de tarefa:**
  - `instagram_story_link` está pronto;
  - `instagram_story`, `instagram_reels`, `tiktok_video`, `kwai_video`, `shopee_video` e `mercadolivre_clip`, e os com produto afiliado de `FLUXOS_PRODUTO.md` (`shopee_video_produto`, `mercadolivre_clip_produto`, `tiktok_video_produto`, `instagram_reels_produto`, `youtube_shorts_produto` e `facebook_reel_afiliado`), respondem `/erro` com `pode_tentar_de_novo: false` e a mensagem "ainda não está pronto nesta versão".
