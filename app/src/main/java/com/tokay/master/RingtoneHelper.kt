package com.tokay.master

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import java.io.File
import java.io.FileInputStream

/**
 * Tonos: guardar el MP3 en MediaStore y fijarlo como tono predeterminado.
 *
 * Para fijar un tono como predeterminado Android exige el permiso ESPECIAL
 * WRITE_SETTINGS ("Modificar ajustes del sistema"). No es un permiso normal:
 * no se pide con requestPermissions, se autoriza una sola vez en la pantalla
 * de Ajustes del sistema (ACTION_MANAGE_WRITE_SETTINGS).
 *
 * Flujo en DetailActivity:
 *   1. ensureWriteSettings() -> si ya está autorizado, listo.
 *   2. Si no, se muestra un diálogo en español explicando por qué se pide
 *      y se abre Ajustes; al volver se reintenta.
 *   3. En Android 7-9 (API < 29) además hace falta WRITE_EXTERNAL_STORAGE
 *      para escribir en MediaStore (permiso normal, se pide en ese momento).
 */
object RingtoneHelper {

    /** ¿Ya está autorizado el permiso especial WRITE_SETTINGS? */
    fun canWriteSettings(context: Context): Boolean =
        Settings.System.canWrite(context)

    /** Abre la pantalla de Ajustes para autorizar WRITE_SETTINGS. */
    fun openWriteSettings(activity: Activity, requestCode: Int) {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${activity.packageName}")
        )
        activity.startActivityForResult(intent, requestCode)
    }

    /**
     * Guarda el tono en MediaStore (carpeta Ringtones/ o Notifications/) y
     * devuelve su Uri. Devuelve null si no se pudo guardar.
     */
    fun saveToMediaStore(
        context: Context,
        toneFile: File,
        displayName: String,
        isNotification: Boolean
    ): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                    put(
                        MediaStore.Audio.Media.RELATIVE_PATH,
                        if (isNotification) Environment.DIRECTORY_NOTIFICATIONS
                        else Environment.DIRECTORY_RINGTONES
                    )
                    put(MediaStore.Audio.Media.IS_RINGTONE, if (isNotification) 0 else 1)
                    put(MediaStore.Audio.Media.IS_NOTIFICATION, if (isNotification) 1 else 0)
                    put(MediaStore.Audio.Media.IS_MUSIC, 0)
                }
                val uri = context.contentResolver.insert(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values
                ) ?: return null
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(toneFile).use { input -> input.copyTo(out) }
                } ?: run {
                    context.contentResolver.delete(uri, null, null)
                    return null
                }
                uri
            } else {
                // Android 7-9: copiar a la carpeta pública y registrar con DATA.
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(
                    if (isNotification) Environment.DIRECTORY_NOTIFICATIONS
                    else Environment.DIRECTORY_RINGTONES
                )
                if (!dir.exists()) dir.mkdirs()
                val dest = File(dir, displayName)
                toneFile.copyTo(dest, overwrite = true)
                val values = ContentValues().apply {
                    @Suppress("DEPRECATION")
                    put(MediaStore.Audio.Media.DATA, dest.absolutePath)
                    put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
                    put(MediaStore.Audio.Media.IS_RINGTONE, if (isNotification) 0 else 1)
                    put(MediaStore.Audio.Media.IS_NOTIFICATION, if (isNotification) 1 else 0)
                    put(MediaStore.Audio.Media.IS_MUSIC, 0)
                }
                context.contentResolver.insert(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Fija la Uri como tono predeterminado (llamada o notificación).
     * Exige WRITE_SETTINGS; si no está autorizado lanza SecurityException.
     */
    fun setAsDefault(context: Context, uri: Uri, isNotification: Boolean): Boolean {
        return try {
            val type = if (isNotification) RingtoneManager.TYPE_NOTIFICATION
            else RingtoneManager.TYPE_RINGTONE
            RingtoneManager.setActualDefaultRingtoneUri(context, type, uri)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
