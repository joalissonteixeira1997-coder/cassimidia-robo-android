package tech.cassimirocurty.robo.fluxos

import android.content.Context
import android.view.accessibility.AccessibilityNodeInfo
import tech.cassimirocurty.robo.Registro
import tech.cassimirocurty.robo.acessibilidade.Dedos
import tech.cassimirocurty.robo.acessibilidade.PassoFalhou
import tech.cassimirocurty.robo.acessibilidade.RoboAcessibilidade
import tech.cassimirocurty.robo.midia.Galeria
import tech.cassimirocurty.robo.rede.SiteApi

/**
 * Postar vídeo com PRODUTO AFILIADO na Shopee Vídeo ("shopee_video_post") e no
 * Mercado Livre Clips ("ml_clips_post"), abrindo o app oficial no celular.
 * Essas redes não têm API pública de postagem para afiliado: o robô toca nos botões
 * como uma pessoa (achar pelo texto/descrição de acessibilidade; plano B: print + IA).
 *
 * MODO "MAPEAR PRIMEIRO" (campo mapear_primeiro da tarefa; o padrão é ligado):
 * o robô faz todos os passos, manda o PRINT de cada um ao site
 * (POST /tarefas/:id/passo), para ANTES de publicar, descarta e responde
 * /erro com codigo "mapeado_conferir". Nada é publicado. Ninguém toca em
 * "Publicar/Postar" nesse modo, nem a IA do plano B (que fica desligada).
 * O dono confere as fotos no site e toca em "Liberar"; daí a conta posta de verdade.
 *
 * Regras: o link do produto vai como veio (sem encurtar). Se o produto não entrar,
 * NÃO publica (codigo produto_nao_vinculado). Se não der para conferir que publicou,
 * não tenta de novo (evita post repetido).
 *
 * Os nomes dos botões abaixo são o PROVÁVEL (PT e EN). Eles vão ser ajustados com as
 * fotos do 1º teste em cada app; ver FLUXOS_PRODUTO.md.
 */
data class Alvo(val nome: String, val botoes: List<String>, val descricaoIa: String, val opcional: Boolean = false)

data class RoteiroLoja(
    val tipo: String,
    val app: String,
    val nome: String,
    val pacote: String,
    val telaInicial: List<String>,
    val abaPerfil: List<String>,
    val caminhoCriador: List<Alvo>,
    val galeria: List<String>,
    val avancar: List<String>,
    val dicasLegenda: List<String>,
    val produtoAbrir: List<String>,
    val produtoAbaLink: List<String>,
    val produtoBuscar: List<String>,
    val produtoAdicionar: List<String>,
    val produtoConfirmar: List<String>,
    val produtoOk: List<String>,
    val publicar: List<String>,
    val sucesso: List<String>,
    val bloqueio: List<String>,
)

open class LojaVideoPost(private val r: RoteiroLoja) : Fluxo {
    override val tipo = r.tipo

    companion object {
        /** Igual (sem acento, minúsculo) a um destes = botão de PUBLICAR: o modo mapear nunca toca. */
        private val PUBLICAR = setOf(
            "publicar", "postar", "publicar agora", "postar agora", "publicar video", "postar video agora",
            "publicar clip", "enviar clip", "compartilhar", "publish", "post", "post now", "share", "enviar", "send",
            "pagar", "comprar", "comprar agora",
        )
        fun ehPublicar(n: AccessibilityNodeInfo?): Boolean {
            if (n == null) return false
            val c = listOf(MapearApp.normalizar(n.text), MapearApp.normalizar(n.contentDescription)).filter { it.isNotEmpty() }
            return c.any { it in PUBLICAR }
        }

        val SHOPEE = RoteiroLoja(
            tipo = "shopee_video_post", app = "shopee", nome = "Shopee", pacote = "com.shopee.br",
            telaInicial = listOf("Início", "Home", "Para você", "Shopee Vídeo", "Vídeo", "Eu", "Notificações"),
            abaPerfil = listOf("Eu", "Me"),
            caminhoCriador = listOf(
                Alvo("aba_video", listOf("Shopee Vídeo", "Vídeo", "Video"), "a aba Vídeo (Shopee Vídeo) na barra de baixo do app da Shopee"),
                Alvo("criar_video", listOf("Criar", "Criar vídeo", "Postar vídeo", "Câmera", "Camera", "Gravar", "Create"),
                    "o botão de criar/postar vídeo (ícone de câmera ou +) no topo da aba Vídeo"),
            ),
            galeria = listOf("Galeria", "Álbum", "Album", "Fotos e vídeos", "Upload", "Carregar", "Gallery"),
            avancar = listOf("Próximo", "Avançar", "Seguinte", "Continuar", "Next"),
            dicasLegenda = listOf("legenda", "descrição", "descricao", "escreva", "caption", "description", "diga algo"),
            produtoAbrir = listOf("Adicionar produto", "Adicionar produtos", "Vincular produto", "Produtos", "Produto", "Add product"),
            produtoAbaLink = listOf("Link do produto", "Colar link", "Link de afiliado", "Links de afiliado", "Link", "Afiliado"),
            produtoBuscar = listOf("Buscar", "Pesquisar", "Procurar", "Verificar", "Search"),
            produtoAdicionar = listOf("Adicionar", "Vincular", "Selecionar", "Escolher", "Add"),
            produtoConfirmar = listOf("Confirmar", "Concluir", "Pronto", "Salvar", "Done", "Confirm"),
            produtoOk = listOf("1 produto", "produto adicionado", "produtos adicionados", "produto vinculado", "(1)", "Remover", "Editar produto"),
            publicar = listOf("Publicar", "Postar", "Publicar agora", "Postar agora", "Publish", "Post"),
            sucesso = listOf("Publicado", "Postado", "Enviando", "Carregando", "Upload concluído", "Processando", "Meus vídeos", "Seu vídeo"),
            bloqueio = listOf("limite diário", "atingiu o limite", "bloquead", "restrit", "suspens", "não é possível publicar", "tente novamente mais tarde"),
        )

        val MERCADO_LIVRE = RoteiroLoja(
            tipo = "ml_clips_post", app = "mercadolivre", nome = "Mercado Livre", pacote = "com.mercadolibre",
            telaInicial = listOf("Início", "Buscar no Mercado Livre", "Mercado Livre", "Você", "Mais"),
            abaPerfil = listOf("Você", "Mais", "Minha conta", "Perfil"),
            caminhoCriador = listOf(
                Alvo("menu_voce", listOf("Você", "Mais", "Menu"), "a aba Você / Mais na barra de baixo do Mercado Livre", opcional = true),
                Alvo("afiliados", listOf("Afiliados e Criadores", "Programa de Afiliados", "Afiliados", "Criadores"),
                    "a opção Afiliados e Criadores no menu do Mercado Livre"),
                Alvo("clips", listOf("Clips", "Meus clips", "Criar clip"), "a opção Clips do programa de afiliados"),
                Alvo("criar_clip", listOf("Criar clip", "Novo clip", "Criar", "Subir clip", "Create"), "o botão de criar um clip novo"),
            ),
            galeria = listOf("Galeria", "Escolher da galeria", "Selecionar vídeo", "Carregar vídeo", "Vídeos", "Gallery"),
            avancar = listOf("Continuar", "Próximo", "Avançar", "Seguinte", "Next"),
            dicasLegenda = listOf("descrição", "descricao", "legenda", "título", "titulo", "escreva", "description"),
            produtoAbrir = listOf("Adicionar produto", "Vincular produto", "Marcar produto", "Produtos", "Adicionar link"),
            produtoAbaLink = listOf("Colar link", "Link do produto", "Link"),
            produtoBuscar = listOf("Buscar", "Pesquisar", "Procurar", "Search"),
            produtoAdicionar = listOf("Adicionar", "Vincular", "Selecionar", "Add"),
            produtoConfirmar = listOf("Confirmar", "Concluir", "Pronto", "Salvar", "Done"),
            produtoOk = listOf("Produto vinculado", "1 produto", "produto adicionado", "Remover", "Trocar produto"),
            publicar = listOf("Publicar", "Publicar clip", "Postar", "Publish"),
            sucesso = listOf("Publicado", "Clip publicado", "Seu clip", "Em análise", "Processando", "Enviado"),
            bloqueio = listOf("limite", "bloquead", "restrit", "suspens", "não é possível publicar", "tente novamente mais tarde"),
        )
    }

    override fun executar(ctx: Context, api: SiteApi, dedos: Dedos, t: Tarefa, etapa: (String) -> Unit): Resultado {
        val url = t.midiaUrl ?: return Resultado(false, "A tarefa veio sem o vídeo.", "baixando_midia", "midia_falhou", false)
        if (!t.video) return Resultado(false, "${r.nome}: só vídeo.", "baixando_midia", "midia_falhou", false)
        val produto = t.produtos.firstOrNull { !it.link.isNullOrBlank() }
            ?: return Resultado(false, "Sem o link do produto não publico.", "vinculando_produto", "produto_nao_vinculado", false)
        val a = dedos.a
        if (!a.appInstalado(r.pacote)) return Resultado(false, "O app ${r.nome} não está instalado neste celular.", "abrindo_app", "outro", false)
        val mapear = t.bruto.optBoolean("mapear_primeiro", true)
        val notas = mutableListOf<String>()
        var n = 0

        /** Print + árvore do passo para o site (no modo mapear, sempre; no real, não gasta internet). */
        fun foto(nome: String) {
            if (!mapear) return
            try {
                Thread.sleep(1500)
                val resp = api.passo(t.id, n, nome, a.pacoteAtual(), a.print(), a.arvoreResumida(), a.larguraTela(), a.alturaTela())
                if (resp.optBoolean("cancelada")) throw TarefaCancelada()
            } catch (e: TarefaCancelada) { throw e } catch (e: Exception) { Registro.log("Não mandei o print do passo $nome: ${e.message}") }
            n += 1
        }

        /** Toca num botão. No modo mapear: nunca em "Publicar", sem plano B; se não achar, anota e segue. */
        fun tocar(nomeEtapa: String, nome: String, botoes: List<String>, descricaoIa: String, opcional: Boolean = false, esperar: Int = 12): Boolean {
            if (mapear) {
                val no = a.esperar(botoes, if (opcional) 4 else esperar)
                if (no == null) { if (!opcional) notas += "não achei \"${botoes.first()}\" ($nome)"; foto(nome + "_nao_achado"); return false }
                if (ehPublicar(no)) { notas += "\"${no.text ?: no.contentDescription}\" parece publicar: não toquei ($nome)"; foto(nome + "_publicar_nao_tocado"); return false }
                val ok = a.tocar(no); dedos.respirar(1200, 2000); foto(nome); return ok
            }
            return if (opcional) dedos.tocarSeTiver(botoes, 4).also { if (it) dedos.respirar(800, 1400) }
            else { dedos.tocar(nomeEtapa, botoes, descricaoIa, esperarSeg = esperar); dedos.respirar(1000, 1800); true }
        }

        etapa("baixando_midia")
        val uri = try { Galeria.salvar(ctx, api, url, true) } catch (e: Exception) {
            throw PassoFalhou("baixando_midia", "Não consegui baixar o vídeo: ${e.message}", "midia_falhou")
        }
        try {
            // 1. abre o app oficial
            etapa(if (mapear) "mapeando" else "abrindo_app")
            a.abrirApp(r.pacote)
            val inicio = a.esperar(r.telaInicial, 25)
            if (inicio == null && !mapear) throw PassoFalhou("abrindo_app", "O app ${r.nome} não abriu a tela inicial.", botaoEsperado = r.telaInicial.first())
            dedos.respirar(1500, 2500)
            foto("abrir_app")

            // 2. confere a conta (Shopee e ML têm uma conta logada por vez no app)
            t.conta?.let { conta ->
                etapa("trocando_conta")
                if (dedos.tocarSeTiver(r.abaPerfil, 6)) {
                    dedos.respirar(1500, 2500)
                    foto("perfil")
                    val nome = conta.removePrefix("@")
                    if (a.esperar(listOf(nome), 5) == null) {
                        if (!mapear) throw PassoFalhou("trocando_conta", "A conta @$nome não está logada no app ${r.nome} deste celular. Entre nela no app uma vez.", "conta_nao_logada", podeTentarDeNovo = false)
                        notas += "não vi o nome @$nome na tela do perfil"
                    }
                    a.voltar(); dedos.respirar(1000, 1600)
                    dedos.tocarSeTiver(r.telaInicial.take(2), 3)
                }
            }

            // 3. caminho até a tela de criar vídeo
            etapa("abrindo_criador")
            for (alvo in r.caminhoCriador) tocar("abrindo_criador", alvo.nome, alvo.botoes, alvo.descricaoIa, alvo.opcional)

            // 4. escolhe o vídeo mais novo da galeria (o que o robô acabou de baixar)
            etapa("escolhendo_midia")
            dedos.tocarSeTiver(r.galeria, 6)
            dedos.respirar(1500, 2500)
            val minis = a.miniaturas()
            if (minis.isNotEmpty()) a.tocar(minis.first())
            else if (!mapear && !dedos.planoB("a primeira miniatura (o vídeo mais novo) da galeria")) throw PassoFalhou("escolhendo_midia", "Não achei o vídeo na galeria.")
            else if (minis.isEmpty()) notas += "não achei as miniaturas da galeria"
            dedos.respirar(2500, 4000)
            foto("video_escolhido")
            repeat(2) { i -> tocar("escolhendo_midia", "avancar_${i + 1}", r.avancar, "o botão Avançar/Próximo", opcional = true) }

            // 5. legenda
            etapa("legenda")
            t.legenda?.takeIf { it.isNotBlank() }?.let { leg ->
                val campos = a.camposDeTexto()
                val campo = campos.firstOrNull { c ->
                    val dica = MapearApp.normalizar(listOfNotNull(c.hintText, c.text, c.contentDescription, c.viewIdResourceName).joinToString(" "))
                    r.dicasLegenda.any { dica.contains(MapearApp.normalizar(it)) }
                } ?: campos.firstOrNull()
                if (campo == null || !a.escrever(campo, leg)) {
                    if (!mapear) throw PassoFalhou("legenda", "Não achei o campo da legenda.", botaoEsperado = "Legenda")
                    notas += "não achei o campo da legenda"
                }
                dedos.respirar()
                foto("legenda")
            }

            // 6. produto afiliado (sem produto = não publica)
            etapa("vinculando_produto")
            try {
                tocar("vinculando_produto", "abrir_produto", r.produtoAbrir, "o botão Adicionar produto / Produtos na tela antes de publicar")
                tocar("vinculando_produto", "aba_link", r.produtoAbaLink, "a aba ou opção para colar o link do produto", opcional = true)
                val campoLink = a.camposDeTexto().firstOrNull()
                if (campoLink == null || !a.escrever(campoLink, produto.link!!)) {
                    if (!mapear) throw PassoFalhou("vinculando_produto", "Não achei onde colar o link do produto.", "produto_nao_vinculado", botaoEsperado = "campo do link")
                    notas += "não achei o campo para colar o link"
                }
                dedos.respirar(1200, 2000)
                foto("link_colado")
                tocar("vinculando_produto", "buscar_produto", r.produtoBuscar, "o botão Buscar", opcional = true)
                dedos.respirar(2500, 4000)
                foto("produto_achado")
                tocar("vinculando_produto", "adicionar_produto", r.produtoAdicionar, "o botão Adicionar do produto achado", opcional = true)
                tocar("vinculando_produto", "confirmar_produto", r.produtoConfirmar, "o botão Confirmar/Concluir", opcional = true)
                dedos.respirar(1500, 2500)
                val conferiu = a.esperar(r.produtoOk + listOfNotNull(produto.texto?.take(24)), 8) != null
                foto("produto_vinculado")
                if (!conferiu) {
                    if (!mapear) throw PassoFalhou("vinculando_produto", "O produto não entrou no vídeo. Não publiquei.", "produto_nao_vinculado", podeTentarDeNovo = false)
                    notas += "não consegui conferir que o produto entrou"
                }
            } catch (e: PassoFalhou) {
                sairSemPublicar(dedos); throw e
            }

            // 7. MODO MAPEAR: para aqui, antes de publicar
            if (mapear) {
                foto("antes_de_publicar")
                sairSemPublicar(dedos)
                val extra = if (notas.isEmpty()) "Todos os passos foram achados." else "Atenção: " + notas.joinToString("; ") + "."
                return Resultado(false, "Modo mapear: fui até antes de publicar e mandei $n foto(s). Nada foi publicado. $extra Confira no site e toque em Liberar.".take(290),
                    "mapeando", "mapeado_conferir", podeTentarDeNovo = false)
            }

            // 8. publica
            etapa("publicando")
            dedos.tocar("publicando", r.publicar, "o botão Publicar/Postar (o último passo)", esperarSeg = 10, exato = true)
            dedos.respirar(2000, 3000)
            a.achar(r.bloqueio)?.let { aviso ->
                throw PassoFalhou("publicando", "O app ${r.nome} avisou: \"${(aviso.text ?: aviso.contentDescription ?: "").toString().take(120)}\". A conta pode estar limitada.", "conta_limitada", podeTentarDeNovo = false)
            }

            // 9. confere (sem confirmação não tenta de novo, para não postar repetido)
            etapa("conferindo")
            val ok = a.esperar(r.sucesso, 120)
                ?: throw PassoFalhou("conferindo", "Toquei em publicar, mas não vi a confirmação. Confira no app ${r.nome} antes de mandar de novo.", "outro", podeTentarDeNovo = false)
            Registro.log("${r.nome}: publicado (${ok.text ?: ok.contentDescription ?: "ok"}).")
            return Resultado(true, "Vídeo publicado na ${r.nome}${t.conta?.let { " em @$it" } ?: ""} com o produto.", "conferindo")
        } finally {
            Galeria.apagar(ctx, uri)
        }
    }

    /** Fecha o editor e descarta, para nada sair sem o produto (nunca salva nem publica). */
    private fun sairSemPublicar(dedos: Dedos) {
        val a = RoboAcessibilidade.instancia ?: return
        repeat(6) {
            if (a.pacoteAtual() != r.pacote) return
            a.voltar(); dedos.respirar(900, 1400)
            val d = a.achar(listOf("Descartar", "Discard", "Sair sem salvar", "Não salvar", "Excluir rascunho", "Sair", "Descartar vídeo"))
            if (d != null && !ehPublicar(d)) { a.tocar(d); dedos.respirar(800, 1200) }
        }
        a.inicio()
    }
}

class ShopeeVideoPost : LojaVideoPost(LojaVideoPost.SHOPEE)
class MlClipsPost : LojaVideoPost(LojaVideoPost.MERCADO_LIVRE)
