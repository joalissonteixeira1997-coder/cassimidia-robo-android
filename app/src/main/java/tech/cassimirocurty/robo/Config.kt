package tech.cassimirocurty.robo

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * O que o app guarda no celular. Nunca guarda senha de rede social: só o token do aparelho (cel_...),
 * que fica CIFRADO com uma chave do Android Keystore (a chave nunca sai do chip do celular).
 * É o mesmo nível do EncryptedSharedPreferences pedido no CONTRATO.md, sem biblioteca de fora.
 */
class Config(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("cassimidia_robo", Context.MODE_PRIVATE)

    var token: String?
        get() = p.getString("token_cifrado", null)?.let { abrir(it) }
        set(v) = p.edit().apply { if (v == null) remove("token_cifrado") else putString("token_cifrado", fechar(v)) }.apply()

    var aparelhoId: String?
        get() = p.getString("aparelho_id", null)
        set(v) = p.edit().putString("aparelho_id", v).apply()

    var nomeAparelho: String?
        get() = p.getString("nome", null)
        set(v) = p.edit().putString("nome", v).apply()

    /** De quantos em quantos segundos mandar o sinal de vida (o site diz no pareamento; padrão 60). */
    var intervaloSinalS: Int
        get() = p.getInt("intervalo_sinal_s", 60)
        set(v) = p.edit().putInt("intervalo_sinal_s", v).apply()

    /** Robô ligado pelo botão da tela (continua ligado depois de reiniciar o celular). */
    var ligado: Boolean
        get() = p.getBoolean("ligado", false)
        set(v) = p.edit().putBoolean("ligado", v).apply()

    /** Quando o instalador da versão nova estiver aberto, a acessibilidade toca em "Atualizar". */
    var confirmarAtualizacao: Boolean
        get() = p.getBoolean("confirmar_atualizacao", false)
        set(v) = p.edit().putBoolean("confirmar_atualizacao", v).apply()

    val pareado: Boolean get() = !token.isNullOrBlank()

    fun desparear() {
        p.edit().remove("token_cifrado").remove("aparelho_id").remove("nome").putBoolean("ligado", false).apply()
    }

    // ---------- cifra com o Android Keystore (AES-GCM) ----------
    private val apelido = "cassimidia_token"

    private fun chave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(apelido, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(apelido, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build())
        return gen.generateKey()
    }

    private fun fechar(texto: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, chave())
        val dados = c.doFinal(texto.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(dados, Base64.NO_WRAP)
    }

    private fun abrir(guardado: String): String? = try {
        val (iv, dados) = guardado.split(":", limit = 2)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        String(c.doFinal(Base64.decode(dados, Base64.NO_WRAP)), Charsets.UTF_8)
    } catch (_: Exception) { null }
}
