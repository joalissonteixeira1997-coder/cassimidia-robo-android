package tech.cassimirocurty.robo.acessibilidade

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import tech.cassimirocurty.robo.Config
import tech.cassimirocurty.robo.Registro
import java.io.ByteArrayOutputStream
import java.text.Normalizer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Os "dedos" do robô. O Android só deixa um app tocar em outro app por aqui (Acessibilidade).
 * Acha botões pelo TEXTO ou pela DESCRIÇÃO (o que o leitor de tela fala), nunca por posição fixa:
 * assim continua funcionando quando o Instagram muda o botão de lugar.
 */
class RoboAcessibilidade : AccessibilityService() {

    companion object {
        @Volatile var instancia: RoboAcessibilidade? = null
            private set
        val ligada: Boolean get() = instancia != null
    }

    override fun onServiceConnected() {
        instancia = this
        Registro.log("Acessibilidade ligada.")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instancia = null
        Registro.log("Acessibilidade desligada.")
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Atualização do próprio app: quando o instalador abre, toca em "Atualizar"/"Instalar".
        val cfg = Config(this)
        if (!cfg.confirmarAtualizacao) return
        val pkg = event?.packageName?.toString() ?: return
        if (!pkg.contains("packageinstaller") && !pkg.contains("installer")) return
        val botao = achar(listOf("Atualizar", "Instalar", "Update", "Install"), exato = true, soClicavel = true)
        if (botao != null) {
            Registro.log("Confirmando a atualização do app.")
            tocar(botao)
            cfg.confirmarAtualizacao = false
        }
    }

    override fun onInterrupt() {}

    // ---------------- achar ----------------

    private fun normalizar(s: CharSequence?): String {
        if (s == null) return ""
        val n = Normalizer.normalize(s.toString(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        return n.lowercase().trim()
    }

    /** Todas as janelas visíveis (o teclado e as janelas por cima também contam). */
    private fun raizes(): List<AccessibilityNodeInfo> {
        val lista = mutableListOf<AccessibilityNodeInfo>()
        try { windows?.forEach { w -> w.root?.let { lista.add(it) } } } catch (_: Exception) { }
        if (lista.isEmpty()) rootInActiveWindow?.let { lista.add(it) }
        return lista
    }

    private fun todos(): List<AccessibilityNodeInfo> {
        val saida = mutableListOf<AccessibilityNodeInfo>()
        val fila = ArrayDeque<AccessibilityNodeInfo>()
        raizes().forEach { fila.add(it) }
        while (fila.isNotEmpty() && saida.size < 4000) {
            val n = fila.removeFirst()
            saida.add(n)
            for (i in 0 until n.childCount) n.getChild(i)?.let { fila.add(it) }
        }
        return saida
    }

    /**
     * Acha o primeiro botão cujo texto, descrição ou id bate com um dos nomes.
     * exato=true: o nome tem que ser igual; senão vale "contém". Ignora acento e maiúscula.
     */
    fun achar(nomes: List<String>, exato: Boolean = false, soClicavel: Boolean = false, soVisivel: Boolean = true): AccessibilityNodeInfo? {
        val alvos = nomes.map { normalizar(it) }
        val nos = todos()
        // 1º igual, depois "contém"
        for (modoExato in listOf(true, false)) {
            if (!modoExato && exato) break
            for (alvo in alvos) {
                for (n in nos) {
                    if (soVisivel && !n.isVisibleToUser) continue
                    val campos = listOf(normalizar(n.text), normalizar(n.contentDescription), normalizar(n.viewIdResourceName?.substringAfter('/')))
                    val bate = if (modoExato) campos.any { it == alvo } else campos.any { it.isNotEmpty() && it.contains(alvo) }
                    if (bate) {
                        if (!soClicavel) return n
                        clicavel(n)?.let { return it }
                    }
                }
            }
        }
        return null
    }

    /** Campos de texto (para colar o link). */
    fun camposDeTexto(): List<AccessibilityNodeInfo> =
        todos().filter { it.isVisibleToUser && (it.isEditable || it.className?.toString()?.contains("EditText") == true) }

    /** Itens de uma grade (a galeria): os nós clicáveis com tamanho de miniatura, de cima para baixo. */
    fun miniaturas(minLado: Int = 120): List<AccessibilityNodeInfo> {
        val r = Rect()
        return todos().filter {
            it.isVisibleToUser && it.isClickable && run { it.getBoundsInScreen(r); r.width() >= minLado && r.height() >= minLado && r.width() < larguraTela() * 0.6 }
        }.sortedWith(compareBy({ val b = Rect(); it.getBoundsInScreen(b); b.top }, { val b = Rect(); it.getBoundsInScreen(b); b.left }))
    }

    private fun clicavel(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var atual: AccessibilityNodeInfo? = n
        var passos = 0
        while (atual != null && passos < 6) {
            if (atual.isClickable) return atual
            atual = atual.parent; passos++
        }
        return null
    }

    /** Espera até um dos nomes aparecer na tela (ou o tempo acabar). */
    fun esperar(nomes: List<String>, segundos: Int = 15, exato: Boolean = false): AccessibilityNodeInfo? {
        val fim = System.currentTimeMillis() + segundos * 1000L
        while (System.currentTimeMillis() < fim) {
            achar(nomes, exato)?.let { return it }
            Thread.sleep(500)
        }
        return null
    }

    // ---------------- tocar, escrever, arrastar ----------------

    fun tocar(n: AccessibilityNodeInfo): Boolean {
        val c = clicavel(n)
        if (c != null && c.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        val r = Rect(); n.getBoundsInScreen(r)
        return tocarXY(r.exactCenterX(), r.exactCenterY())
    }

    fun tocarXY(x: Float, y: Float, duracaoMs: Long = 60): Boolean {
        val p = Path().apply { moveTo(x, y) }
        return gesto(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, duracaoMs)).build())
    }

    fun arrastar(x1: Float, y1: Float, x2: Float, y2: Float, duracaoMs: Long = 700): Boolean {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        return gesto(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(p, 0, duracaoMs)).build())
    }

    private fun gesto(g: GestureDescription): Boolean {
        val latch = CountDownLatch(1)
        var ok = false
        val enviado = dispatchGesture(g, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { ok = true; latch.countDown() }
            override fun onCancelled(gestureDescription: GestureDescription?) { latch.countDown() }
        }, Handler(Looper.getMainLooper()))
        if (!enviado) return false
        latch.await(5, TimeUnit.SECONDS)
        return ok
    }

    fun escrever(n: AccessibilityNodeInfo, texto: String): Boolean {
        n.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, texto) }
        return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun voltar() = performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    fun inicio() = performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)

    fun abrirApp(pacote: String): Boolean {
        val i = packageManager.getLaunchIntentForPackage(pacote) ?: return false
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        startActivity(i)
        return true
    }

    fun appInstalado(pacote: String): Boolean = packageManager.getLaunchIntentForPackage(pacote) != null

    fun larguraTela(): Int = resources.displayMetrics.widthPixels
    fun alturaTela(): Int = resources.displayMetrics.heightPixels

    // ---------------- mapear ----------------

    /** Pacote do app que está na frente (para conferir que não saiu do app mapeado). */
    fun pacoteAtual(): String? = try { rootInActiveWindow?.packageName?.toString() } catch (_: Exception) { null }

    /**
     * Árvore de acessibilidade resumida para o "modo mapear": um item por elemento visível
     * que tem texto, descrição, id ou é clicável. Só leitura: não toca em nada.
     * Campos: t (texto), d (descrição), id, c (classe curta), x, y, w, h, k (clicável), e (editável), r (rola).
     */
    fun arvoreResumida(max: Int = 300): org.json.JSONArray {
        val arr = org.json.JSONArray()
        val r = Rect()
        for (n in todos()) {
            if (arr.length() >= max) break
            try {
                if (!n.isVisibleToUser) continue
                val t = n.text?.toString()?.trim().orEmpty()
                val d = n.contentDescription?.toString()?.trim().orEmpty()
                val id = n.viewIdResourceName?.substringAfter('/').orEmpty()
                if (t.isEmpty() && d.isEmpty() && id.isEmpty() && !n.isClickable) continue
                n.getBoundsInScreen(r)
                if (r.width() <= 0 || r.height() <= 0) continue
                val o = org.json.JSONObject()
                if (t.isNotEmpty()) o.put("t", if (n.isPassword) "•••" else t.take(120))
                if (d.isNotEmpty()) o.put("d", d.take(120))
                if (id.isNotEmpty()) o.put("id", id.take(80))
                o.put("c", n.className?.toString()?.substringAfterLast('.')?.take(40) ?: "")
                o.put("x", r.left); o.put("y", r.top); o.put("w", r.width()); o.put("h", r.height())
                if (n.isClickable) o.put("k", true)
                if (n.isEditable) o.put("e", true)
                if (n.isScrollable) o.put("r", true)
                arr.put(o)
            } catch (_: Exception) { }
        }
        return arr
    }

    // ---------------- print ----------------

    /** Print da tela em JPEG (base64), qualidade 70 e lado maior até 1280 px (CONTRATO.md). Android 11+; no 8 a 10 volta null. */
    fun print(qualidade: Int = 70, ladoMax: Int = 1280): String? {
        if (Build.VERSION.SDK_INT < 30) return null
        val latch = CountDownLatch(1)
        var b64: String? = null
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : AccessibilityService.TakeScreenshotCallback {
            override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                try {
                    val hw = Bitmap.wrapHardwareBuffer(screenshot.hardwareBuffer, screenshot.colorSpace)
                    val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
                    screenshot.hardwareBuffer.close()
                    if (bmp != null) {
                        val maior = maxOf(bmp.width, bmp.height)
                        val esc = if (maior > ladoMax) Bitmap.createScaledBitmap(bmp, bmp.width * ladoMax / maior, bmp.height * ladoMax / maior, true) else bmp
                        val out = ByteArrayOutputStream()
                        esc.compress(Bitmap.CompressFormat.JPEG, qualidade, out)
                        b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    }
                } catch (e: Exception) {
                    Registro.log("Falhou o print: ${e.message}")
                }
                latch.countDown()
            }
            override fun onFailure(errorCode: Int) { latch.countDown() }
        })
        latch.await(6, TimeUnit.SECONDS)
        return b64
    }
}
