package tech.cassimirocurty.robo

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Diário do robô: aparece na tela do app (últimas linhas) e no logcat. */
object Registro {
    private const val MAX = 60
    private val linhas = ArrayDeque<String>()
    private val hora = SimpleDateFormat("HH:mm:ss", Locale("pt", "BR"))
    var ouvinte: (() -> Unit)? = null

    @Synchronized
    fun log(msg: String) {
        Log.i("CassimidiaRobo", msg)
        linhas.addFirst("${hora.format(Date())}  $msg")
        while (linhas.size > MAX) linhas.removeLast()
        ouvinte?.invoke()
    }

    @Synchronized
    fun texto(): String = linhas.joinToString("\n")
}
