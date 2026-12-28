package tech.cassimirocurty.robo.atualizacao

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import tech.cassimirocurty.robo.BuildConfig
import tech.cassimirocurty.robo.Config
import tech.cassimirocurty.robo.Registro
import tech.cassimirocurty.robo.rede.SiteApi
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

/**
 * Atualização sozinha, como a extensão e o robô do PC:
 * de 6 em 6 horas pergunta ao site a versão nova; se tiver, baixa o APK, confere o SHA-256
 * e instala. Do Android 12 em diante, depois da 1ª vez, instala sem perguntar nada;
 * quando o Android pedir confirmação, a Acessibilidade toca em "Atualizar" sozinha.
 * O robô de versão antiga continua funcionando: atualizar nunca é obrigatório para trabalhar.
 */
object Atualizador {

    fun verificar(ctx: Context, api: SiteApi) {
        try {
            val v = api.versao()
            val nova = v.optInt("versao_code", 0)
            if (nova <= BuildConfig.VERSION_CODE) return
            val url = v.optString("apk_url"); val sha = v.optString("sha256").lowercase()
            if (url.isBlank() || sha.length != 64) { Registro.log("Versão nova sem link ou sem SHA-256: não instalo."); return }
            Registro.log("Baixando a versão ${v.optString("versao_nome", nova.toString())}…")
            val apk = File(ctx.cacheDir, "atualizacao.apk")
            api.baixar(url, apk, timeoutMs = 300_000)
            if (sha256(apk) != sha) { apk.delete(); Registro.log("O arquivo da atualização não bate com o SHA-256: apaguei e não instalei."); return }
            instalar(ctx, apk)
        } catch (e: Exception) {
            Registro.log("Não deu para ver a atualização agora: ${e.message}")
        }
    }

    private fun instalar(ctx: Context, apk: File) {
        val pi = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            s.openWrite("app.apk", 0, apk.length()).use { out -> FileInputStream(apk).use { it.copyTo(out) }; s.fsync(out) }
            Config(ctx).confirmarAtualizacao = true
            val i = Intent(ctx, InstalacaoReceiver::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            s.commit(PendingIntent.getBroadcast(ctx, id, i, flags).intentSender)
        }
        Registro.log("Instalando a versão nova…")
    }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(f).use { ent -> val buf = ByteArray(64 * 1024); while (true) { val n = ent.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
