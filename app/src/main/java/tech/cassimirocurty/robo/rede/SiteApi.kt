package tech.cassimirocurty.robo.rede

import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import tech.cassimirocurty.robo.BuildConfig
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Conversa com o site seguindo o CONTRATO.md (versão 1), rotas /api/app-celular/...
 * Só HTTPS. O token do aparelho (cel_...) vai em Authorization: Bearer.
 */
class SiteApi(private val tokenProvider: () -> String?) {

    class ErroSite(val status: Int, val codigo: String, msg: String) : Exception(msg)

    private val base = BuildConfig.SITE.trimEnd('/')
    private val pre = "/api/app-celular"

    /** POST /parear (sem token) → { aparelho_id, token, intervalo_sinal_s } */
    fun parear(codigo: String, nome: String): JSONObject =
        chamar("POST", "$pre/parear", JSONObject()
            .put("codigo", codigo.trim())
            .put("nome", nome)
            .put("modelo", "${Build.MANUFACTURER} ${Build.MODEL}")
            .put("android", Build.VERSION.RELEASE)
            .put("versao_app", BuildConfig.VERSION_NAME), autenticado = false)

    /** POST /sinal → { ok, pausado, agora } */
    fun sinal(bateria: Int, carregando: Boolean, rede: String, pais: String?, ipPublico: String?, contas: JSONArray?): JSONObject {
        val c = JSONObject().put("bateria", bateria).put("carregando", carregando).put("rede", rede).put("versao_app", BuildConfig.VERSION_NAME)
        if (pais != null) c.put("pais", pais)
        if (ipPublico != null) c.put("ip_publico", ipPublico)
        if (contas != null) c.put("contas", contas)
        return chamar("POST", "$pre/sinal", c)
    }

    /** POST /proxima → { tarefa | null, espera_s, motivo? } */
    fun proxima(): JSONObject = chamar("POST", "$pre/proxima", JSONObject())

    /** POST /tarefas/:id/progresso → true se a pessoa CANCELOU a tarefa no site. */
    fun progresso(id: String, etapa: String): Boolean =
        chamar("POST", "$pre/tarefas/$id/progresso", JSONObject().put("etapa", etapa)).optBoolean("cancelada", false)

    /** POST /tarefas/:id/concluir com o print em JPEG (base64). */
    fun concluir(id: String, printJpegB64: String?, duracaoS: Int) {
        val c = JSONObject().put("detalhes", JSONObject().put("duracao_s", duracaoS))
        if (printJpegB64 != null) c.put("print_jpeg_base64", printJpegB64)
        chamar("POST", "$pre/tarefas/$id/concluir", c)
    }

    /** POST /tarefas/:id/erro → volta_para_fila */
    fun erro(id: String, motivo: String, etapa: String?, codigo: String, printJpegB64: String?, podeTentarDeNovo: Boolean,
             arvore: JSONArray? = null, botaoEsperado: String? = null): Boolean {
        val c = JSONObject().put("motivo", motivo).put("codigo", codigo).put("pode_tentar_de_novo", podeTentarDeNovo)
            .put("versao_app", BuildConfig.VERSION_NAME)
        if (etapa != null) c.put("etapa", etapa)
        if (printJpegB64 != null) c.put("print_jpeg_base64", printJpegB64)
        if (!botaoEsperado.isNullOrBlank()) c.put("botao_esperado", botaoEsperado.take(120))
        if (arvore != null) c.put("arvore_resumida", arvoreParaErro(arvore))
        return chamar("POST", "$pre/tarefas/$id/erro", c).optBoolean("volta_para_fila", false)
    }

    /** Árvore para o Painel de erros: sem texto de campo editável, no máximo 150 itens e ~60 KB. */
    private fun arvoreParaErro(arvore: JSONArray): JSONArray {
        var max = minOf(arvore.length(), 150)
        while (true) {
            val out = JSONArray()
            for (i in 0 until max) {
                val o = arvore.optJSONObject(i) ?: continue
                val c = JSONObject(o.toString())
                if (c.optBoolean("e")) c.remove("t")
                out.put(c)
            }
            if (out.toString().length <= 60 * 1024 || max <= 20) return out
            max = (max * 0.7).toInt()
        }
    }

    /** Plano B: print + o que procurar → { achou, x, y } em pixels da tela. */
    fun acharBotao(printJpegB64: String, procurar: String, largura: Int, altura: Int): JSONObject =
        chamar("POST", "$pre/achar-botao", JSONObject()
            .put("print_jpeg_base64", printJpegB64)
            .put("procurar", procurar)
            .put("largura", largura)
            .put("altura", altura), timeoutMs = 60_000)

    /** GET /versao → { versao_code, versao_nome, apk_url, sha256 } */
    /** Modo mapear: manda o print e a árvore de uma tela. Nada é publicado. */
    fun mapa(id: String, app: String, passo: Int, nomePasso: String, pacote: String?, printJpegB64: String?, arvore: JSONArray, largura: Int, altura: Int): JSONObject {
        val c = JSONObject().put("app", app).put("passo", passo).put("nome_passo", nomePasso)
            .put("arvore", arvore).put("largura", largura).put("altura", altura)
        if (pacote != null) c.put("pacote", pacote)
        if (printJpegB64 != null) c.put("print_jpeg_base64", printJpegB64)
        return chamar("POST", "$pre/tarefas/$id/mapa", c, timeoutMs = 60_000)
    }

    /** Shopee/ML (0.3.0): print + árvore de um passo da tarefa ("mapear primeiro"). → { ok, cancelada } */
    fun passo(id: String, passo: Int, nome: String, pacote: String?, printJpegB64: String?, arvore: JSONArray, largura: Int, altura: Int): JSONObject {
        val c = JSONObject().put("passo", passo).put("nome", nome.take(80)).put("arvore", arvore)
            .put("largura", largura).put("altura", altura)
        if (pacote != null) c.put("pacote", pacote)
        if (printJpegB64 != null) c.put("print_jpeg_base64", printJpegB64)
        return chamar("POST", "$pre/tarefas/$id/passo", c, timeoutMs = 60_000)
    }

    /** Modo mapear: o comando que o site mandou (seq, acao, texto, auto, cancelada). */
    fun comandoMapa(id: String): JSONObject = chamar("GET", "$pre/tarefas/$id/mapa/comando", null)

    fun versao(): JSONObject = chamar("GET", "$pre/versao", null)

    /** País e IP público da internet deste celular (para a bandeira no site). Opcional: se falhar, volta null. */
    fun paisDaInternet(): Pair<String, String>? = try {
        val c = (URL("https://ipinfo.io/json").openConnection() as HttpURLConnection).apply { connectTimeout = 8_000; readTimeout = 8_000 }
        try {
            val j = JSONObject(c.inputStream.bufferedReader().use(BufferedReader::readText))
            val pais = j.optString("country").lowercase()
            if (pais.length == 2) pais to j.optString("ip") else null
        } finally { c.disconnect() }
    } catch (_: Exception) { null }

    /** Baixa um arquivo (mídia ou APK). Só https. */
    fun baixar(url: String, destino: File, timeoutMs: Int = 120_000): File {
        require(url.startsWith("https://")) { "Link sem https: não baixo." }
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000; readTimeout = timeoutMs; instanceFollowRedirects = true
            if (url.startsWith(base)) tokenProvider()?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        try {
            if (c.responseCode !in 200..299) throw ErroSite(c.responseCode, "midia_falhou", "Não consegui baixar o arquivo (HTTP ${c.responseCode}).")
            c.inputStream.use { ent -> FileOutputStream(destino).use { ent.copyTo(it, 64 * 1024) } }
        } finally { c.disconnect() }
        return destino
    }

    private fun chamar(metodo: String, caminho: String, corpo: JSONObject?, autenticado: Boolean = true, timeoutMs: Int = 30_000): JSONObject {
        val c = (URL(base + caminho).openConnection() as HttpURLConnection).apply {
            requestMethod = metodo
            connectTimeout = 15_000; readTimeout = timeoutMs
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "CassimidiaRobo/${BuildConfig.VERSION_NAME} Android/${Build.VERSION.RELEASE}")
            if (autenticado) {
                val t = tokenProvider() ?: throw ErroSite(401, "aparelho_nao_pareado", "Aparelho não pareado.")
                setRequestProperty("Authorization", "Bearer $t")
            }
            if (corpo != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (corpo != null) c.outputStream.use { it.write(corpo.toString().toByteArray(Charsets.UTF_8)) }
            val status = c.responseCode
            val txt = (if (status in 200..299) c.inputStream else c.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            val json = try { if (txt.isBlank()) JSONObject() else JSONObject(txt) } catch (e: Exception) { JSONObject().put("message", txt.take(200)) }
            if (status !in 200..299) {
                val msg = json.optString("message", "Erro do site (HTTP $status).") +
                    json.optString("o_que_tentar").let { if (it.isBlank()) "" else " $it" }
                throw ErroSite(status, json.optString("erro", "http_$status"), msg)
            }
            return json
        } finally { c.disconnect() }
    }
}
