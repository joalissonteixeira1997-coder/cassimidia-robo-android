package tech.cassimirocurty.robo

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import tech.cassimirocurty.robo.acessibilidade.RoboAcessibilidade
import tech.cassimirocurty.robo.rede.SiteApi

/**
 * Tela única, no estilo do Cassimídia (escuro, azul e rosa), com botões grandes:
 *  - parear com o código de 6 dígitos que aparece no site (sem senha);
 *  - checklist das permissões (Acessibilidade, notificações, instalar atualização, bateria);
 *  - ligar/pausar o robô e ver o diário.
 */
class MainActivity : Activity() {

    private val azul = Color.parseColor("#389EFF")
    private val rosa = Color.parseColor("#FF457A")
    private val verde = Color.parseColor("#33D980")
    private val amarelo = Color.parseColor("#FFC733")
    private val painel = Color.parseColor("#121A2E")
    private val texto = Color.parseColor("#F2F7FF")
    private val cinza = Color.parseColor("#99A8C7")
    private val ciano = Color.parseColor("#3DE6FF")

    private lateinit var cfg: Config
    private lateinit var raiz: LinearLayout
    private lateinit var diario: TextView
    private val ui = Handler(Looper.getMainLooper())
    private var guiaAberto = false              // mostrando o passo a passo das configurações restritas
    private var voltouDaAcessibilidade = false  // abriu a tela de Acessibilidade e ainda não voltou

    companion object {
        const val AJUDA_ACESSIBILIDADE = "Deixa o robô ver a tela e tocar nos botões por você, como o mouse do robô faz no computador. " +
            "O robô só mexe quando chega uma tarefa sua pelo site, uma por vez. " +
            "Para desligar, é só desligar a chave em Acessibilidade."
        const val AJUDA_ATUALIZAR = "O app se atualiza sem você precisar baixar de novo."
        const val AJUDA_BATERIA = "Assim o Android não desliga o robô no meio de uma tarefa."
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = Config(this)
        val rolagem = ScrollView(this)
        raiz = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(28), dp(20), dp(28)) }
        rolagem.addView(raiz)
        setContentView(rolagem)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO), 1)
        else if (Build.VERSION.SDK_INT <= 28) requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 1)
    }

    override fun onResume() {
        super.onResume()
        if (voltouDaAcessibilidade) {
            voltouDaAcessibilidade = false
            // Tocou em "Ligar", voltou e continua desligado: no Android 13+ mostra o passo a passo.
            // Espera um pouquinho porque o serviço pode estar acabando de ligar.
            ui.postDelayed({
                if (!RoboAcessibilidade.ligada && Build.VERSION.SDK_INT >= 33 && cfg.pareado) { guiaAberto = true; montar() }
            }, 700)
        }
        montar()
        Registro.ouvinte = { ui.post { if (::diario.isInitialized) diario.text = Registro.texto() } }
    }

    override fun onPause() {
        super.onPause()
        Registro.ouvinte = null
    }

    private fun montar() {
        raiz.removeAllViews()
        // cabeçalho
        val topo = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        topo.addView(ImageView(this).apply { setImageResource(R.drawable.logo); layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)) })
        topo.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0)
            addView(rotulo("Cassimídia Robô", 24f, texto, true))
            addView(rotulo("O robô do celular · versão ${BuildConfig.VERSION_NAME}", 13f, cinza))
        })
        raiz.addView(topo)
        espaco(18)

        if (!cfg.pareado) { telaParear(); return }

        cartao {
            addView(rotulo("Conectado ao site", 15f, verde, true))
            addView(rotulo(cfg.nomeAparelho ?: "Este celular", 18f, texto, true))
            addView(rotulo("Mande as tarefas pelo site, em Celulares. Este celular faz uma por vez.", 13f, cinza))
        }
        espaco(14)
        if (RoboAcessibilidade.ligada) guiaAberto = false
        if (guiaAberto) { telaGuiaRestritas(); return }

        raiz.addView(rotulo("Antes de ligar, deixe tudo verde:", 15f, texto, true))
        espaco(8)
        item("1. Acessibilidade do robô", RoboAcessibilidade.ligada, "Ligar",
            "Deixa o robô tocar nos botões por você.", AJUDA_ACESSIBILIDADE) {
            // Android 13+: app baixado fora da Play Store precisa de "configurações restritas" liberadas.
            if (Build.VERSION.SDK_INT >= 33) { guiaAberto = true; montar() } else abrirAcessibilidade()
        }
        val podeInstalar = Build.VERSION.SDK_INT < 26 || packageManager.canRequestPackageInstalls()
        item("2. Instalar atualizações sozinho", podeInstalar, "Permitir",
            "O robô se atualiza sozinho.", AJUDA_ATUALIZAR) {
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
        }
        val pm = getSystemService(PowerManager::class.java)
        val semLimite = pm.isIgnoringBatteryOptimizations(packageName)
        item("3. Bateria sem restrição", semLimite, "Permitir",
            "O celular não desliga o robô.", AJUDA_BATERIA) {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }
        espaco(16)

        val ligado = RoboService.rodando || cfg.ligado
        raiz.addView(botao(if (ligado) "Pausar o robô" else "Ligar o robô", if (ligado) amarelo else rosa) {
            if (ligado) { cfg.ligado = false; RoboService.desligar(this) }
            else { cfg.ligado = true; RoboService.ligar(this) }
            ui.postDelayed({ montar() }, 400)
        })
        espaco(18)
        raiz.addView(rotulo("O que o robô fez", 15f, texto, true))
        espaco(6)
        diario = rotulo(Registro.texto().ifBlank { "Nada ainda." }, 12f, cinza).apply { typeface = Typeface.MONOSPACE }
        cartao { addView(diario) }
        espaco(24)
        raiz.addView(botao("Desconectar este celular", painel) {
            cfg.ligado = false; RoboService.desligar(this); cfg.desparear(); montar()
        })
    }

    // ---------- Acessibilidade e o passo a passo das "configurações restritas" ----------
    private fun abrirAcessibilidade() {
        voltouDaAcessibilidade = true
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    /** Abre a tela "Informações do app" do próprio Cassimídia Robô (onde fica o ⋮). */
    private fun abrirDetalhesDoApp() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private fun explicar(titulo: String, msg: String) {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(titulo)
            .setMessage(msg)
            .setPositiveButton("Entendi", null)
            .show()
    }

    /** Android 13+: apps fora da Play Store só ligam a Acessibilidade depois de "Permitir configurações restritas". */
    private fun telaGuiaRestritas() {
        cartao {
            addView(rotulo("Ligar a Acessibilidade", 18f, texto, true))
            addView(rotulo("No Android 13 ou mais novo, o celular esconde a chave da Acessibilidade de apps baixados fora da Play Store. Faça estes 4 passos uma vez só:", 14f, cinza))
        }
        espaco(12)
        passo("1", "Toque no botão abaixo. Abre a tela do Cassimídia Robô nas configurações.")
        raiz.addView(botao("Abrir configurações do app", azul) { abrirDetalhesDoApp() })
        espaco(10)
        passo("2", "Toque nos três pontinhos (⋮), no canto de cima, à direita.")
        passo("3", "Toque em \"Permitir configurações restritas\" e confirme com a senha ou a digital.")
        passo("4", "Volte aqui e toque em \"Ligar\" de novo → Aplicativos instalados → Cassimídia Robô → ligue a chave → Permitir.")
        raiz.addView(botao("Ligar", rosa) { abrirAcessibilidade() })
        espaco(14)
        val nota = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = fundo(painel, amarelo)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        nota.addView(rotulo("Celular Samsung?", 14f, amarelo, true))
        nota.addView(rotulo("Se não aparecer \"Permitir configurações restritas\", o Bloqueador automático da Samsung pode estar ligado (Configurações → Segurança e privacidade → Bloqueador automático). Desligue só enquanto libera o robô e ligue de novo depois.", 13f, texto))
        raiz.addView(nota)
        espaco(10)
        val aviso = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = fundo(painel, rosa)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        aviso.addView(rotulo("Libere só para o Cassimídia Robô.", 14f, rosa, true))
        aviso.addView(rotulo("Essa liberação é para cada app. Não faça isso para um app que você não conhece.", 13f, texto))
        raiz.addView(aviso)
        espaco(16)
        raiz.addView(botao("Voltar", painel) { guiaAberto = false; montar() })
    }

    private fun passo(n: String, s: String) {
        val l = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
        l.addView(TextView(this).apply {
            text = n; textSize = 16f; setTextColor(Color.WHITE); setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(rosa) }
        }, LinearLayout.LayoutParams(dp(32), dp(32)))
        l.addView(rotulo(s, 15f, texto).apply { setPadding(dp(12), dp(4), 0, 0) },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        raiz.addView(l)
        espaco(10)
    }

    private fun telaParear() {
        cartao {
            addView(rotulo("Conectar ao site", 18f, texto, true))
            addView(rotulo("No site do Cassimídia, abra Celulares › Parear celular. Aparece um código de 6 números (vale 10 minutos). Digite aqui. Não precisa de senha.", 14f, cinza))
        }
        espaco(14)
        val campo = EditText(this).apply {
            hint = "Código de 6 números"
            setHintTextColor(cinza); setTextColor(texto); textSize = 26f
            inputType = InputType.TYPE_CLASS_NUMBER
            gravity = Gravity.CENTER
            letterSpacing = 0.3f
            background = fundo(painel, azul)
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        raiz.addView(campo)
        espaco(12)
        val aviso = rotulo("", 14f, rosa)
        raiz.addView(botao("Conectar", rosa) {
            val cod = campo.text.toString().trim()
            if (cod.length < 6) { aviso.text = "Digite os 6 números do site."; return@botao }
            aviso.setTextColor(cinza); aviso.text = "Conectando…"
            Thread {
                try {
                    val nome = "${Build.MANUFACTURER} ${Build.MODEL}"
                    val r = SiteApi { null }.parear(cod, nome)
                    cfg.token = r.getString("token")
                    cfg.aparelhoId = r.optString("aparelho_id")
                    cfg.nomeAparelho = nome
                    cfg.intervaloSinalS = r.optInt("intervalo_sinal_s", 60).coerceAtLeast(15)
                    Registro.log("Celular conectado ao site.")
                    ui.post { montar() }
                } catch (e: Exception) {
                    ui.post { aviso.setTextColor(rosa); aviso.text = "Não conectou: ${e.message}" }
                }
            }.start()
        })
        espaco(8)
        raiz.addView(aviso)
    }

    // ---------- peças da tela ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun espaco(v: Int) = raiz.addView(View(this), LinearLayout.LayoutParams(1, dp(v)))

    private fun rotulo(s: String, tam: Float, cor: Int, negrito: Boolean = false) = TextView(this).apply {
        text = s; textSize = tam; setTextColor(cor); if (negrito) setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(2), 0, dp(2))
    }

    private fun fundo(cor: Int, borda: Int) = GradientDrawable().apply {
        cornerRadius = dp(18).toFloat(); setColor(cor); setStroke(dp(2), borda)
    }

    private fun cartao(conteudo: LinearLayout.() -> Unit) {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = fundo(painel, azul)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        c.conteudo(); raiz.addView(c)
    }

    private fun botao(s: String, cor: Int, acao: () -> Unit) = Button(this).apply {
        text = s; textSize = 18f; setTextColor(Color.WHITE); isAllCaps = false
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(cor, if (cor == rosa) azul else cor)).apply { cornerRadius = dp(28).toFloat() }
        minHeight = dp(58)
        setOnClickListener { acao() }
    }

    private fun item(nome: String, ok: Boolean, botaoTxt: String, explicacao: String, ajuda: String, acao: () -> Unit) {
        val l = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = fundo(painel, if (ok) verde else amarelo); setPadding(dp(14), dp(10), dp(10), dp(10))
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(rotulo((if (ok) "✓ " else "• ") + nome, 15f, if (ok) verde else texto, true))
        col.addView(rotulo(explicacao, 13f, cinza))
        col.addView(TextView(this).apply {
            text = "O que é isso?"; textSize = 13f; setTextColor(ciano); setTypeface(typeface, Typeface.BOLD)
            paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
            setPadding(0, dp(6), dp(12), dp(4))
            setOnClickListener { explicar(nome.substringAfter(". "), ajuda) }
        })
        l.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        if (!ok) l.addView(Button(this).apply {
            text = botaoTxt; isAllCaps = false; setTextColor(Color.WHITE); textSize = 14f
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(azul) }
            setOnClickListener { acao() }
        })
        raiz.addView(l)
        espaco(8)
    }
}
