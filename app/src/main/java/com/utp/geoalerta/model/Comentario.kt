package com.utp.geoalerta.model

data class Comentario(
    val id: Long = 0,
    val reporteId: Long,
    val autor: String,
    val texto: String,
    val fechaHora: String
)
