package tech.cassimirocurty.robo.fluxos

import android.content.Context
import tech.cassimirocurty.robo.acessibilidade.Dedos
import tech.cassimirocurty.robo.rede.SiteApi

/**
 * Tipos já reservados no CONTRATO.md (Kwai, TikTok, Shopee, Mercado Livre, Reels, story sem link).
 * Enquanto não estiverem mapeados no app do celular, o robô recusa a tarefa com aviso claro
 * (sem voltar para a fila) em vez de tentar e postar errado.
 */
class EmBreve(override val tipo: String, private val nome: String) : Fluxo {
    override fun executar(ctx: Context, api: SiteApi, dedos: Dedos, t: Tarefa, etapa: (String) -> Unit): Resultado =
        Resultado(false, "$nome pelo celular ainda não está pronto nesta versão do robô. Nada foi postado.", null, "outro", podeTentarDeNovo = false)
}
