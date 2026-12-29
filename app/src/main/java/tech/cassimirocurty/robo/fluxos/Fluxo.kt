package tech.cassimirocurty.robo.fluxos

import android.content.Context
import org.json.JSONObject
import tech.cassimirocurty.robo.acessibilidade.Dedos
import tech.cassimirocurty.robo.rede.SiteApi

/** Produto afiliado marcado no post (Shopee, Mercado Livre, TikTok Shop, Instagram, YouTube, Facebook). */
data class Produto(val link: String?, val id: String?, val texto: String?)

/** Uma tarefa que o site mandou (CONTRATO.md, POST /api/app-celular/proxima). */
data class Tarefa(
    val id: String,
    val tipo: String,
    val rede: String?,
    val conta: String?,
    val midiaUrl: String?,
    val video: Boolean,
    val link: String?,
    val textoAdesivo: String?,
    /** baixo | meio | cima (vem do posicao_adesivo, ex.: "baixo_centro") */
    val posicao: String,
    val tentativa: Int,
    /** produtos afiliados (tipos *_produto / facebook_reel_afiliado); vazio nos outros */
    val produtos: List<Produto>,
    val legenda: String?,
    val bruto: JSONObject,
) {
    companion object {
        fun de(j: JSONObject): Tarefa {
            val conta = j.optJSONObject("conta")
            val midia = j.optJSONObject("midia")
            val pos = j.optString("posicao_adesivo", "baixo_centro").lowercase()
            return Tarefa(
                id = j.getString("id"),
                tipo = j.getString("tipo"),
                rede = conta?.optString("rede")?.ifBlank { null },
                conta = conta?.optString("usuario")?.ifBlank { null },
                midiaUrl = midia?.optString("url")?.ifBlank { null },
                video = (midia?.optString("tipo", "video") ?: "video") != "foto",
                link = j.optString("link").ifBlank { null },
                textoAdesivo = j.optString("texto_adesivo").ifBlank { null },
                posicao = when { pos.startsWith("cima") || pos.startsWith("topo") -> "cima"; pos.startsWith("baixo") -> "baixo"; else -> "meio" },
                tentativa = j.optInt("tentativa", 1),
                produtos = j.optJSONArray("produtos")?.let { arr ->
                    (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i) }.map {
                        Produto(it.optString("link").ifBlank { null }, it.optString("id").ifBlank { null }, it.optString("texto").ifBlank { null })
                    }
                } ?: emptyList(),
                legenda = j.optString("legenda").ifBlank { null },
                bruto = j,
            )
        }
    }
}

/** A pessoa cancelou a tarefa no site no meio do caminho. */
class TarefaCancelada : Exception("Tarefa cancelada no site.")

data class Resultado(val ok: Boolean, val mensagem: String, val etapa: String? = null, val codigo: String = "outro", val podeTentarDeNovo: Boolean = true, val botaoEsperado: String? = null)

interface Fluxo {
    /** O tipo de tarefa que este fluxo faz (igual ao "tipo" que o site manda). */
    val tipo: String
    /** etapa(nome) avisa o progresso ao site; se a pessoa cancelou, ela lança TarefaCancelada. */
    fun executar(ctx: Context, api: SiteApi, dedos: Dedos, t: Tarefa, etapa: (String) -> Unit): Resultado
}

object Fluxos {
    private val lista: List<Fluxo> = listOf(
        InstagramStoryLink(),
        MapearApp(), // modo mapear: só olha e manda print + árvore, nunca posta
        // Shopee Vídeo e ML Clips com produto afiliado (0.3.0). 1ª vez de cada conta = "mapear primeiro" (não publica)
        ShopeeVideoPost(),
        MlClipsPost(),
        EmBreve("instagram_story", "Story sem link no Instagram"),
        EmBreve("instagram_reels", "Reels no Instagram"),
        EmBreve("tiktok_video", "TikTok"),
        EmBreve("kwai_video", "Kwai"),
        EmBreve("shopee_video", "Shopee Vídeo"),
        EmBreve("mercadolivre_clip", "Mercado Livre Clips"),
        // postar com PRODUTO AFILIADO marcado pelo celular (passo a passo provável em FLUXOS_PRODUTO.md)
        EmBreve("shopee_video_produto", "Shopee Vídeo com produto afiliado"),
        EmBreve("mercadolivre_clip_produto", "Mercado Livre Clips com produto afiliado"),
        EmBreve("tiktok_video_produto", "TikTok com produto na vitrine (TikTok Shop)"),
        EmBreve("instagram_reels_produto", "Reels do Instagram com produto"),
        EmBreve("youtube_shorts_produto", "YouTube Shorts com produto (Shopping)"),
        EmBreve("facebook_reel_afiliado", "Reel do Facebook com link de afiliado"),
    )
    fun para(tipo: String): Fluxo? = lista.firstOrNull { it.tipo == tipo }
}
