package com.utp.geoalerta.repository

import android.content.Context
import android.os.Build
import android.text.Html
import com.utp.geoalerta.model.Noticia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.IOException
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class NoticiasRepository(context: Context) {
    data class ResultadoNoticias(
        val noticias: List<Noticia>,
        val desdeCache: Boolean,
        val actualizadoEn: Long,
        val huboError: Boolean
    )

    private val prefs = context.applicationContext.getSharedPreferences("geoalerta_noticias", Context.MODE_PRIVATE)
    private val localeEs = Locale("es", "PA")
    private val cacheValidaMs = 10 * 60 * 1000L
    private val maximoCache = 80

    suspend fun obtenerNoticias(forzar: Boolean = false): ResultadoNoticias = withContext(Dispatchers.IO) {
        val cache = leerCache()
        val ultimaActualizacion = prefs.getLong(CLAVE_ACTUALIZACION, 0L)
        val ahora = System.currentTimeMillis()

        if (!forzar && cache.isNotEmpty() && ahora - ultimaActualizacion < cacheValidaMs) {
            return@withContext ResultadoNoticias(cache, true, ultimaActualizacion, false)
        }

        val resultadosPorFuente = coroutineScope {
            listOf(
                async { runCatching { cargarSinaproc() }.getOrDefault(emptyList()) },
                async { runCatching { cargarBomberos() }.getOrDefault(emptyList()) },
                async { runCatching { cargarSismos() }.getOrDefault(emptyList()) },
                async { runCatching { cargarTvn() }.getOrDefault(emptyList()) },
                async { runCatching { cargarTelemetro() }.getOrDefault(emptyList()) }
            ).awaitAll()
        }
        val huboErrorParcial = resultadosPorFuente.count { it.isNotEmpty() } < 3
        val resultados = resultadosPorFuente.flatten()

        val noticias = resultados
            .filter { it.titulo.isNotBlank() && it.enlace.startsWith("http") }
            .distinctBy { normalizarClave("${it.fuente}|${it.titulo}|${it.enlace}") }
            .sortedWith(compareByDescending<Noticia> { it.publicadoEn }.thenBy { it.fuente })
            .take(maximoCache)

        if (noticias.isNotEmpty()) {
            guardarCache(noticias, ahora)
            ResultadoNoticias(noticias, false, ahora, huboErrorParcial)
        } else if (cache.isNotEmpty()) {
            ResultadoNoticias(cache, true, ultimaActualizacion, true)
        } else {
            ResultadoNoticias(emptyList(), false, ahora, true)
        }
    }

    private fun cargarSinaproc(): List<Noticia> {
        val feeds = listOf(
            "https://www.sinaproc.gob.pa/notas-de-prensa-sinaproc/feed/",
            "https://www.sinaproc.gob.pa/notas-de-prensa/feed/",
            "https://www.sinaproc.gob.pa/feed/"
        )
        val paginas = listOf(
            "https://www.sinaproc.gob.pa/notas-de-prensa-sinaproc/",
            "https://www.sinaproc.gob.pa/notas-de-prensa/"
        )
        return cargarFuenteRssHtml(
            feeds = feeds,
            paginas = paginas,
            fuente = "SINAPROC",
            oficial = true,
            limite = 20
        )
    }

    private fun cargarBomberos(): List<Noticia> {
        val feeds = listOf(
            "https://www.bomberos.gob.pa/noticias/feed/",
            "https://www.bomberos.gob.pa/feed/"
        )
        val paginas = listOf("https://www.bomberos.gob.pa/noticias/")
        return cargarFuenteRssHtml(
            feeds = feeds,
            paginas = paginas,
            fuente = "Bomberos de Panamá",
            oficial = true,
            limite = 20
        )
    }

    private fun cargarTvn(): List<Noticia> {
        val paginas = listOf(
            "https://www.tvn-2.com/temas/sistema-nacional-de-proteccion-civil-sinaproc/",
            "https://www.tvn-2.com/temas/cuerpo-de-bomberos-de-panama/"
        )
        return paginas.flatMap { pagina ->
            runCatching {
                parsearHtmlNoticias(descargar(pagina), pagina, "TVN Noticias", false)
            }.getOrDefault(emptyList())
        }.filter(::esRelevante).distinctBy { it.enlace }.take(16)
    }

    private fun cargarTelemetro(): List<Noticia> {
        val paginas = listOf(
            "https://www.telemetro.com/tags/sinaproc",
            "https://www.telemetro.com/tags/incendios"
        )
        return paginas.flatMap { pagina ->
            runCatching {
                parsearHtmlNoticias(descargar(pagina), pagina, "Telemetro", false)
            }.getOrDefault(emptyList())
        }.filter(::esRelevante).distinctBy { it.enlace }.take(16)
    }

    private fun cargarFuenteRssHtml(
        feeds: List<String>,
        paginas: List<String>,
        fuente: String,
        oficial: Boolean,
        limite: Int
    ): List<Noticia> {
        for (feed in feeds) {
            val items = runCatching {
                parsearRss(descargar(feed), fuente, oficial)
            }.getOrDefault(emptyList()).filter(::esRelevante)
            if (items.isNotEmpty()) return items.take(limite)
        }

        for (pagina in paginas) {
            val items = runCatching {
                parsearHtmlNoticias(descargar(pagina), pagina, fuente, oficial)
            }.getOrDefault(emptyList()).filter(::esRelevante)
            if (items.isNotEmpty()) return items.take(limite)
        }

        return emptyList()
    }

    private fun cargarSismos(): List<Noticia> {
        val url = "https://sismosgeociencias.up.ac.pa/"
        val html = descargar(url)
        val filas = Regex("(?is)<tr[^>]*>(.*?)</tr>").findAll(html)
        val noticias = mutableListOf<Noticia>()

        for (fila in filas) {
            val bloque = fila.groupValues[1]
            val celdas = Regex("(?is)<t[dh][^>]*>(.*?)</t[dh]>")
                .findAll(bloque)
                .map { limpiarHtml(it.groupValues[1]) }
                .filter { it.isNotBlank() }
                .toList()

            if (celdas.size < 8) continue
            val estado = celdas[0]
            val fecha = celdas[1]
            val hora = celdas[2]
            val latitud = celdas[3]
            val longitud = celdas[4]
            val profundidad = celdas[5]
            val magnitud = celdas[6]
            val region = celdas[7]
            if (magnitud.toDoubleOrNull() == null || !fecha.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) continue

            val href = Regex("(?is)<a[^>]+href=[\"']([^\"']+)[\"']")
                .find(bloque)?.groupValues?.getOrNull(1)
            val enlace = resolverUrl(url, href ?: url)
            val fechaTexto = "$fecha · $hora"
            val titulo = "Sismo de magnitud $magnitud"
            val resumen = "$estado · $region · Profundidad $profundidad · Coordenadas $latitud, $longitud"

            noticias += Noticia(
                id = idEstable("IGC-UP", enlace, "$fecha$hora$magnitud"),
                titulo = titulo,
                resumen = resumen,
                fuente = "Instituto de Geociencias UP",
                categoria = "Sismos",
                fecha = fechaTexto,
                publicadoEn = parsearFecha("$fecha $hora"),
                enlace = enlace,
                oficial = true
            )
        }

        return noticias.distinctBy { "${it.fecha}|${it.titulo}|${it.resumen}" }.take(20)
    }

    private fun parsearRss(xml: String, fuente: String, oficial: Boolean): List<Noticia> {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        val resultado = mutableListOf<Noticia>()
        var dentroItem = false
        var etiqueta = ""
        var titulo = ""
        var resumen = ""
        var enlace = ""
        var fecha = ""
        var evento = parser.eventType

        while (evento != XmlPullParser.END_DOCUMENT) {
            when (evento) {
                XmlPullParser.START_TAG -> {
                    etiqueta = parser.name.lowercase(Locale.ROOT)
                    if (etiqueta == "item" || etiqueta == "entry") {
                        dentroItem = true
                        titulo = ""
                        resumen = ""
                        enlace = ""
                        fecha = ""
                    } else if (dentroItem && etiqueta == "link") {
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank()) enlace = href
                    }
                }
                XmlPullParser.TEXT -> if (dentroItem) {
                    val texto = parser.text.orEmpty()
                    when (etiqueta) {
                        "title" -> titulo += texto
                        "description", "summary", "content", "encoded", "content:encoded" -> if (resumen.length < 1200) resumen += texto
                        "link" -> if (enlace.isBlank()) enlace += texto
                        "pubdate", "published", "updated", "date", "dc:date" -> fecha += texto
                    }
                }
                XmlPullParser.END_TAG -> {
                    val fin = parser.name.lowercase(Locale.ROOT)
                    if (fin == "item" || fin == "entry") {
                        dentroItem = false
                        val tituloLimpio = limpiarHtml(titulo)
                        val resumenLimpio = limpiarHtml(resumen).take(320)
                        val enlaceLimpio = enlace.trim()
                        if (tituloLimpio.isNotBlank() && enlaceLimpio.startsWith("http")) {
                            resultado += Noticia(
                                id = idEstable(fuente, enlaceLimpio, tituloLimpio),
                                titulo = tituloLimpio,
                                resumen = resumenLimpio,
                                fuente = fuente,
                                categoria = categorizar("$tituloLimpio $resumenLimpio"),
                                fecha = formatearFechaVisible(fecha),
                                publicadoEn = parsearFecha(fecha),
                                enlace = enlaceLimpio,
                                oficial = oficial
                            )
                        }
                    }
                    etiqueta = ""
                }
            }
            evento = parser.next()
        }

        return resultado
    }

    private fun parsearHtmlNoticias(html: String, baseUrl: String, fuente: String, oficial: Boolean): List<Noticia> {
        val resultado = mutableListOf<Noticia>()
        val articulos = Regex("(?is)<article\\b[^>]*>(.*?)</article>").findAll(html).toList()

        if (articulos.isNotEmpty()) {
            for (articulo in articulos) {
                extraerNoticiaDeBloque(articulo.groupValues[1], baseUrl, fuente, oficial)?.let(resultado::add)
            }
        }

        if (resultado.isEmpty()) {
            val encabezados = Regex("(?is)<h[1-4][^>]*>\\s*<a[^>]+href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>\\s*</h[1-4]>")
            for (coincidencia in encabezados.findAll(html)) {
                val href = resolverUrl(baseUrl, coincidencia.groupValues[1])
                val titulo = limpiarHtml(coincidencia.groupValues[2])
                if (titulo.length < 12 || !href.startsWith("http")) continue
                val contextoInicio = (coincidencia.range.first - 300).coerceAtLeast(0)
                val contextoFin = (coincidencia.range.last + 900).coerceAtMost(html.length)
                val contexto = html.substring(contextoInicio, contextoFin)
                val fecha = extraerFechaHtml(contexto)
                val resumen = Regex("(?is)<p[^>]*>(.*?)</p>").find(contexto)?.groupValues?.getOrNull(1)?.let(::limpiarHtml).orEmpty().take(320)
                resultado += Noticia(
                    id = idEstable(fuente, href, titulo),
                    titulo = titulo,
                    resumen = resumen,
                    fuente = fuente,
                    categoria = categorizar("$titulo $resumen"),
                    fecha = formatearFechaVisible(fecha),
                    publicadoEn = parsearFecha(fecha),
                    enlace = href,
                    oficial = oficial
                )
            }
        }

        return resultado.distinctBy { it.enlace }
    }

    private fun extraerNoticiaDeBloque(bloque: String, baseUrl: String, fuente: String, oficial: Boolean): Noticia? {
        val tituloEnlace = Regex("(?is)<h[1-4][^>]*>.*?<a[^>]+href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>.*?</h[1-4]>")
            .find(bloque)
            ?: Regex("(?is)<a[^>]+href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>").find(bloque)
            ?: return null

        val href = resolverUrl(baseUrl, tituloEnlace.groupValues[1])
        val titulo = limpiarHtml(tituloEnlace.groupValues[2])
        if (titulo.length < 12 || !href.startsWith("http")) return null

        val resumen = Regex("(?is)<p[^>]*>(.*?)</p>").find(bloque)?.groupValues?.getOrNull(1)?.let(::limpiarHtml).orEmpty().take(320)
        val fecha = extraerFechaHtml(bloque)

        return Noticia(
            id = idEstable(fuente, href, titulo),
            titulo = titulo,
            resumen = resumen,
            fuente = fuente,
            categoria = categorizar("$titulo $resumen"),
            fecha = formatearFechaVisible(fecha),
            publicadoEn = parsearFecha(fecha),
            enlace = href,
            oficial = oficial
        )
    }

    private fun extraerFechaHtml(bloque: String): String {
        val datetime = Regex("(?is)<time[^>]+datetime=[\"']([^\"']+)[\"']").find(bloque)?.groupValues?.getOrNull(1)
        if (!datetime.isNullOrBlank()) return datetime
        val texto = limpiarHtml(bloque)
        return Regex("(?i)\\b(\\d{1,2}\\s+de\\s+[a-záéíóúñ]+\\s+de\\s+\\d{4}|\\d{1,2}\\s+[a-záéíóúñ]+,?\\s+\\d{4}|\\d{4}-\\d{2}-\\d{2})\\b")
            .find(texto)?.value.orEmpty()
    }

    private fun descargar(url: String): String {
        val conexion = URL(url).openConnection() as HttpURLConnection
        return try {
            conexion.requestMethod = "GET"
            conexion.connectTimeout = 12000
            conexion.readTimeout = 15000
            conexion.instanceFollowRedirects = true
            conexion.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124 Mobile Safari/537.36 GeoAlerta/1.3")
            conexion.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            conexion.setRequestProperty("Accept-Language", "es-PA,es;q=0.9")
            val codigo = conexion.responseCode
            if (codigo !in 200..299) throw IOException("Respuesta HTTP $codigo")
            conexion.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conexion.disconnect()
        }
    }

    private fun esRelevante(noticia: Noticia): Boolean {
        val texto = normalizarClave("${noticia.titulo} ${noticia.resumen}")
        return palabrasRelevantes.any { texto.contains(it) }
    }

    private fun categorizar(texto: String): String {
        val normalizado = normalizarClave(texto)
        return when {
            listOf("sismo", "terremoto", "magnitud", "temblor", "tsunami").any(normalizado::contains) -> "Sismos"
            listOf("incendio", "fuego", "explosion", "humo", "fuga de gas", "material peligroso").any(normalizado::contains) -> "Incendios"
            listOf("inund", "lluvia", "tormenta", "oleaje", "viento", "huracan", "mar de fondo", "crecida", "rio", "quebrada").any(normalizado::contains) -> "Lluvias e inundaciones"
            listOf("desliz", "derrumbe", "movimiento de masa").any(normalizado::contains) -> "Deslizamientos"
            listOf("accidente", "colision", "choque", "transito", "vial").any(normalizado::contains) -> "Accidentes"
            listOf("rescate", "busqueda", "evacuacion", "colapso", "desaparecid").any(normalizado::contains) -> "Rescates"
            else -> "Alertas"
        }
    }

    private fun limpiarHtml(valor: String): String {
        val convertido = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Html.fromHtml(valor, Html.FROM_HTML_MODE_LEGACY).toString()
        } else {
            @Suppress("DEPRECATION")
            Html.fromHtml(valor).toString()
        }
        return convertido.replace(Regex("\\s+"), " ").trim()
    }

    private fun resolverUrl(baseUrl: String, href: String): String {
        return runCatching { URL(URL(baseUrl), href.trim()).toString() }.getOrDefault(href.trim())
    }

    private fun normalizarClave(valor: String): String {
        return Normalizer.normalize(valor.lowercase(localeEs), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun idEstable(fuente: String, enlace: String, titulo: String): String {
        return UUID.nameUUIDFromBytes("$fuente|$enlace|$titulo".toByteArray(Charsets.UTF_8)).toString()
    }

    private fun parsearFecha(valor: String): Long {
        val limpio = valor.trim()
        if (limpio.isBlank()) return 0L
        val patrones = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, d MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd h:mm:ssa",
            "yyyy-MM-dd",
            "dd 'de' MMMM 'de' yyyy",
            "d 'de' MMMM 'de' yyyy",
            "dd MMMM yyyy",
            "d MMMM yyyy"
        )

        for (patron in patrones) {
            val locales = if (patron.startsWith("EEE")) listOf(Locale.US, localeEs) else listOf(localeEs, Locale.US)
            for (locale in locales) {
                val formato = SimpleDateFormat(patron, locale)
                formato.isLenient = true
                formato.timeZone = TimeZone.getTimeZone("America/Panama")
                val fecha = runCatching { formato.parse(limpio)?.time }.getOrNull()
                if (fecha != null) return fecha
            }
        }
        return 0L
    }

    private fun formatearFechaVisible(valor: String): String {
        val timestamp = parsearFecha(valor)
        if (timestamp == 0L) return valor.trim().ifBlank { "Fecha no disponible" }
        val formato = SimpleDateFormat("dd MMM yyyy · h:mm a", localeEs)
        formato.timeZone = TimeZone.getTimeZone("America/Panama")
        return formato.format(timestamp)
    }

    private fun guardarCache(noticias: List<Noticia>, actualizadoEn: Long) {
        val arreglo = JSONArray()
        noticias.take(maximoCache).forEach { noticia ->
            arreglo.put(JSONObject().apply {
                put("id", noticia.id)
                put("titulo", noticia.titulo)
                put("resumen", noticia.resumen)
                put("fuente", noticia.fuente)
                put("categoria", noticia.categoria)
                put("fecha", noticia.fecha)
                put("publicadoEn", noticia.publicadoEn)
                put("enlace", noticia.enlace)
                put("oficial", noticia.oficial)
            })
        }
        prefs.edit()
            .putString(CLAVE_CACHE, arreglo.toString())
            .putLong(CLAVE_ACTUALIZACION, actualizadoEn)
            .apply()
    }

    private fun leerCache(): List<Noticia> {
        val texto = prefs.getString(CLAVE_CACHE, null) ?: return emptyList()
        return runCatching {
            val arreglo = JSONArray(texto)
            buildList {
                for (i in 0 until arreglo.length()) {
                    val item = arreglo.getJSONObject(i)
                    add(
                        Noticia(
                            id = item.optString("id"),
                            titulo = item.optString("titulo"),
                            resumen = item.optString("resumen"),
                            fuente = item.optString("fuente"),
                            categoria = item.optString("categoria", "Alertas"),
                            fecha = item.optString("fecha"),
                            publicadoEn = item.optLong("publicadoEn"),
                            enlace = item.optString("enlace"),
                            oficial = item.optBoolean("oficial")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private const val CLAVE_CACHE = "cache"
        private const val CLAVE_ACTUALIZACION = "actualizacion"
        private val palabrasRelevantes = listOf(
            "alerta", "aviso", "prevencion", "emergencia", "incidente", "riesgo", "sinaproc",
            "sismo", "terremoto", "temblor", "magnitud", "tsunami", "incendio", "fuego", "explosion",
            "humo", "fuga de gas", "material peligroso", "inund", "lluvia", "tormenta", "oleaje", "viento",
            "huracan", "mar de fondo", "crecida", "rio", "quebrada", "desliz", "derrumbe", "accidente",
            "colision", "choque", "transito", "rescate", "busqueda", "evacuacion", "colapso", "desaparecid"
        )
    }
}
