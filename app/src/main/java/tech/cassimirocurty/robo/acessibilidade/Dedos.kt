package tech.cassimirocurty.robo.acessibilidade

import tech.cassimirocurty.robo.Registro
import tech.cassimirocurty.robo.rede.SiteApi

/** O passo deu errado: o fluxo para e o site recebe o passo, a mensagem e o print. */
/** botaoEsperado: o nome do botão que o robô procurava (vai para o Painel de erros do site). */
class PassoFalhou(val etapa: String, msg: String, val codigo: String = "botao_nao_achado", val podeTentarDeNovo: Boolean = true, val botaoEsperado: String? = null) : Exception(msg)

/**
 * Atalhos usados pelos fluxos. Cada passo tenta:
 *  1) achar o botão pelo texto/descrição (rápido e certo);
 *  2) plano B: manda o print para a IA do site e toca onde ela disser.
 */
class Dedos(private val api: SiteApi) {

    val a: RoboAcessibilidade
        get() = RoboAcessibilidade.instancia ?: throw PassoFalhou("abrindo_app", "A Acessibilidade do Cassimídia Robô está desligada. Ligue em Configurações › Acessibilidade.", "outro")

    /** Pausa curta com variação, como uma pessoa. */
    fun respirar(minMs: Long = 600, maxMs: Long = 1400) = Thread.sleep((minMs..maxMs).random())

    /**
     * Toca no botão. nomes = jeitos que o botão aparece (português e inglês).
     * descricaoIa = como explicar o botão para a IA no plano B.
     */
    fun tocar(etapa: String, nomes: List<String>, descricaoIa: String, esperarSeg: Int = 12, exato: Boolean = false) {
        Registro.log("Tocando: ${nomes.first()}")
        val n = a.esperar(nomes, esperarSeg, exato)
        if (n != null && a.tocar(n)) { respirar(); return }
        if (planoB(descricaoIa)) { respirar(); return }
        throw PassoFalhou(etapa, "Não achei o botão \"${nomes.first()}\".", botaoEsperado = nomes.first())
    }

    /** Igual ao tocar, mas se não achar segue em frente (botão que às vezes aparece, às vezes não). */
    fun tocarSeTiver(nomes: List<String>, esperarSeg: Int = 3, exato: Boolean = false): Boolean {
        val n = a.esperar(nomes, esperarSeg, exato) ?: return false
        val ok = a.tocar(n)
        if (ok) respirar()
        return ok
    }

    /** Plano B: print + IA do site. Devolve true se tocou. */
    fun planoB(descricaoIa: String): Boolean {
        val print = a.print() ?: return false
        return try {
            Registro.log("Plano B (IA): procurando \"$descricaoIa\"")
            val r = api.acharBotao(print, descricaoIa, a.larguraTela(), a.alturaTela())
            if (!r.optBoolean("achou")) return false
            val x = r.optDouble("x", -1.0).toFloat(); val y = r.optDouble("y", -1.0).toFloat()
            if (x < 0 || y < 0) return false
            a.tocarXY(x, y)
        } catch (e: Exception) {
            Registro.log("Plano B falhou: ${e.message}")
            false
        }
    }
}
