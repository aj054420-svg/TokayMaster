package com.tokay.master

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarga bajo demanda + caché local.
 *
 * El APK NO lleva el contenido dentro: cada fondo o tono se baja solo cuando
 * el usuario lo pide, y queda guardado en la caché interna de la app para no
 * volver a bajarlo.
 *
 * Llamar SIEMPRE desde un hilo en segundo plano (hace red y disco).
 */
object DownloadCache {

    private const val TIMEOUT_MS = 30000

    /** URL completa de un elemento del catálogo. */
    fun urlFor(item: CatalogItem): String = CatalogRepository.BASE_URL + item.url

    /** Archivo de caché para un elemento (lo crea si no existe el directorio). */
    fun cacheFile(context: Context, item: CatalogItem): File {
        val dir = File(context.cacheDir, "tokay/${item.tipo.name.lowercase()}")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, fileNameOf(item))
    }

    /** Nombre de archivo seguro dentro de la caché. */
    fun fileNameOf(item: CatalogItem): String = item.url.substringAfterLast("/")

    /** ¿Ya está descargado? */
    fun isCached(context: Context, item: CatalogItem): Boolean {
        val f = cacheFile(context, item)
        return f.exists() && f.length() > 0
    }

    /**
     * Devuelve el archivo local del elemento, descargándolo si hace falta.
     * [onProgress] recibe 0..100. Devuelve null si la descarga falla.
     */
    fun getFile(
        context: Context,
        item: CatalogItem,
        onProgress: ((Int) -> Unit)? = null
    ): File? {
        val target = cacheFile(context, item)
        if (target.exists() && target.length() > 0) return target
        val tmp = File(target.parentFile, target.name + ".tmp")
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlFor(item)).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                requestMethod = "GET"
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(32 * 1024)
                    var read: Int
                    var done = 0L
                    while (input.read(buf).also { read = it } != -1) {
                        output.write(buf, 0, read)
                        done += read
                        if (total > 0) onProgress?.invoke(((done * 100) / total).toInt())
                    }
                }
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            return target
        } catch (_: Exception) {
            try {
                tmp.delete()
            } catch (_: Exception) {
            }
            return null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Guarda una copia del archivo en la carpeta Descargas del teléfono
     * (para el botón "Descargar"). Devuelve true si se guardó.
     */
    fun saveToDownloads(context: Context, source: File, displayName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeFor(displayName))
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI, values
                ) ?: return false
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(source).use { input -> input.copyTo(out) }
                } ?: return false
                true
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS
                )
                if (!dir.exists()) dir.mkdirs()
                val dest = File(dir, displayName)
                source.copyTo(dest, overwrite = true)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun mimeFor(name: String): String = when {
        name.endsWith(".jpg", true) || name.endsWith(".jpeg", true) -> "image/jpeg"
        name.endsWith(".png", true) -> "image/png"
        name.endsWith(".webp", true) -> "image/webp"
        name.endsWith(".mp4", true) -> "video/mp4"
        name.endsWith(".mp3", true) -> "audio/mpeg"
        else -> "application/octet-stream"
    }
}
