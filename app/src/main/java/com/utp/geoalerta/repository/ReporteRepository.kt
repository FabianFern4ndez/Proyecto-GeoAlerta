package com.utp.geoalerta.repository

import android.content.Context
import com.utp.geoalerta.data.GeoAlertaDbHelper
import com.utp.geoalerta.model.Comentario
import com.utp.geoalerta.model.Reporte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ReporteRepository(context: Context) {
    private val db = GeoAlertaDbHelper(context.applicationContext)

    suspend fun obtenerReportes(): List<Reporte> = withContext(Dispatchers.IO) { db.obtenerReportes() }

    suspend fun obtenerReportePorId(id: Long): Reporte? = withContext(Dispatchers.IO) { db.obtenerReportePorId(id) }

    suspend fun insertarReporte(reporte: Reporte): Long = withContext(Dispatchers.IO) { db.insertarReporte(reporte) }

    suspend fun eliminarReporte(id: Long): Int = withContext(Dispatchers.IO) { db.eliminarReporte(id) }

    suspend fun eliminarTodos(): Int = withContext(Dispatchers.IO) { db.eliminarTodosReportes() }

    suspend fun validarReporte(id: Long, usuarioId: String, fechaHora: String): Boolean = withContext(Dispatchers.IO) {
        db.validarReporte(id, usuarioId, fechaHora)
    }

    fun usuarioYaValido(reporteId: Long, usuarioId: String): Boolean = db.usuarioYaValido(reporteId, usuarioId)

    suspend fun insertarComentario(comentario: Comentario): Long = withContext(Dispatchers.IO) { db.insertarComentario(comentario) }

    suspend fun obtenerComentarios(reporteId: Long): List<Comentario> = withContext(Dispatchers.IO) { db.obtenerComentarios(reporteId) }
}
