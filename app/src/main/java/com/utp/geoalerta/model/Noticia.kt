package com.utp.geoalerta.model

data class Noticia(
    val id: String,
    val titulo: String,
    val resumen: String,
    val fuente: String,
    val categoria: String,
    val fecha: String,
    val publicadoEn: Long,
    val enlace: String,
    val oficial: Boolean
)
