package com.utp.geoalerta.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.utp.geoalerta.model.Comentario
import com.utp.geoalerta.model.Reporte
import com.utp.geoalerta.model.Usuario
import com.utp.geoalerta.repository.ReporteRepository
import com.utp.geoalerta.repository.UsuarioRepository
import com.utp.geoalerta.util.FechaUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GeoAlertaViewModel(app: Application) : AndroidViewModel(app) {
    private val usuarioRepository = UsuarioRepository(app)
    private val reporteRepository = ReporteRepository(app)

    private val _usuario = MutableStateFlow(usuarioRepository.obtenerUsuario())
    val usuario = _usuario.asStateFlow()

    private val _reportes = MutableStateFlow<List<Reporte>>(emptyList())
    val reportes = _reportes.asStateFlow()

    private val _reporteSeleccionado = MutableStateFlow<Reporte?>(null)
    val reporteSeleccionado = _reporteSeleccionado.asStateFlow()

    private val _comentarios = MutableStateFlow<List<Comentario>>(emptyList())
    val comentarios = _comentarios.asStateFlow()

    init {
        cargarReportes()
    }

    fun haySesionLocal(): Boolean = usuarioRepository.haySesionLocal()

    fun hayCuentaRegistrada(): Boolean = usuarioRepository.hayCuentaRegistrada()

    fun registrarUsuario(nombre: String, correo: String, pais: String, provincia: String, telefono: String, password: String, notificaciones: Boolean) {
        val usuario = Usuario(
            nombre = nombre.trim(),
            correo = correo.trim(),
            pais = pais,
            provincia = provincia,
            telefono = telefono.trim(),
            notificaciones = notificaciones
        )
        usuarioRepository.registrarUsuario(usuario, password)
        _usuario.value = usuarioRepository.obtenerUsuario()
    }

    fun iniciarSesion(correo: String, password: String): Boolean {
        val ok = usuarioRepository.iniciarSesion(correo, password)
        if (ok) _usuario.value = usuarioRepository.obtenerUsuario()
        return ok
    }

    fun cerrarSesion() {
        usuarioRepository.cerrarSesion()
        _usuario.value = usuarioRepository.obtenerUsuario()
    }

    fun guardarPerfil(nombre: String, correo: String, pais: String, provincia: String, telefono: String, notificaciones: Boolean) {
        val usuario = Usuario(
            nombre = nombre.trim(),
            correo = correo.trim(),
            pais = pais,
            provincia = provincia,
            telefono = telefono.trim(),
            notificaciones = notificaciones
        )
        usuarioRepository.guardarUsuario(usuario)
        _usuario.value = usuarioRepository.obtenerUsuario()
    }

    fun cargarReportes() {
        viewModelScope.launch {
            _reportes.value = reporteRepository.obtenerReportes()
        }
    }

    fun cargarReporte(id: Long) {
        viewModelScope.launch {
            _reporteSeleccionado.value = reporteRepository.obtenerReportePorId(id)
            _comentarios.value = reporteRepository.obtenerComentarios(id)
        }
    }

    fun registrarReporte(
        tipo: String,
        descripcion: String,
        zona: String,
        afectados: Int,
        latitud: Double,
        longitud: Double,
        imagenPath: String?,
        alGuardar: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val reporte = Reporte(
                tipo = tipo,
                descripcion = descripcion.trim(),
                zona = zona.trim(),
                afectados = afectados,
                fechaHora = FechaUtils.ahora(),
                latitud = latitud,
                longitud = longitud,
                imagenPath = imagenPath,
                estado = "Pendiente",
                validaciones = 0
            )
            val id = reporteRepository.insertarReporte(reporte)
            cargarReportes()
            alGuardar(id)
        }
    }

    fun usuarioYaValido(reporteId: Long): Boolean {
        val usuarioId = usuario.value.correo.ifBlank { usuario.value.nombre }
        return reporteRepository.usuarioYaValido(reporteId, usuarioId)
    }

    fun validarReporte(id: Long, alResultado: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val usuarioId = usuario.value.correo.ifBlank { usuario.value.nombre }
            val validado = reporteRepository.validarReporte(id, usuarioId, FechaUtils.ahora())
            cargarReporte(id)
            cargarReportes()
            alResultado(validado)
        }
    }

    fun eliminarReporte(id: Long) {
        viewModelScope.launch {
            reporteRepository.eliminarReporte(id)
            cargarReportes()
        }
    }

    fun limpiarReportes() {
        viewModelScope.launch {
            reporteRepository.eliminarTodos()
            cargarReportes()
        }
    }

    fun agregarComentario(reporteId: Long, texto: String) {
        val usuarioActual = _usuario.value
        val autor = usuarioActual.nombre.ifBlank { "Usuario GeoAlerta" }
        viewModelScope.launch {
            reporteRepository.insertarComentario(
                Comentario(
                    reporteId = reporteId,
                    autor = autor,
                    texto = texto.trim(),
                    fechaHora = FechaUtils.ahora()
                )
            )
            _comentarios.value = reporteRepository.obtenerComentarios(reporteId)
        }
    }
}
