package com.tokay.master

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.DisplayMetrics
import android.view.WindowManager
import java.io.File

/** Destino del fondo de pantalla. */
enum class WallpaperTarget {
    HOME, LOCK, BOTH
}

/**
 * Pone un fondo de pantalla con WallpaperManager.
 * Permiso necesario: SET_WALLPAPER (se concede solo al instalar la app).
 */
object WallpaperHelper {

    fun setWallpaper(context: Context, imageFile: File, target: WallpaperTarget): Boolean {
        return try {
            val bitmap = decodeForScreen(context, imageFile) ?: return false
            val wm = WallpaperManager.getInstance(context)
            val flags = when (target) {
                WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                WallpaperTarget.BOTH ->
                    WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
            }
            // FLAG_LOCK solo existe desde Android 7 (API 24) = nuestro minSdk.
            wm.setBitmap(bitmap, null, true, flags)
            try {
                bitmap.recycle()
            } catch (_: Exception) {
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Decodifica la imagen a un tamaño cercano al de la pantalla para no
     * gastar memoria de más (los fondos son verticales 9:16).
     */
    private fun decodeForScreen(context: Context, file: File): Bitmap? {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getMetrics(metrics)
        val targetW = metrics.widthPixels.coerceAtLeast(720)
        val targetH = metrics.heightPixels.coerceAtLeast(1280)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outWidth / sample > targetW * 2 ||
            bounds.outHeight / sample > targetH * 2
        ) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        // Recorta/escala al tamaño exacto de la pantalla si hace falta.
        return if (decoded.width != targetW || decoded.height != targetH) {
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }
    }
}
