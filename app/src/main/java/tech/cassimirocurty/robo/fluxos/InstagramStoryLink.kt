package tech.cassimirocurty.robo.fluxos

import android.content.Context
import android.graphics.Rect
import tech.cassimirocurty.robo.Registro
import tech.cassimirocurty.robo.acessibilidade.Dedos
import tech.cassimirocurty.robo.acessibilidade.PassoFalhou
import tech.cassimirocurty.robo.acessibilidade.RoboAcessibilidade
import tech.cassimirocurty.robo.midia.Galeria
import tech.cassimirocurty.robo.rede.SiteApi

/**
 * Story com link no Instagram, no app do celular (o computador não tem o adesivo de link).
 * Etapas do CONTRATO.md: baixando_midia → abrindo_app → trocando_conta → escolhendo_midia →
 * adesivo_link → publicando → conferindo.
 * REGRA: o story só sai se o link entrar. Se o adesivo de link não der, NÃO publica (erro link_recusado).
 * O intervalo entre stories (1 a 3 min) é controlado pelo site (espera_s da fila).
 */
class InstagramStoryLink : Fluxo {
    override val tipo = "instagram_story_link"
    private val pacote = "com.instagram.android"

    override fun executar(ctx: Context, api: SiteApi, dedos: Dedos, t: Tarefa, etapa: (String) -> Unit): Resultado {
        val url = t.midiaUrl ?: return Resultado(false, "A tarefa veio sem a foto/vídeo.", "baixando_midia", "midia_falhou", false)
        val link = t.link ?: return Resultado(false, "Story com link precisa do link. Sem link não publico.", "adesivo_link", "link_recusado", false)
        val a = dedos.a
        if (!a.appInstalado(pacote)) return Resultado(false, "O Instagram não está instalado neste celular.", "abrindo_app", "outro", false)

        // 1. mídia na galeria (vira o item mais novo)
        etapa("baixando_midia")
        val uri = try { Galeria.salvar(ctx, api, url, t.video) } catch (e: Exception) {
            throw PassoFalhou("baixando_midia", "Não consegui baixar a mídia: ${e.message}", "midia_falhou")
        }
        try {
            // 2. abre o Instagram e espera a tela inicial
            etapa("abrindo_app")
            a.abrirApp(pacote)
            a.esperar(listOf("Página inicial", "Início", "Home", "Seu story", "Your story"), 25)
                ?: throw PassoFalhou("abrindo_app", "O Instagram não abriu a tela inicial.")
            dedos.respirar(1500, 2500)

            // 2b. conta certa (quando o celular tem mais de uma conta)
            t.conta?.let { etapa("trocando_conta"); trocarConta(dedos, it) }

            // 3. abre a câmera do story e 4. escolhe a mídia mais nova da galeria
            etapa("escolhendo_midia")
            dedos.tocar("escolhendo_midia", listOf("Seu story", "Your story", "Adicionar ao story", "Add to story"),
                "o círculo 'Seu story' no topo da tela inicial do Instagram", esperarSeg = 15)
            dedos.respirar(1500, 2500)
            dedos.tocarSeTiver(listOf("Galeria", "Gallery", "Abrir galeria", "Open gallery", "Rolo da câmera", "Camera roll"), 6)
            dedos.respirar(1200, 2000)
            val minis = a.miniaturas()
            if (minis.isNotEmpty()) a.tocar(minis.first())
            else if (!dedos.planoB("a primeira miniatura (a mais nova) da galeria de fotos/vídeos")) {
                throw PassoFalhou("escolhendo_midia", "Não achei a mídia na galeria.")
            }
            dedos.respirar(2500, 4000)
            dedos.tocarSeTiver(listOf("Avançar", "Next"), 3, exato = true) // algumas versões pedem

            // 5. adesivo de link + cola o link (sem link = não publica)
            etapa("adesivo_link")
            try {
                dedos.tocar("adesivo_link", listOf("Figurinhas", "Adesivos", "Stickers", "Sticker"),
                    "o ícone de figurinhas/adesivos (carinha quadrada) no topo da tela de edição do story")
                dedos.respirar(1200, 2000)
                dedos.tocarSeTiver(listOf("Pesquisar", "Search"), 2)
                dedos.tocar("adesivo_link", listOf("LINK", "Link"), "o adesivo 'LINK' na lista de figurinhas", exato = true)
                dedos.respirar(1200, 2000)
                val campoUrl = a.camposDeTexto().firstOrNull()
                    ?: throw PassoFalhou("adesivo_link", "Não achei o campo do link (URL).", "link_recusado")
                if (!a.escrever(campoUrl, link)) throw PassoFalhou("adesivo_link", "Não consegui colar o link.", "link_recusado")
                dedos.respirar()
                t.textoAdesivo?.let { txt ->
                    if (dedos.tocarSeTiver(listOf("Personalizar texto do adesivo", "Customize sticker text"), 3)) {
                        (a.camposDeTexto().getOrNull(1) ?: a.camposDeTexto().lastOrNull())?.let { a.escrever(it, txt) }
                        dedos.respirar()
                    }
                }
                dedos.tocar("adesivo_link", listOf("Concluído", "Concluir", "Done", "OK"), "o botão 'Concluído' no canto de cima, à direita", exato = true)
                dedos.respirar(1500, 2500)
                // o Instagram recusou o link? (aparece aviso e o adesivo não entra)
                if (a.achar(listOf("link não é compatível", "não é possível adicionar", "link isn't supported", "can't add this link")) != null) {
                    throw PassoFalhou("adesivo_link", "O Instagram recusou este link.", "link_recusado", podeTentarDeNovo = false)
                }
            } catch (e: PassoFalhou) {
                // sem adesivo de link não publica: sai do editor sem postar
                sairSemPublicar(dedos)
                throw e
            }

            // 6. posiciona o adesivo (ele nasce no meio)
            if (t.posicao != "meio") {
                val w = a.larguraTela().toFloat(); val h = a.alturaTela().toFloat()
                val destinoY = if (t.posicao == "cima") h * 0.22f else h * 0.78f
                val adesivo = a.achar(listOf(link.removePrefix("https://").removePrefix("http://").take(18)))
                val r = Rect().also { adesivo?.getBoundsInScreen(it) }
                val (x0, y0) = if (adesivo != null) r.exactCenterX() to r.exactCenterY() else w / 2 to h / 2
                a.arrastar(x0, y0, w / 2, destinoY)
                dedos.respirar()
            }

            // 7. publica
            etapa("publicando")
            dedos.tocar("publicando", listOf("Seu story", "Your story", "Stories"),
                "o botão 'Seu story' embaixo, à esquerda, para publicar", esperarSeg = 8)
            dedos.tocarSeTiver(listOf("Compartilhar", "Share"), 4, exato = true)

            // 8. confere: voltou para a tela inicial = publicado (ou aparece "Compartilhado")
            etapa("conferindo")
            val volta = a.esperar(listOf("Página inicial", "Home", "Compartilhado", "Shared", "Seu story", "Your story"), 90)
                ?: throw PassoFalhou("conferindo", "Não vi o Instagram voltar depois de publicar. Confira o story no app.", "outro", podeTentarDeNovo = false)
            Registro.log("Story publicado (${volta.contentDescription ?: volta.text ?: "ok"}).")
            return Resultado(true, "Story com link publicado${t.conta?.let { " em @$it" } ?: ""}.", "conferindo")
        } finally {
            Galeria.apagar(ctx, uri)
        }
    }

    /** Fecha o editor do story e descarta, para nada sair sem o link. */
    private fun sairSemPublicar(dedos: Dedos) {
        val a = RoboAcessibilidade.instancia ?: return
        repeat(3) {
            a.voltar(); dedos.respirar(800, 1200)
            if (dedos.tocarSeTiver(listOf("Descartar", "Discard", "Excluir", "Delete"), 2, exato = true)) return
        }
    }

    /** Abre o Perfil e troca para a conta pedida (se já estiver nela, não faz nada). */
    private fun trocarConta(dedos: Dedos, conta: String) {
        val a = dedos.a
        val nome = conta.removePrefix("@")
        dedos.tocar("trocando_conta", listOf("Perfil", "Profile"), "a aba Perfil (foto redonda) no canto de baixo, à direita")
        dedos.respirar(1500, 2500)
        // o nome no topo do perfil já é o da conta pedida? então não troca
        val noTopo = a.achar(listOf(nome), exato = true)
        if (noTopo != null) {
            val r = Rect(); noTopo.getBoundsInScreen(r)
            if (r.top < a.alturaTela() * 0.18) {
                dedos.tocarSeTiver(listOf("Página inicial", "Início", "Home"), 5)
                dedos.respirar(1200, 2000)
                return
            }
        }
        // toca no nome do topo (abre a lista de contas)
        val topo = a.achar(listOf("Trocar de conta", "Switch accounts", "Contas", "Accounts"))
        if (topo != null) a.tocar(topo) else dedos.planoB("o nome de usuário no topo da tela de perfil (abre a lista de contas)")
        dedos.respirar(1200, 2000)
        val alvo = a.esperar(listOf(nome), 6, exato = true)
            ?: throw PassoFalhou("trocando_conta", "A conta @$nome não está logada neste celular. Entre nela no Instagram do celular uma vez.", "conta_nao_logada", podeTentarDeNovo = false)
        a.tocar(alvo)
        dedos.respirar(2500, 4000)
        dedos.tocarSeTiver(listOf("Página inicial", "Início", "Home"), 5)
        dedos.respirar(1500, 2500)
    }
}
