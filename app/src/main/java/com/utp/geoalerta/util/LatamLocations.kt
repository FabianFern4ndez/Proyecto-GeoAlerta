package com.utp.geoalerta.util

object LatamLocations {
    data class Coordenadas(val latitud: Double, val longitud: Double)

    private val ubicaciones: LinkedHashMap<String, List<String>> = linkedMapOf(
        "Panamá" to listOf("Bocas del Toro", "Chiriquí", "Coclé", "Colón", "Darién", "Herrera", "Los Santos", "Panamá", "Panamá Oeste", "Veraguas", "Guna Yala", "Emberá-Wounaan", "Ngäbe-Buglé"),
        "Colombia" to listOf("Amazonas", "Antioquia", "Atlántico", "Bogotá D.C.", "Bolívar", "Boyacá", "Caldas", "Cauca", "Cesar", "Córdoba", "Cundinamarca", "Huila", "Magdalena", "Meta", "Nariño", "Norte de Santander", "Santander", "Tolima", "Valle del Cauca"),
        "Costa Rica" to listOf("Alajuela", "Cartago", "Guanacaste", "Heredia", "Limón", "Puntarenas", "San José"),
        "México" to listOf("Aguascalientes", "Baja California", "Chiapas", "Ciudad de México", "Estado de México", "Guanajuato", "Jalisco", "Nuevo León", "Puebla", "Quintana Roo", "Veracruz", "Yucatán"),
        "Argentina" to listOf("Buenos Aires", "CABA", "Córdoba", "Mendoza", "Santa Fe", "Tucumán", "Salta", "Neuquén", "Río Negro"),
        "Chile" to listOf("Arica y Parinacota", "Antofagasta", "Atacama", "Coquimbo", "Valparaíso", "Metropolitana de Santiago", "O'Higgins", "Maule", "Biobío", "Araucanía", "Los Lagos", "Magallanes"),
        "Perú" to listOf("Amazonas", "Arequipa", "Cusco", "La Libertad", "Lambayeque", "Lima", "Piura", "Puno", "Tacna", "Tumbes"),
        "Ecuador" to listOf("Azuay", "El Oro", "Esmeraldas", "Guayas", "Loja", "Manabí", "Pichincha", "Santo Domingo", "Tungurahua"),
        "Guatemala" to listOf("Alta Verapaz", "Baja Verapaz", "Chimaltenango", "Escuintla", "Guatemala", "Huehuetenango", "Izabal", "Petén", "Quetzaltenango", "San Marcos"),
        "Honduras" to listOf("Atlántida", "Choluteca", "Colón", "Comayagua", "Cortés", "Francisco Morazán", "Olancho", "Yoro"),
        "El Salvador" to listOf("Ahuachapán", "Cabañas", "Chalatenango", "Cuscatlán", "La Libertad", "La Paz", "San Miguel", "San Salvador", "Santa Ana", "Sonsonate", "Usulután"),
        "Nicaragua" to listOf("Boaco", "Carazo", "Chinandega", "Estelí", "Granada", "León", "Managua", "Masaya", "Matagalpa", "Rivas"),
        "República Dominicana" to listOf("Distrito Nacional", "Santo Domingo", "Santiago", "La Vega", "Puerto Plata", "San Cristóbal", "San Pedro de Macorís", "La Altagracia"),
        "Brasil" to listOf("Bahía", "Ceará", "Distrito Federal", "Goiás", "Minas Gerais", "Paraná", "Pernambuco", "Río de Janeiro", "Río Grande del Sur", "Santa Catarina", "São Paulo"),
        "Uruguay" to listOf("Artigas", "Canelones", "Colonia", "Maldonado", "Montevideo", "Paysandú", "Rivera", "Rocha", "Salto"),
        "Paraguay" to listOf("Alto Paraná", "Asunción", "Caaguazú", "Central", "Concepción", "Itapúa", "San Pedro"),
        "Bolivia" to listOf("Beni", "Chuquisaca", "Cochabamba", "La Paz", "Oruro", "Pando", "Potosí", "Santa Cruz", "Tarija"),
        "Venezuela" to listOf("Amazonas", "Anzoátegui", "Aragua", "Bolívar", "Carabobo", "Distrito Capital", "Falcón", "Lara", "Mérida", "Miranda", "Táchira", "Zulia")
    )

    private val centrosPais: Map<String, Coordenadas> = mapOf(
        "Panamá" to Coordenadas(8.9824, -79.5199),
        "Colombia" to Coordenadas(4.7110, -74.0721),
        "Costa Rica" to Coordenadas(9.9281, -84.0907),
        "México" to Coordenadas(19.4326, -99.1332),
        "Argentina" to Coordenadas(-34.6037, -58.3816),
        "Chile" to Coordenadas(-33.4489, -70.6693),
        "Perú" to Coordenadas(-12.0464, -77.0428),
        "Ecuador" to Coordenadas(-0.1807, -78.4678),
        "Guatemala" to Coordenadas(14.6349, -90.5069),
        "Honduras" to Coordenadas(14.0723, -87.1921),
        "El Salvador" to Coordenadas(13.6929, -89.2182),
        "Nicaragua" to Coordenadas(12.1140, -86.2362),
        "República Dominicana" to Coordenadas(18.4861, -69.9312),
        "Brasil" to Coordenadas(-15.7939, -47.8828),
        "Uruguay" to Coordenadas(-34.9011, -56.1645),
        "Paraguay" to Coordenadas(-25.2637, -57.5759),
        "Bolivia" to Coordenadas(-16.4897, -68.1193),
        "Venezuela" to Coordenadas(10.4806, -66.9036)
    )

    private val centrosProvincia: Map<String, Coordenadas> = mapOf(
        clave("Panamá", "Bocas del Toro") to Coordenadas(9.3403, -82.2420),
        clave("Panamá", "Chiriquí") to Coordenadas(8.4273, -82.4308),
        clave("Panamá", "Coclé") to Coordenadas(8.5101, -80.3573),
        clave("Panamá", "Colón") to Coordenadas(9.3592, -79.9014),
        clave("Panamá", "Darién") to Coordenadas(8.0000, -77.9000),
        clave("Panamá", "Herrera") to Coordenadas(7.7704, -80.7214),
        clave("Panamá", "Los Santos") to Coordenadas(7.5909, -80.3659),
        clave("Panamá", "Panamá") to Coordenadas(8.9824, -79.5199),
        clave("Panamá", "Panamá Oeste") to Coordenadas(8.8795, -79.7839),
        clave("Panamá", "Veraguas") to Coordenadas(8.1000, -80.9833),
        clave("Panamá", "Guna Yala") to Coordenadas(9.5500, -78.9500),
        clave("Panamá", "Emberá-Wounaan") to Coordenadas(8.4000, -77.7000),
        clave("Panamá", "Ngäbe-Buglé") to Coordenadas(8.6500, -81.7500),
        clave("Colombia", "Bogotá D.C.") to Coordenadas(4.7110, -74.0721),
        clave("Costa Rica", "San José") to Coordenadas(9.9281, -84.0907),
        clave("México", "Ciudad de México") to Coordenadas(19.4326, -99.1332),
        clave("Argentina", "Buenos Aires") to Coordenadas(-34.6037, -58.3816),
        clave("Chile", "Metropolitana de Santiago") to Coordenadas(-33.4489, -70.6693),
        clave("Perú", "Lima") to Coordenadas(-12.0464, -77.0428),
        clave("Ecuador", "Pichincha") to Coordenadas(-0.1807, -78.4678),
        clave("Guatemala", "Guatemala") to Coordenadas(14.6349, -90.5069),
        clave("Honduras", "Francisco Morazán") to Coordenadas(14.0723, -87.1921),
        clave("El Salvador", "San Salvador") to Coordenadas(13.6929, -89.2182),
        clave("Nicaragua", "Managua") to Coordenadas(12.1140, -86.2362),
        clave("República Dominicana", "Distrito Nacional") to Coordenadas(18.4861, -69.9312),
        clave("Brasil", "Distrito Federal") to Coordenadas(-15.7939, -47.8828),
        clave("Uruguay", "Montevideo") to Coordenadas(-34.9011, -56.1645),
        clave("Paraguay", "Asunción") to Coordenadas(-25.2637, -57.5759),
        clave("Bolivia", "La Paz") to Coordenadas(-16.4897, -68.1193),
        clave("Venezuela", "Distrito Capital") to Coordenadas(10.4806, -66.9036)
    )

    val paises: List<String> = ubicaciones.keys.toList()

    fun provinciasDe(pais: String): List<String> = ubicaciones[pais] ?: emptyList()

    fun posicionPais(pais: String): Int = paises.indexOf(pais).takeIf { it >= 0 } ?: 0

    fun posicionProvincia(pais: String, provincia: String): Int =
        provinciasDe(pais).indexOf(provincia).takeIf { it >= 0 } ?: 0

    fun zona(pais: String, provincia: String): String =
        if (provincia.isBlank()) pais else "$provincia, $pais"

    fun coordenadasDe(pais: String, provincia: String): Coordenadas =
        centrosProvincia[clave(pais, provincia)] ?: centrosPais[pais] ?: Coordenadas(8.9824, -79.5199)

    private fun clave(pais: String, provincia: String): String = "$pais|$provincia"
}
