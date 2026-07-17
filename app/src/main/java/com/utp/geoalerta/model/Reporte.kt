package com.utp.geoalerta.model

data class Reporte(
    val id: Long = 0,
    val tipo: String,
    val descripcion: String,
    val zona: String,
    val afectados: Int,
    val fechaHora: String,
    val latitud: Double,
    val longitud: Double,
    val imagenPath: String? = null,
    val estado: String = "Pendiente",
    val validaciones: Int = 0
) {
    fun resumen(): String = "$tipo · $zona\n$descripcion\n$fechaHora · $afectados afectado(s) · $validaciones validación(es) · $estado"
}
