package com.tokay.master

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Descarga catalog.json de GitHub Pages y lo guarda en caché local.
 *
 * - La primera vez necesita internet.
 * - Si no hay internet pero ya hay una copia guardada, usa la copia.
 * - Si no hay internet ni copia, devuelve null y la app muestra el error.
 *
 * Llamar SIEMPRE desde un hilo en segundo plano (hace red y disco).
 */
object CatalogRepository {

    /** URL pública del catálogo (se genera con tools/generar_catalogo.py). */
    const val CATALOG_URL =
        "https://aj054420-svg.github.io/angel-digital-studio/tokay/catalog.json"

    /** Prefijo para construir la URL completa de cada archivo. */
    const val BASE_URL =
        "https://aj054420-svg.github.io/angel-digital-studio/tokay/"

    private const val CACHE_NAME = "catalog.json"
    private const val TIMEOUT_MS = 15000

    fun load(context: Context): Catalog? {
        val cacheFile = File(context.filesDir, CACHE_NAME)
        // 1. Intentar bajarlo fresco.
        val fresh = try {
            download(CATALOG_URL)?.also { json ->
                try {
                    cacheFile.writeText(json)
                } catch (_: Exception) {
                    // Si no se puede guardar la caché, seguimos con lo bajado.
                }
            }
        } catch (_: Exception) {
            null
        }
        // 2. Si no se pudo bajar, usar la copia guardada.
        val json = fresh ?: try {
            if (cacheFile.exists()) cacheFile.readText() else null
        } catch (_: Exception) {
            null
        } ?: return null
        // 3. Parsear.
        return try {
            parse(json)
        } catch (_: Exception) {
            // JSON corrupto: borrar la caché para no repetir el error.
            try {
                cacheFile.delete()
            } catch (_: Exception) {
            }
            null
        }
    }

    private fun download(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn?.disconnect()
        }
    }

    /** Parsea el catalog.json. Visible para pruebas. */
    fun parse(json: String): Catalog {
        val root = JSONObject(json)
        val actualizado = root.optString("actualizado", "")
        val arr: JSONArray = root.getJSONArray("items")
        val items = ArrayList<CatalogItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            items.add(
                CatalogItem(
                    id = o.getString("id"),
                    nombre = o.getString("nombre"),
                    categoria = o.getString("categoria"),
                    tipo = Tipo.fromString(o.getString("tipo")),
                    url = o.getString("url"),
                    miniatura = if (o.isNull("miniatura")) null else o.optString("miniatura"),
                    tamanoBytes = o.optLong("tamano_bytes", 0),
                    duracionSeg = if (o.isNull("duracion_seg")) null else o.optDouble("duracion_seg")
                )
            )
        }
        return Catalog(actualizado, items)
    }
}
