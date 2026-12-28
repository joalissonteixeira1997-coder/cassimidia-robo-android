package tech.cassimirocurty.robo.fluxos

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import tech.cassimirocurty.robo.Registro
import tech.cassimirocurty.robo.acessibilidade.Dedos
import tech.cassimirocurty.robo.acessibilidade.RoboAcessibilidade
import tech.cassimirocurty.robo.rede.SiteApi
import java.text.Normalizer

/**
 * MODO MAPEAR (tarefa "mapear_app", campo "app").
 * Abre o app da rede e, em cada tela, manda ao site o print (JPEG) e a árvore de
 * acessibilidade resumida. Segue um roteiro SEGURO: tela de criar → escolher mídia →
 * adicionar produto/link → volta e descarta. Depois de cada passo PARA e espera o
 * comando do site (proximo, tocar, voltar, tudo, parar).
 *
 * REGRA DE OURO: nada é publicado. Botões de publicar/postar/compartilhar/enviar
 * nunca são tocados, nem por comando do site.
 */
class MapearApp : Fluxo {
    override val tipo = "mapear_app"

    private data class Passo(val nome: String, val alvos: List<String>, val miniatura: Boolean = false)

    companion object {
        val PACOTES = mapOf(
            "instagram" to "com.instagram.android",
            "shopee" to "com.shopee.br",
            "mercadolivre" to "com.mercadolibre",
            "tiktok" to "com.zhiliaoapp.musically",
            "youtube" to "com.google.android.youtube",
            "facebook" to "com.facebook.katana",
            "kwai" to "com.kwai.video",
        )

        // Igual (sem acento, minúsculo) = proibido.
        private val PROIBIDO_IGUAL = setOf(
            "publicar", "postar", "compartilhar", "share", "post", "publish", "enviar", "send",
            "seu story", "your story", "seus stories", "melhores amigos", "close friends",
            "ir ao vivo", "go live", "transmitir", "upload", "fazer upload", "carregar",
            "postar agora", "publicar agora", "compartilhar agora", "share now", "post now",
        )
        // Contém = proibido.
        private val PROIBIDO_CONTEM = listOf(
            "publicar agora", "postar agora", "compartilhar agora", "compartilhar no", "compartilhar com",
            "share to", "share now", "post now", "enviar short", "upload short", "fazer upload do",
            "publicar video", "postar video agora", "ao vivo", "go live", "seu story", "your story",
            "melhores amigos", "close friends", "publicar reel", "share reel", "pagar", "comprar",
        )

        fun normalizar(s: CharSequence?): String {
            if (s == null) return ""
            return Normalizer.normalize(s.toString(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase().trim()
        }

        /** true = este botão pode publicar/gastar: o modo mapear NUNCA toca nele. */
        fun perigoso(n: AccessibilityNodeInfo?): Boolean {
            if (n == null) return true
            val campos = listOf(normalizar(n.text), normalizar(n.contentDescription)).filter { it.isNotEmpty() }
            return campos.any { c -> c in PROIBIDO_IGUAL || PROIBIDO_CONTEM.any { c.contains(it) } }
        }
    }

    private val avancar = Passo("avancar", listOf("Avançar", "Próximo", "Seguinte", "Next", "Continuar"))

    private fun roteiro(app: String): List<Passo> = when (app) {
        "instagram" -> listOf(
            Passo("tela_criar", listOf("Criar", "Create", "Nova publicação", "New post")),
            Passo("escolher_midia", emptyList(), miniatura = true),
            avancar,
            Passo("produto_link", listOf("Adesivos", "Stickers", "Marcar produtos", "Tag products", "Link")),
        )
        "shopee" -> listOf(
            Passo("aba_video", listOf("Shopee Vídeo", "Vídeo", "Video")),
            Passo("tela_criar", listOf("Criar", "Create", "Câmera", "Camera", "Postar vídeo", "Gravar")),
            Passo("escolher_midia", listOf("Galeria", "Álbum", "Album")),
            Passo("miniatura", emptyList(), miniatura = true),
            avancar,
            Passo("produto_link", listOf("Adicionar produto", "Add product", "Vincular produto", "Produtos", "Produto")),
        )
        "mercadolivre" -> listOf(
            Passo("aba_clips", listOf("Clips", "Afiliados")),
            Passo("tela_criar", listOf("Criar clip", "Criar", "Gravar", "Create")),
            Passo("escolher_midia", listOf("Galeria", "Álbum", "Album")),
            Passo("miniatura", emptyList(), miniatura = true),
            avancar,
            Passo("produto_link", listOf("Adicionar produto", "Vincular produto", "Produtos", "Link")),
        )
        "tiktok" -> listOf(
            Passo("tela_criar", listOf("Criar", "Create")),
            Passo("escolher_midia", listOf("Galeria", "Álbum", "Album", "Gallery")),
            Passo("miniatura", emptyList(), miniatura = true),
            avancar,
            avancar.copy(nome = "avancar_2"),
            Passo("produto_link", listOf("Adicionar link", "Add link", "Adicionar produto", "Add product", "Produtos")),
        )
        "youtube" -> listOf(
            Passo("tela_criar", listOf("Criar", "Create")),
            Passo("criar_short", listOf("Criar um Short", "Create a Short", "Short")),
            Passo("escolher_midia", listOf("Galeria", "Gallery", "Adicionar", "Add")),
            Passo("miniatura", emptyList(), miniatura = true),
            avancar,
            Passo("produto_link", listOf("Produtos", "Adicionar produtos", "Add products", "Vincular")),
        )
        "facebook" -> listOf(
            Passo("tela_criar", listOf("Criar reel", "Create reel", "Reels", "Criar", "Create")),
            Passo("escolher_midia", emptyList(), miniatura = true),
            avancar,
            Passo("produto_link", listOf("Adicionar link", "Add link", "Marcar produtos", "Produtos", "Link")),
        )
        "kwai" -> listOf(
            Passo("tela_criar", listOf("Criar", "Gravar", "Câmera", "Create")),
            Passo("escolher_midia", listOf("Álbum", "Album", "Galeria")),
            Passo("miniatura", emptyList(), miniatura = true),
            avancar,
            Passo("produto_link", listOf("Adicionar produto", "Produto", "Kwai Shop", "Link")),
        )
        else -> emptyList()
    }

    private class Parar : Exception()

    override fun executar(ctx: Context, api: SiteApi, dedos: Dedos, t: Tarefa, etapa: (String) -> Unit): Resultado {
        val app = t.bruto.optString("app").ifBlank { t.rede ?: "" }.lowercase()
        val pacote = PACOTES[app] ?: return Resultado(false, "App \"$app\" não é mapeável.", "abrindo_app", "outro", false)
        val a = dedos.a
        if (!a.appInstalado(pacote)) return Resultado(false, "O app $app não está instalado neste celular.", "abrindo_app", "outro", false)

        var n = 0
        var ultimoSeq = t.bruto.optJSONObject("mapa")?.optInt("seq", 0) ?: 0
        var auto = false

        fun capturar(nome: String) {
            Thread.sleep(1800)
            val r = api.mapa(t.id, app, n, nome, a.pacoteAtual(), a.print(), a.arvoreResumida(), a.larguraTela(), a.alturaTela())
            if (r.optBoolean("cancelada")) throw TarefaCancelada()
            n += 1
        }

        fun tocarSeguro(alvos: List<String>): Boolean {
            if (alvos.isEmpty()) return false
            val no = a.achar(alvos, soClicavel = false) ?: return false
            if (perigoso(no)) { Registro.log("Mapear: não toco em \"${no.text ?: no.contentDescription}\" (pode publicar)."); return false }
            return a.tocar(no)
        }

        fun tocarMiniatura(): Boolean {
            val m = a.miniaturas().firstOrNull { !perigoso(it) } ?: return false
            return a.tocar(m)
        }

        /** Espera o comando do site. Volta quando é para seguir o roteiro; lança Parar para encerrar. */
        fun esperarComando() {
            if (auto) return
            val fim = System.currentTimeMillis() + 15 * 60_000L
            while (System.currentTimeMillis() < fim) {
                Thread.sleep(3000)
                val c = try { api.comandoMapa(t.id) } catch (e: SiteApi.ErroSite) { if (e.status == 401) throw e; continue } catch (e: Exception) { continue }
                if (c.optBoolean("cancelada")) throw TarefaCancelada()
                val seq = c.optInt("seq", 0)
                if (seq <= ultimoSeq) continue
                ultimoSeq = seq
                when (c.optString("acao")) {
                    "proximo" -> return
                    "tudo" -> { auto = true; return }
                    "parar" -> throw Parar()
                    "voltar" -> { a.voltar(); capturar("voltar") }
                    "tocar" -> {
                        val txt = c.optString("texto").trim()
                        val ok = txt.isNotEmpty() && tocarSeguro(listOf(txt))
                        capturar(if (ok) "toque: ${txt.take(40)}" else "toque_nao_feito: ${txt.take(40)}")
                    }
                }
            }
            throw Parar() // 15 min sem comando: encerra com segurança
        }

        try {
            etapa("abrindo_app")
            a.abrirApp(pacote)
            Thread.sleep(6000)
            etapa("mapeando")
            capturar("abrir_app")
            esperarComando()
            for (p in roteiro(app)) {
                val fez = if (p.miniatura) tocarMiniatura() else tocarSeguro(p.alvos)
                if (!fez && p.nome.startsWith("avancar")) { /* sem botão de avançar: segue */ }
                capturar(if (fez) p.nome else "${p.nome}_nao_achado")
                esperarComando()
            }
        } catch (_: Parar) {
            // encerra e volta
        } finally {
            voltarComSeguranca(a, pacote)
        }
        try { capturar("fim") } catch (_: Exception) { }
        return Resultado(true, "Mapeamento do $app terminou: $n telas. Nada foi publicado.")
    }

    /** Volta até sair do app, descartando o que ficou aberto (nunca salva nem publica). */
    private fun voltarComSeguranca(a: RoboAcessibilidade, pacote: String) {
        repeat(8) {
            if (a.pacoteAtual() != pacote) return@repeat
            a.voltar()
            Thread.sleep(1200)
            val d = a.achar(listOf("Descartar", "Discard", "Descartar edições", "Descartar vídeo", "Discard edits", "Sair sem salvar", "Não salvar"))
            if (d != null && !perigoso(d)) { a.tocar(d); Thread.sleep(1000) }
        }
        a.inicio()
    }
}
