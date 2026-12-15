package com.tokay.master

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.MediaPlayer
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import java.io.File

/**
 * Servicio de fondo animado (live wallpaper) con DOS videos:
 * uno para la pantalla principal y otro para la pantalla de bloqueo.
 *
 * Android NO permite elegir pantalla para un live wallpaper: el sistema
 * pone el mismo servicio en ambas. El truco de Tokay Master es guardar
 * dos videos (slot principal y slot bloqueo) y que este servicio cambie
 * el video según el estado del teléfono:
 *  - Teléfono bloqueado (pantalla de bloqueo)  -> video de bloqueo.
 *  - Teléfono desbloqueado (pantalla principal) -> video principal.
 * Si solo hay un video configurado, se usa ese en las dos pantallas.
 *
 * Android tampoco permite poner un live wallpaper en silencio: la app
 * guarda los videos y abre la vista previa del sistema
 * (ACTION_CHANGE_LIVE_WALLPAPER), donde el usuario toca
 * "Establecer fondo de pantalla" para confirmar. Una vez activo, cambiar
 * el video de un slot se aplica solo, sin volver a confirmar.
 */
class VideoWallpaperService : WallpaperService() {

    companion object {
        const val PREFS_NAME = "tokay_live_wallpaper"

        /** Clave antigua (un solo video). Se conserva como respaldo/migración. */
        const val KEY_VIDEO_PATH = "video_path"

        const val KEY_HOME_PATH = "video_path_home"
        const val KEY_LOCK_PATH = "video_path_lock"

        /** Último slot que el usuario tocó: la vista previa muestra ese video. */
        const val KEY_LAST_SLOT = "last_slot"
        const val SLOT_HOME = "home"
        const val SLOT_LOCK = "lock"

        private fun prefs(context: Context): SharedPreferences =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        /**
         * Guarda [source] como video del slot indicado (principal, bloqueo
         * o ambos). El video se COPIA a la carpeta interna de la app
         * (filesDir), no a la caché: si Android limpia la caché, el fondo
         * animado no se queda sin video.
         *
         * Llamar desde un hilo en segundo plano (copia un archivo).
         * Devuelve true si quedó guardado.
         */
        fun saveVideoForTarget(
            context: Context,
            source: File,
            target: WallpaperTarget
        ): Boolean {
            return try {
                val dir = File(context.filesDir, "live_wallpaper")
                if (!dir.exists()) dir.mkdirs()
                val editor = prefs(context).edit()
                when (target) {
                    WallpaperTarget.HOME -> {
                        val dest = File(dir, "home.mp4")
                        source.copyTo(dest, overwrite = true)
                        editor.putString(KEY_HOME_PATH, dest.absolutePath)
                        editor.putString(KEY_LAST_SLOT, SLOT_HOME)
                    }
                    WallpaperTarget.LOCK -> {
                        val dest = File(dir, "lock.mp4")
                        source.copyTo(dest, overwrite = true)
                        editor.putString(KEY_LOCK_PATH, dest.absolutePath)
                        editor.putString(KEY_LAST_SLOT, SLOT_LOCK)
                    }
                    WallpaperTarget.BOTH -> {
                        val home = File(dir, "home.mp4")
                        val lock = File(dir, "lock.mp4")
                        source.copyTo(home, overwrite = true)
                        source.copyTo(lock, overwrite = true)
                        editor.putString(KEY_HOME_PATH, home.absolutePath)
                        editor.putString(KEY_LOCK_PATH, lock.absolutePath)
                        editor.putString(KEY_LAST_SLOT, SLOT_HOME)
                    }
                }
                // Compatibilidad: la clave antigua apunta al mismo video.
                editor.putString(KEY_VIDEO_PATH, source.absolutePath)
                editor.apply()
                true
            } catch (_: Exception) {
                false
            }
        }

        /** Compatibilidad con versiones anteriores: un solo video para todo. */
        fun saveVideoPath(context: Context, path: String) {
            prefs(context).edit().putString(KEY_VIDEO_PATH, path).apply()
        }

        fun loadVideoPath(context: Context): String? =
            prefs(context).getString(KEY_VIDEO_PATH, null)

        /**
         * Ruta del video que toca mostrar.
         * [locked] = true si el teléfono está en la pantalla de bloqueo.
         * Si el slot que toca está vacío, se usa el otro; si los dos están
         * vacíos, se usa el video antiguo de la clave de compatibilidad.
         */
        fun loadVideoPathFor(context: Context, locked: Boolean): String? {
            val p = prefs(context)
            val home = p.getString(KEY_HOME_PATH, null)
            val lock = p.getString(KEY_LOCK_PATH, null)
            val chosen = if (locked) lock ?: home else home ?: lock
            return chosen ?: p.getString(KEY_VIDEO_PATH, null)
        }

        /** Video para la vista previa del sistema: el último que se eligió. */
        fun loadPreviewVideoPath(context: Context): String? {
            val p = prefs(context)
            val last = p.getString(KEY_LAST_SLOT, SLOT_HOME)
            return loadVideoPathFor(context, locked = last == SLOT_LOCK)
        }
    }

    override fun onCreateEngine(): Engine = VideoEngine()

    inner class VideoEngine : Engine() {
        private var player: MediaPlayer? = null
        private var surfaceReady = false

        /** Ruta del video que el reproductor tiene cargado ahora mismo. */
        private var currentPath: String? = null

        /**
         * Escucha los cambios de bloqueo/desbloqueo para cambiar de video:
         *  - ACTION_SCREEN_ON: se encendió la pantalla (normalmente sigue
         *    bloqueada -> toca el video de bloqueo).
         *  - ACTION_USER_PRESENT: el usuario ya desbloqueó -> principal.
         *  - ACTION_SCREEN_OFF: se apagó; al volver a encender se reevalúa.
         */
        private val keyguardReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refreshVideo()
            }
        }
        private var receiverRegistered = false

        /**
         * Si el usuario cambia el video de un slot con el fondo ya activo,
         * el cambio se aplica al momento sin volver a confirmar nada.
         */
        private val prefsListener =
            SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
                // Forzar recarga: el archivo del slot se sobrescribe en el
                // mismo sitio, así que la ruta puede no cambiar.
                refreshVideo(force = true)
            }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            surfaceReady = true
            registerReceivers()
            refreshVideo()
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder,
            format: Int,
            width: Int,
            height: Int
        ) {
            super.onSurfaceChanged(holder, format, width, height)
            refreshVideo()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) {
                // Al hacerse visible puede haber cambiado el bloqueo
                // (p. ej. justo al desbloquear): reevaluar qué video toca.
                refreshVideo()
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
            unregisterReceivers()
            releasePlayer()
            super.onDestroy()
        }

        private fun registerReceivers() {
            if (receiverRegistered) return
            try {
                val filter = IntentFilter().apply {
                    addAction(Intent.ACTION_USER_PRESENT)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_SCREEN_OFF)
                }
                registerReceiver(keyguardReceiver, filter)
                receiverRegistered = true
            } catch (_: Exception) {
            }
            try {
                prefs(this@VideoWallpaperService)
                    .registerOnSharedPreferenceChangeListener(prefsListener)
            } catch (_: Exception) {
            }
        }

        private fun unregisterReceivers() {
            if (receiverRegistered) {
                try {
                    unregisterReceiver(keyguardReceiver)
                } catch (_: Exception) {
                }
                receiverRegistered = false
            }
            try {
                prefs(this@VideoWallpaperService)
                    .unregisterOnSharedPreferenceChangeListener(prefsListener)
            } catch (_: Exception) {
            }
        }

        /** ¿El teléfono está en la pantalla de bloqueo ahora mismo? */
        private fun isLocked(): Boolean {
            return try {
                val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                km.isKeyguardLocked
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Carga el video que corresponde (bloqueo/principal, o el último
         * elegido si es la vista previa del sistema). Si ya es el que está
         * cargado, no hace nada.
         */
        private fun refreshVideo(force: Boolean = false) {
            if (!surfaceReady) return
            val path = if (isPreview) {
                loadPreviewVideoPath(this@VideoWallpaperService)
            } else {
                loadVideoPathFor(this@VideoWallpaperService, isLocked())
            } ?: return
            if (!force && path == currentPath && player != null) return
            val file = File(path)
            if (!file.exists()) return
            try {
                val mp = player ?: MediaPlayer().also { player = it }
                mp.reset()
                mp.setDataSource(file.absolutePath)
                mp.setSurface(surfaceHolder.surface)
                mp.isLooping = true
                mp.setVolume(0f, 0f) // el fondo animado no suena
                mp.prepare()
                currentPath = path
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
            currentPath = null
        }
    }
}
