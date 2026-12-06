package com.tokay.master

import android.content.SharedPreferences
import android.media.MediaPlayer
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.io.File

/**
 * Servicio de fondo animado (live wallpaper): reproduce en bucle el video
 * que el usuario eligió en la app.
 *
 * Android NO permite poner un live wallpaper en silencio: la app guarda la
 * ruta del video en preferencias y abre la vista previa del sistema
 * (ACTION_CHANGE_LIVE_WALLPAPER), donde el usuario toca
 * "Establecer fondo de pantalla" para confirmar.
 */
class VideoWallpaperService : WallpaperService() {

    companion object {
        const val PREFS_NAME = "tokay_live_wallpaper"
        const val KEY_VIDEO_PATH = "video_path"

        fun saveVideoPath(service: android.content.Context, path: String) {
            service.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .edit().putString(KEY_VIDEO_PATH, path).apply()
        }

        fun loadVideoPath(service: android.content.Context): String? =
            service.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
                .getString(KEY_VIDEO_PATH, null)
    }

    override fun onCreateEngine(): Engine = VideoEngine()

    inner class VideoEngine : Engine() {
        private var player: MediaPlayer? = null
        private var surfaceReady = false

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            surfaceReady = true
            startPlayer()
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder,
            format: Int,
            width: Int,
            height: Int
        ) {
            super.onSurfaceChanged(holder, format, width, height)
            startPlayer()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) {
                startPlayer()
                try {
                    player?.start()
                } catch (_: Exception) {
                }
            } else {
                try {
                    player?.pause()
                } catch (_: Exception) {
                }
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            surfaceReady = false
            releasePlayer()
        }

        override fun onDestroy() {
            super.onDestroy()
            releasePlayer()
        }

        private fun startPlayer() {
            if (!surfaceReady || player != null) return
            val path = loadVideoPath(this@VideoWallpaperService) ?: return
            val file = File(path)
            if (!file.exists()) return
            try {
                val holder = surfaceHolder
                val mp = MediaPlayer()
                mp.setDataSource(file.absolutePath)
                mp.setSurface(holder.surface)
                mp.isLooping = true
                mp.setVolume(0f, 0f) // el fondo animado no suena
                mp.prepare()
                player = mp
                if (isVisible) mp.start()
            } catch (_: Exception) {
                releasePlayer()
            }
        }

        private fun releasePlayer() {
            try {
                player?.stop()
            } catch (_: Exception) {
            }
            try {
                player?.release()
            } catch (_: Exception) {
            }
            player = null
        }
    }
}
