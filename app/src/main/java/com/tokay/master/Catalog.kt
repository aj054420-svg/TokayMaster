package com.tokay.master

/** Tipos de contenido del catálogo de Tokay Master. */
enum class Tipo {
    FONDO,
    MOVIMIENTO,
    TONO_LLAMADA,
    NOTIFICACION;

    companion object {
        fun fromString(s: String): Tipo = when (s) {
            "fondo" -> FONDO
            "movimiento" -> MOVIMIENTO
            "tono_llamada" -> TONO_LLAMADA
            "notificacion" -> NOTIFICACION
            else -> FONDO
        }
    }
}

/** Un elemento del catálogo: fondo, fondo con movimiento o tono. */
data class CatalogItem(
    val id: String,
    val nombre: String,
    val categoria: String,
    val tipo: Tipo,
    /** Ruta relativa dentro de la PWA, p. ej. "assets/fondos/lobo.jpg". */
    val url: String,
    /** Ruta relativa de la miniatura, o null si no tiene. */
    val miniatura: String?,
    val tamanoBytes: Long,
    /** Duración en segundos (tonos y videos) o null. */
    val duracionSeg: Double?
)

/** Catálogo completo descargado de GitHub Pages. */
data class Catalog(
    val actualizado: String,
    val items: List<CatalogItem>
) {
    val fondos: List<CatalogItem> get() = items.filter { it.tipo == Tipo.FONDO }
    val movimiento: List<CatalogItem> get() = items.filter { it.tipo == Tipo.MOVIMIENTO }
    val tonos: List<CatalogItem> get() = items.filter { it.tipo == Tipo.TONO_LLAMADA }
    val notificaciones: List<CatalogItem> get() = items.filter { it.tipo == Tipo.NOTIFICACION }
}
