package com.utp.geoalerta.repository

import android.content.Context
import com.utp.geoalerta.model.Usuario
import java.security.MessageDigest
import java.util.Locale

class UsuarioRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun obtenerUsuario(): Usuario {
        val pais = prefs.getString(KEY_PAIS, null)
        val provincia = prefs.getString(KEY_PROVINCIA, null)
        val zonaAnterior = prefs.getString(KEY_ZONA, "") ?: ""

        val paisFinal = pais ?: inferirPais(zonaAnterior)
        val provinciaFinal = provincia ?: inferirProvincia(zonaAnterior, paisFinal)

        return Usuario(
            nombre = prefs.getString(KEY_NOMBRE, "") ?: "",
            correo = prefs.getString(KEY_CORREO, "") ?: "",
            pais = paisFinal,
            provincia = provinciaFinal,
            telefono = prefs.getString(KEY_TELEFONO, "") ?: "",
            notificaciones = prefs.getBoolean(KEY_NOTIFICACIONES, true)
        )
    }

    fun registrarUsuario(usuario: Usuario, password: String) {
        val correoNormalizado = normalizarCorreo(usuario.correo)
        prefs.edit()
            .putString(KEY_NOMBRE, usuario.nombre.trim())
            .putString(KEY_CORREO, correoNormalizado)
            .putString(KEY_PAIS, usuario.pais)
            .putString(KEY_PROVINCIA, usuario.provincia)
            .putString(KEY_ZONA, usuario.zona)
            .putString(KEY_TELEFONO, usuario.telefono.trim())
            .putBoolean(KEY_NOTIFICACIONES, usuario.notificaciones)
            .putString(KEY_PASSWORD_HASH, hashPassword(password))
            .putBoolean(KEY_SESION_ACTIVA, true)
            .apply()
    }

    fun iniciarSesion(correo: String, password: String): Boolean {
        if (!hayCuentaRegistrada()) return false
        val correoGuardado = prefs.getString(KEY_CORREO, "") ?: ""
        val hashGuardado = prefs.getString(KEY_PASSWORD_HASH, "") ?: ""
        val credencialesValidas = correoGuardado == normalizarCorreo(correo) && hashGuardado == hashPassword(password)
        if (credencialesValidas) {
            prefs.edit().putBoolean(KEY_SESION_ACTIVA, true).apply()
        }
        return credencialesValidas
    }

    fun guardarUsuario(usuario: Usuario) {
        prefs.edit()
            .putString(KEY_NOMBRE, usuario.nombre.trim())
            .putString(KEY_CORREO, normalizarCorreo(usuario.correo))
            .putString(KEY_PAIS, usuario.pais)
            .putString(KEY_PROVINCIA, usuario.provincia)
            .putString(KEY_ZONA, usuario.zona)
            .putString(KEY_TELEFONO, usuario.telefono.trim())
            .putBoolean(KEY_NOTIFICACIONES, usuario.notificaciones)
            .putBoolean(KEY_SESION_ACTIVA, true)
            .apply()
    }

    fun cerrarSesion() {
        prefs.edit().putBoolean(KEY_SESION_ACTIVA, false).apply()
    }

    fun hayCuentaRegistrada(): Boolean =
        !prefs.getString(KEY_CORREO, "").isNullOrBlank() && !prefs.getString(KEY_PASSWORD_HASH, "").isNullOrBlank()

    fun haySesionLocal(): Boolean = hayCuentaRegistrada() && prefs.getBoolean(KEY_SESION_ACTIVA, false)

    private fun normalizarCorreo(correo: String): String = correo.trim().lowercase(Locale.ROOT)

    private fun hashPassword(password: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray())
        return bytes.joinToString(separator = "") { "%02x".format(it) }
    }

    private fun inferirPais(zonaAnterior: String): String =
        when {
            zonaAnterior.contains("Colombia", ignoreCase = true) -> "Colombia"
            zonaAnterior.contains("Costa Rica", ignoreCase = true) -> "Costa Rica"
            zonaAnterior.contains("México", ignoreCase = true) -> "México"
            zonaAnterior.contains("Argentina", ignoreCase = true) -> "Argentina"
            zonaAnterior.contains("Chile", ignoreCase = true) -> "Chile"
            zonaAnterior.contains("Perú", ignoreCase = true) -> "Perú"
            zonaAnterior.contains("Ecuador", ignoreCase = true) -> "Ecuador"
            else -> "Panamá"
        }

    private fun inferirProvincia(zonaAnterior: String, pais: String): String {
        val provincia = zonaAnterior.substringBefore(",").trim()
        return provincia.ifBlank {
            when (pais) {
                "Panamá" -> "Panamá"
                "Colombia" -> "Bogotá D.C."
                "Costa Rica" -> "San José"
                "México" -> "Ciudad de México"
                "Argentina" -> "Buenos Aires"
                "Chile" -> "Metropolitana de Santiago"
                "Perú" -> "Lima"
                "Ecuador" -> "Pichincha"
                else -> "Panamá"
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "geoalerta_prefs"
        private const val KEY_NOMBRE = "nombre"
        private const val KEY_CORREO = "correo"
        private const val KEY_PAIS = "pais"
        private const val KEY_PROVINCIA = "provincia"
        private const val KEY_ZONA = "zona"
        private const val KEY_TELEFONO = "telefono"
        private const val KEY_NOTIFICACIONES = "notificaciones"
        private const val KEY_PASSWORD_HASH = "password_hash"
        private const val KEY_SESION_ACTIVA = "sesion_activa"
    }
}
