package com.utp.geoalerta.util

import android.content.Context
import android.net.Uri
import java.io.File

object ImageStorage {
    fun crearArchivoEvidencia(context: Context): File {
        val dir = File(context.filesDir, "evidencias")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "evidencia_${System.currentTimeMillis()}.jpg")
    }

    fun copiarUriAStoragePrivado(context: Context, uri: Uri): String? {
        return try {
            val destino = crearArchivoEvidencia(context)
            context.contentResolver.openInputStream(uri)?.use { input ->
                destino.outputStream().use { output -> input.copyTo(output) }
            }
            destino.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
