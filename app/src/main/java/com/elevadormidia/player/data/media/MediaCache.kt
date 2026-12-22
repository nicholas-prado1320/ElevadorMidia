package com.elevadormidia.player.data.media

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Guarda as mídias no aparelho para que o player continue rodando sem internet. */
class MediaCache(
    private val dir: File,
    private val download: suspend (url: String, target: File) -> Unit
) {

    /**
     * Devolve o arquivo salvo, baixando-o se for preciso. Com [checksum] (SHA-256), o arquivo só é
     * aceito depois de conferido.
     */
    suspend fun fetch(url: String, checksum: String?): File = withContext(Dispatchers.IO) {
        // O nome não usa nada vindo do servidor diretamente, para não escapar da pasta.
        val target = File(dir, sha256(url.toByteArray().inputStream()))
        if (target.exists()) return@withContext target

        dir.mkdirs()
        // Fica no disco se o download cair, para continuar de onde parou.
        val partial = File(dir, "${target.name}.part")
        download(url, partial)
        if (checksum != null && !sha256(partial.inputStream()).equals(checksum, ignoreCase = true)) {
            partial.delete()
            throw IOException("Arquivo de mídia corrompido")
        }
        if (!partial.renameTo(target)) throw IOException("Não foi possível salvar a mídia")
        target
    }

    /** Apaga do aparelho o que não está em [files]. */
    suspend fun retainOnly(files: Set<File>) = withContext(Dispatchers.IO) {
        dir.listFiles().orEmpty().filterNot { it in files }.forEach { it.delete() }
    }

    private fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        input.use {
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = it.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
