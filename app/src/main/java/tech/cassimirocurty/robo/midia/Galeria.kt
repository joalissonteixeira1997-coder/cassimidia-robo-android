package tech.cassimirocurty.robo.midia

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import tech.cassimirocurty.robo.rede.SiteApi
import java.io.File
import java.io.FileInputStream

/**
 * Baixa a foto ou o vídeo da tarefa e põe na galeria do celular (pasta "Cassimidia"),
 * como o item MAIS NOVO — é ele que o robô escolhe depois dentro do Instagram/Kwai/TikTok.
 */
object Galeria {

    fun salvar(ctx: Context, api: SiteApi, url: String, video: Boolean): Uri {
        val ext = if (video) "mp4" else "jpg"
        val tmp = File(ctx.cacheDir, "midia_${System.currentTimeMillis()}.$ext")
        api.baixar(url, tmp)
        try {
            return gravarNaGaleria(ctx, tmp, video)
        } finally {
            tmp.delete()
        }
    }

    private fun gravarNaGaleria(ctx: Context, arq: File, video: Boolean): Uri {
        val nome = "cassimidia_${System.currentTimeMillis()}.${arq.extension}"
        val agora = System.currentTimeMillis()
        val colecao = if (video) {
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val v = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, nome)
            put(MediaStore.MediaColumns.MIME_TYPE, if (video) "video/mp4" else "image/jpeg")
            put(MediaStore.MediaColumns.DATE_ADDED, agora / 1000)
            put(MediaStore.MediaColumns.DATE_MODIFIED, agora / 1000)
            if (Build.VERSION.SDK_INT >= 29) {
                val pasta = if (video) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$pasta/Cassimidia")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val r = ctx.contentResolver
        val uri = r.insert(colecao, v) ?: error("O celular não deixou salvar na galeria.")
        r.openOutputStream(uri)?.use { saida -> FileInputStream(arq).use { it.copyTo(saida) } }
            ?: error("Não consegui gravar o arquivo na galeria.")
        if (Build.VERSION.SDK_INT >= 29) {
            r.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        }
        return uri
    }

    /** Apaga da galeria o arquivo que o robô pôs, depois de postado (não deixa o celular encher). */
    fun apagar(ctx: Context, uri: Uri) {
        try { ctx.contentResolver.delete(uri, null, null) } catch (_: Exception) { }
    }
}
