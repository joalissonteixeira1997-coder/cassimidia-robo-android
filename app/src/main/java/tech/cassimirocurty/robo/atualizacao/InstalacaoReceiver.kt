package tech.cassimirocurty.robo.atualizacao

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import tech.cassimirocurty.robo.Config
import tech.cassimirocurty.robo.Registro

/** Resultado da instalação. Se o Android pedir confirmação, abre a janela (a Acessibilidade toca em "Atualizar"). */
class InstalacaoReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmar: Intent? = if (Build.VERSION.SDK_INT >= 33)
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
                confirmar?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (confirmar != null) ctx.startActivity(confirmar)
            }
            PackageInstaller.STATUS_SUCCESS -> { Config(ctx).confirmarAtualizacao = false; Registro.log("App atualizado.") }
            else -> {
                Config(ctx).confirmarAtualizacao = false
                Registro.log("A atualização não instalou: ${intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)}")
            }
        }
    }
}
