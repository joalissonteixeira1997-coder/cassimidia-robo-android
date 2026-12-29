package tech.cassimirocurty.robo

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import tech.cassimirocurty.robo.acessibilidade.Dedos
import tech.cassimirocurty.robo.acessibilidade.PassoFalhou
import tech.cassimirocurty.robo.acessibilidade.RoboAcessibilidade
import tech.cassimirocurty.robo.atualizacao.Atualizador
import tech.cassimirocurty.robo.fluxos.Fluxos
import tech.cassimirocurty.robo.fluxos.Resultado
import tech.cassimirocurty.robo.fluxos.Tarefa
import tech.cassimirocurty.robo.fluxos.TarefaCancelada
import tech.cassimirocurty.robo.rede.SiteApi

/**
 * O robô rodando: fica na notificação, puxa a fila do site, faz uma tarefa por vez,
 * avisa o resultado com print; o intervalo entre posts (1 a 3 min) vem do site.
 */
class RoboService : Service() {

    companion object {
        private const val CANAL = "robo"
        private const val NOTIF = 7
        @Volatile var rodando = false
            private set

        fun ligar(ctx: Context) {
            val i = Intent(ctx, RoboService::class.java)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        }
        fun desligar(ctx: Context) { ctx.stopService(Intent(ctx, RoboService::class.java)) }
    }

    @Volatile private var parar = false
    private var linha: Thread? = null
    private var trava: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        criarCanal()
        val n = notificacao("Ligado · esperando tarefas")
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIF, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else startForeground(NOTIF, n)
        if (linha?.isAlive != true) {
            parar = false
            linha = Thread({ laco() }, "robo").also { it.start() }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        parar = true
        linha?.interrupt()
        rodando = false
        trava?.let { if (it.isHeld) it.release() }
        Registro.log("Robô desligado.")
        super.onDestroy()
    }

    private fun laco() {
        rodando = true
        val cfg = Config(this)
        val api = SiteApi { cfg.token }
        val dedos = Dedos(api)
        var ultimoSinal = 0L
        var ultimaVersao = 0L
        var ultimoPais = 0L
        var pais: Pair<String, String>? = null
        var pausado = false
        Registro.log("Robô ligado.")
        while (!parar) {
            try {
                val agora = System.currentTimeMillis()
                if (agora - ultimoPais > 3600_000L) { pais = api.paisDaInternet() ?: pais; ultimoPais = agora }
                if (agora - ultimoSinal > cfg.intervaloSinalS * 1000L) {
                    pausado = api.sinal(bateria(), carregando(), rede(), pais?.first, pais?.second, null).optBoolean("pausado", false)
                    ultimoSinal = agora
                }
                if (agora - ultimaVersao > 6 * 3600_000L) {
                    ultimaVersao = agora
                    Atualizador.verificar(this, api)
                }
                if (pausado) { atualizarNotif("Pausado pelo site"); dormir(30_000); continue }
                if (!RoboAcessibilidade.ligada) { atualizarNotif("Ligue a Acessibilidade do robô"); dormir(20_000); continue }
                val r = api.proxima()
                val espera = r.optInt("espera_s", 30).coerceAtLeast(15)
                if (r.isNull("tarefa")) {
                    val motivo = r.optString("motivo", "vazia")
                    atualizarNotif(if (motivo == "intervalo") "Pausa entre posts (${espera}s)" else "Ligado · esperando tarefas")
                    dormir(espera * 1000L); continue
                }
                fazer(api, dedos, Tarefa.de(r.getJSONObject("tarefa")))
                // o intervalo de 1 a 3 min entre posts vem do site (espera_s na próxima chamada)
                dormir(15_000)
            } catch (e: InterruptedException) {
                break
            } catch (e: SiteApi.ErroSite) {
                if (e.status == 401) {
                    Registro.log("O site desconectou este celular. Pareie de novo.")
                    cfg.desparear(); break
                }
                Registro.log("Site: ${e.message}"); dormir(30_000)
            } catch (e: Exception) {
                Registro.log("Sem conexão com o site: ${e.message}"); dormir(30_000)
            }
        }
        rodando = false
        stopSelf()
    }

    private fun fazer(api: SiteApi, dedos: Dedos, t: Tarefa) {
        Registro.log("Tarefa ${t.tipo} (${t.id.take(8)}, tentativa ${t.tentativa})")
        atualizarNotif("Fazendo: ${t.tipo}")
        val inicio = System.currentTimeMillis()
        val fluxo = Fluxos.para(t.tipo)
        if (fluxo == null) {
            api.erro(t.id, "Este robô não sabe fazer \"${t.tipo}\". Atualize o app.", null, "outro", null, false)
            return
        }
        val etapa: (String) -> Unit = { nome ->
            atualizarNotif("${t.tipo}: $nome")
            val cancelada = try { api.progresso(t.id, nome) } catch (e: SiteApi.ErroSite) { if (e.status == 401) throw e; false }
            if (cancelada) throw TarefaCancelada()
        }
        segurarTela(true)
        val res: Resultado = try {
            fluxo.executar(this, api, dedos, t, etapa)
        } catch (e: TarefaCancelada) {
            Registro.log("Cancelada no site: parei.")
            RoboAcessibilidade.instancia?.inicio()
            segurarTela(false)
            return
        } catch (e: PassoFalhou) {
            Resultado(false, e.message ?: "Falhou.", e.etapa, e.codigo, e.podeTentarDeNovo, e.botaoEsperado)
        } catch (e: SiteApi.ErroSite) {
            if (e.status == 401) { segurarTela(false); throw e }
            Resultado(false, e.message ?: "Erro do site.", null, if (e.codigo == "midia_falhou") "midia_falhou" else "outro", true)
        } catch (e: java.io.IOException) {
            Resultado(false, "Sem internet: ${e.message}", null, "sem_internet", true)
        } catch (e: Exception) {
            Resultado(false, "Erro: ${e.message}", null, "outro", true)
        } finally {
            segurarTela(false)
        }
        val print = RoboAcessibilidade.instancia?.print()
        // Painel de erros (0.2.1): na falha, os botões que estavam na tela (até 150),
        // para o suporte ver o que mudou. Só leitura; texto de campo editável não vai.
        val arvore = if (res.ok) null else try { RoboAcessibilidade.instancia?.arvoreResumida(150) } catch (e: Exception) { null }
        try {
            if (res.ok) api.concluir(t.id, print, ((System.currentTimeMillis() - inicio) / 1000).toInt())
            else api.erro(t.id, res.mensagem, res.etapa, res.codigo, print, res.podeTentarDeNovo, arvore, res.botaoEsperado)
        } catch (e: Exception) { Registro.log("Não consegui avisar o site: ${e.message}") }
        Registro.log((if (res.ok) "OK: " else "ERRO: ") + res.mensagem)
        RoboAcessibilidade.instancia?.inicio()
    }

    private fun dormir(ms: Long) { try { Thread.sleep(ms) } catch (e: InterruptedException) { throw e } }

    @Suppress("DEPRECATION")
    private fun segurarTela(sim: Boolean) {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (sim) {
            trava = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "cassimidia:tarefa").apply { acquire(10 * 60_000L) }
        } else trava?.let { if (it.isHeld) it.release() }
    }

    private fun carregando(): Boolean = (getSystemService(Context.BATTERY_SERVICE) as BatteryManager).isCharging

    private fun bateria(): Int = (getSystemService(Context.BATTERY_SERVICE) as BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

    private fun rede(): String {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val c = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "sem rede"
        return when {
            c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
            c.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "dados móveis"
            c.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
            else -> "outra"
        }
    }

    private fun criarCanal() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CANAL, "Robô do Cassimídia", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun notificacao(texto: String): Notification {
        val abrir = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CANAL) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setContentTitle("Cassimídia Robô")
            .setContentText(texto)
            .setSmallIcon(android.R.drawable.ic_menu_send)
            .setContentIntent(abrir)
            .setOngoing(true)
            .build()
    }

    private fun atualizarNotif(texto: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIF, notificacao(texto))
    }
}
