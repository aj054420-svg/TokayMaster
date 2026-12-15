package com.tokay.master

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import android.widget.VideoView
import java.io.File

/**
 * Vista previa de un elemento + acciones con un toque:
 *  - Fondo: "Poner de fondo" (principal / bloqueo / ambas).
 *  - Con movimiento: "Poner de fondo animado" (principal / bloqueo / ambas;
 *    cada pantalla puede tener su propio video). La primera vez abre la
 *    vista previa del sistema para confirmar; ya activo, se aplica solo.
 *  - Tono: escuchar, "Poner de tono", "Poner de notificación".
 *  - Todos: "Descargar" (guarda una copia en Descargas).
 */
class DetailActivity : Activity() {

    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_NOMBRE = "nombre"
        const val EXTRA_CATEGORIA = "categoria"
        const val EXTRA_TIPO = "tipo"
        const val EXTRA_URL = "url"
        const val EXTRA_MINIATURA = "miniatura"
        const val EXTRA_TAMANO = "tamano_bytes"
        const val EXTRA_DURACION = "duracion_seg"

        private const val REQUEST_WRITE_SETTINGS = 1001
        private const val REQUEST_STORAGE = 1002
    }

    private lateinit var item: CatalogItem
    private var localFile: File? = null
    private var player: MediaPlayer? = null
    private var playing = false

    /** Acción de tono pendiente de autorizar WRITE_SETTINGS (o storage). */
    private var pendingToneNotification: Boolean? = null

    private lateinit var statusView: TextView
    private lateinit var previewImage: ImageView
    private lateinit var previewVideo: VideoView
    private lateinit var btnWallpaper: Button
    private lateinit var btnLiveWallpaper: Button
    private lateinit var btnPlay: Button
    private lateinit var btnRingtone: Button
    private lateinit var btnNotification: Button
    private lateinit var btnDownload: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail)

        item = CatalogItem(
            id = intent.getStringExtra(EXTRA_ID) ?: "",
            nombre = intent.getStringExtra(EXTRA_NOMBRE) ?: "",
            categoria = intent.getStringExtra(EXTRA_CATEGORIA) ?: "",
            tipo = Tipo.fromString(intent.getStringExtra(EXTRA_TIPO) ?: "fondo"),
            url = intent.getStringExtra(EXTRA_URL) ?: "",
            miniatura = intent.getStringExtra(EXTRA_MINIATURA),
            tamanoBytes = intent.getLongExtra(EXTRA_TAMANO, 0),
            duracionSeg = if (intent.hasExtra(EXTRA_DURACION)) {
                intent.getDoubleExtra(EXTRA_DURACION, 0.0)
            } else {
                null
            }
        )

        statusView = findViewById(R.id.detail_status)
        previewImage = findViewById(R.id.detail_image)
        previewVideo = findViewById(R.id.detail_video)
        btnWallpaper = findViewById(R.id.btn_wallpaper)
        btnLiveWallpaper = findViewById(R.id.btn_live_wallpaper)
        btnPlay = findViewById(R.id.btn_play)
        btnRingtone = findViewById(R.id.btn_ringtone)
        btnNotification = findViewById(R.id.btn_notification)
        btnDownload = findViewById(R.id.btn_download)

        findViewById<TextView>(R.id.detail_name).text = item.nombre
        findViewById<TextView>(R.id.detail_category).text = item.categoria
        findViewById<TextView>(R.id.detail_meta).text = buildMeta()

        when (item.tipo) {
            Tipo.FONDO -> {
                previewImage.visibility = View.VISIBLE
                btnWallpaper.visibility = View.VISIBLE
            }
            Tipo.MOVIMIENTO -> {
                previewVideo.visibility = View.VISIBLE
                btnLiveWallpaper.visibility = View.VISIBLE
            }
            Tipo.TONO_LLAMADA, Tipo.NOTIFICACION -> {
                btnPlay.visibility = View.VISIBLE
                btnRingtone.visibility = View.VISIBLE
                btnNotification.visibility = View.VISIBLE
            }
        }
        btnDownload.visibility = View.VISIBLE

        btnWallpaper.setOnClickListener { askWallpaperTarget() }
        btnLiveWallpaper.setOnClickListener { askLiveWallpaperTarget() }
        btnPlay.setOnClickListener { togglePlay() }
        btnRingtone.setOnClickListener { requestSetTone(isNotification = false) }
        btnNotification.setOnClickListener { requestSetTone(isNotification = true) }
        btnDownload.setOnClickListener { downloadCopy() }

        setButtonsEnabled(false)
        statusView.text = getString(R.string.downloading)
        downloadFile()
    }

    private fun buildMeta(): String {
        val size = formatSize(item.tamanoBytes)
        val dur = item.duracionSeg?.let { formatDuration(it) }
        return if (dur != null) "$size · $dur" else size
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        btnWallpaper.isEnabled = enabled
        btnLiveWallpaper.isEnabled = enabled
        btnPlay.isEnabled = enabled
        btnRingtone.isEnabled = enabled
        btnNotification.isEnabled = enabled
        btnDownload.isEnabled = enabled
    }

    /** Baja el archivo (o lo toma de la caché) y muestra la vista previa. */
    private fun downloadFile() {
        Thread {
            val file = DownloadCache.getFile(this, item) { pct ->
                runOnUiThread { statusView.text = "${getString(R.string.downloading)} $pct%" }
            }
            runOnUiThread {
                if (file == null) {
                    statusView.text = getString(R.string.download_error)
                    return@runOnUiThread
                }
                localFile = file
                statusView.text = ""
                setButtonsEnabled(true)
                showPreview(file)
            }
        }.start()
    }

    private fun showPreview(file: File) {
        when (item.tipo) {
            Tipo.FONDO -> {
                val opts = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                var sample = 1
                while (opts.outWidth / sample > 1080 || opts.outHeight / sample > 1920) {
                    sample *= 2
                }
                val real = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeFile(file.absolutePath, real)
                if (bmp != null) previewImage.setImageBitmap(bmp)
            }
            Tipo.MOVIMIENTO -> {
                previewVideo.setVideoPath(file.absolutePath)
                previewVideo.setOnPreparedListener { mp ->
                    mp.isLooping = true
                    previewVideo.start()
                }
            }
            else -> {
                // Los tonos no tienen vista previa visual; solo el botón Escuchar.
            }
        }
    }

    // ---------- Fondos ----------

    private fun askWallpaperTarget() {
        val file = localFile ?: return
        val options = arrayOf(
            getString(R.string.wallpaper_home),
            getString(R.string.wallpaper_lock),
            getString(R.string.wallpaper_both)
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.wallpaper_where)
            .setItems(options) { _, which ->
                val target = when (which) {
                    0 -> WallpaperTarget.HOME
                    1 -> WallpaperTarget.LOCK
                    else -> WallpaperTarget.BOTH
                }
                applyWallpaper(file, target)
            }
            .show()
    }

    private fun applyWallpaper(file: File, target: WallpaperTarget) {
        statusView.text = getString(R.string.downloading)
        Thread {
            val ok = WallpaperHelper.setWallpaper(this, file, target)
            runOnUiThread {
                statusView.text = ""
                Toast.makeText(
                    this,
                    if (ok) R.string.wallpaper_done else R.string.wallpaper_error,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }.start()
    }

    // ---------- Fondo animado ----------

    /**
     * Mismo selector que los fondos estáticos: cada pantalla puede tener
     * su propio video con movimiento.
     */
    private fun askLiveWallpaperTarget() {
        if (localFile == null) return
        val options = arrayOf(
            getString(R.string.wallpaper_home),
            getString(R.string.wallpaper_lock),
            getString(R.string.wallpaper_both)
        )
        AlertDialog.Builder(this)
            .setTitle(R.string.wallpaper_where)
            .setItems(options) { _, which ->
                val target = when (which) {
                    0 -> WallpaperTarget.HOME
                    1 -> WallpaperTarget.LOCK
                    else -> WallpaperTarget.BOTH
                }
                applyLiveWallpaper(target)
            }
            .show()
    }

    private fun applyLiveWallpaper(target: WallpaperTarget) {
        val file = localFile ?: return
        statusView.text = getString(R.string.downloading)
        Thread {
            val ok = VideoWallpaperService.saveVideoForTarget(this, file, target)
            runOnUiThread {
                statusView.text = ""
                if (!ok) {
                    Toast.makeText(
                        this, R.string.wallpaper_error, Toast.LENGTH_SHORT
                    ).show()
                    return@runOnUiThread
                }
                if (isOurLiveWallpaperActive()) {
                    // Ya está activo: el servicio detecta el cambio y lo
                    // aplica solo, sin volver a confirmar en el sistema.
                    val msg = when (target) {
                        WallpaperTarget.HOME -> R.string.live_wallpaper_done_home
                        WallpaperTarget.LOCK -> R.string.live_wallpaper_done_lock
                        WallpaperTarget.BOTH -> R.string.live_wallpaper_done_both
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                } else {
                    // Primera vez: Android pide confirmar en su vista previa.
                    openLiveWallpaperPreview()
                }
            }
        }.start()
    }

    /** ¿El fondo animado de Tokay Master ya es el fondo actual? */
    private fun isOurLiveWallpaperActive(): Boolean {
        return try {
            val info = WallpaperManager.getInstance(this).wallpaperInfo
            info != null &&
                info.packageName == packageName &&
                info.serviceName == VideoWallpaperService::class.java.name
        } catch (_: Exception) {
            false
        }
    }

    private fun openLiveWallpaperPreview() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(this@DetailActivity, VideoWallpaperService::class.java)
            )
        }
        try {
            startActivity(intent)
            Toast.makeText(this, R.string.live_wallpaper_hint, Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(this, R.string.wallpaper_error, Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- Tonos ----------

    private fun togglePlay() {
        val file = localFile ?: return
        if (playing) {
            stopPreview()
            btnPlay.text = getString(R.string.play)
            return
        }
        try {
            stopPreview()
            val mp = MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            mp.setOnCompletionListener {
                playing = false
                btnPlay.text = getString(R.string.play)
            }
            mp.start()
            player = mp
            playing = true
            btnPlay.text = getString(R.string.stop)
        } catch (_: Exception) {
            Toast.makeText(this, R.string.download_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopPreview() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        playing = false
    }

    /**
     * Flujo para poner un tono: primero el permiso especial WRITE_SETTINGS
     * (una sola vez), luego en Android 7-9 el permiso de almacenamiento,
     * y al final guardar en MediaStore + fijar como predeterminado.
     */
    private fun requestSetTone(isNotification: Boolean) {
        if (localFile == null) return
        if (!RingtoneHelper.canWriteSettings(this)) {
            pendingToneNotification = isNotification
            AlertDialog.Builder(this)
                .setTitle(R.string.need_write_settings_title)
                .setMessage(R.string.need_write_settings_msg)
                .setPositiveButton(R.string.need_write_settings_ok) { _, _ ->
                    RingtoneHelper.openWriteSettings(this, REQUEST_WRITE_SETTINGS)
                }
                .setNegativeButton(R.string.need_write_settings_cancel, null)
                .show()
            return
        }
        doSetTone(isNotification)
    }

    private fun doSetTone(isNotification: Boolean) {
        val file = localFile ?: return
        // Android 7-9: hace falta WRITE_EXTERNAL_STORAGE para MediaStore.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            pendingToneNotification = isNotification
            AlertDialog.Builder(this)
                .setTitle(R.string.need_storage_title)
                .setMessage(R.string.need_storage_msg)
                .setPositiveButton(R.string.need_storage_ok) { _, _ ->
                    requestPermissions(
                        arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE),
                        REQUEST_STORAGE
                    )
                }
                .setNegativeButton(R.string.need_write_settings_cancel, null)
                .show()
            return
        }
        statusView.text = getString(R.string.downloading)
        Thread {
            val displayName = DownloadCache.fileNameOf(item)
            val uri = RingtoneHelper.saveToMediaStore(this, file, displayName, isNotification)
            val ok = uri != null && RingtoneHelper.setAsDefault(this, uri, isNotification)
            runOnUiThread {
                statusView.text = ""
                Toast.makeText(
                    this,
                    if (ok) {
                        if (isNotification) R.string.notification_done else R.string.ringtone_done
                    } else {
                        R.string.ringtone_error
                    },
                    Toast.LENGTH_SHORT
                ).show()
            }
        }.start()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_WRITE_SETTINGS) {
            val pending = pendingToneNotification ?: return
            pendingToneNotification = null
            if (RingtoneHelper.canWriteSettings(this)) {
                doSetTone(pending)
            } else {
                Toast.makeText(this, R.string.need_write_settings_denied, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_STORAGE) {
            val pending = pendingToneNotification ?: return
            pendingToneNotification = null
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                doSetTone(pending)
            } else {
                Toast.makeText(this, R.string.need_storage_denied, Toast.LENGTH_LONG).show()
            }
        }
    }

    // ---------- Descargar ----------

    private fun downloadCopy() {
        val file = localFile ?: return
        statusView.text = getString(R.string.downloading)
        Thread {
            val ok = DownloadCache.saveToDownloads(
                this, file, DownloadCache.fileNameOf(item)
            )
            runOnUiThread {
                statusView.text = ""
                Toast.makeText(
                    this,
                    if (ok) R.string.downloaded_to else R.string.download_saved_error,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }.start()
    }

    override fun onPause() {
        super.onPause()
        if (item.tipo == Tipo.MOVIMIENTO) {
            try {
                previewVideo.pause()
            } catch (_: Exception) {
            }
        }
        stopPreview()
    }

    override fun onDestroy() {
        super.onDestroy()
        stopPreview()
    }

    private fun formatSize(bytes: Long): String {
        return if (bytes >= 1024 * 1024) {
            String.format("%.1f MB", bytes / 1048576.0)
        } else {
            "${bytes / 1024} KB"
        }
    }

    private fun formatDuration(seconds: Double): String {
        val total = seconds.toInt()
        return "${total / 60}:${String.format("%02d", total % 60)}"
    }
}
