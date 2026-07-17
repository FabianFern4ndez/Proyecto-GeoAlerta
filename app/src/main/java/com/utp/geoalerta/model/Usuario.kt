package com.utp.geoalerta.model

import com.utp.geoalerta.util.LatamLocations

data class Usuario(
    val nombre: String = "",
    val correo: String = "",
    val pais: String = "Panamá",
    val provincia: String = "Panamá",
    val telefono: String = "",
    val notificaciones: Boolean = true
) {
    val zona: String
        get() = LatamLocations.zona(pais, provincia)
}
