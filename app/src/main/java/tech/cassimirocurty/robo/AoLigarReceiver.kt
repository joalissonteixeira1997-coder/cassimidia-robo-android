package tech.cassimirocurty.robo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Celular reiniciou ou o app foi atualizado: se o robô estava ligado, liga de novo sozinho. */
class AoLigarReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val cfg = Config(ctx)
        if (cfg.pareado && cfg.ligado) {
            Registro.log("Ligando o robô sozinho (${intent.action?.substringAfterLast('.')}).")
            RoboService.ligar(ctx)
        }
    }
}
