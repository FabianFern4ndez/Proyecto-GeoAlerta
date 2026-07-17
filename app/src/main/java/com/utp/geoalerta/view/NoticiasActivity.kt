package com.utp.geoalerta.view

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.utp.geoalerta.R
import com.utp.geoalerta.model.Noticia
import com.utp.geoalerta.viewmodel.NoticiasUiState
import com.utp.geoalerta.viewmodel.NoticiasViewModel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class NoticiasActivity : AppCompatActivity() {
    private val viewModel: NoticiasViewModel by viewModels()
    private lateinit var spinnerCategoria: Spinner
    private lateinit var spinnerFuente: Spinner
    private lateinit var listaNoticias: ListView
    private lateinit var txtEstado: TextView
    private lateinit var txtVacio: TextView
    private lateinit var progreso: ProgressBar
    private lateinit var btnActualizar: Button
    private var noticias: List<Noticia> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_noticias)

        spinnerCategoria = findViewById(R.id.spinnerCategoriaNoticias)
        spinnerFuente = findViewById(R.id.spinnerFuenteNoticias)
        listaNoticias = findViewById(R.id.lvNoticias)
        txtEstado = findViewById(R.id.txtEstadoNoticias)
        txtVacio = findViewById(R.id.txtNoticiasVacio)
        progreso = findViewById(R.id.progressNoticias)
        btnActualizar = findViewById(R.id.btnActualizarNoticias)

        val categorias = listOf(
            "Todas",
            "Alertas",
            "Sismos",
            "Incendios",
            "Lluvias e inundaciones",
            "Deslizamientos",
            "Accidentes",
            "Rescates"
        )
        spinnerCategoria.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, categorias)
        spinnerFuente.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("Todas las fuentes"))

        val listener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                aplicarFiltros()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        spinnerCategoria.onItemSelectedListener = listener
        spinnerFuente.onItemSelectedListener = listener

        btnActualizar.setOnClickListener { viewModel.cargarNoticias(forzar = true) }
        findViewById<Button>(R.id.btnVolverNoticias).setOnClickListener { finish() }

        lifecycleScope.launch {
            viewModel.estado.collect { estado -> renderizarEstado(estado) }
        }
    }

    private fun renderizarEstado(estado: NoticiasUiState) {
        progreso.visibility = if (estado.cargando) View.VISIBLE else View.GONE
        btnActualizar.isEnabled = !estado.cargando
        btnActualizar.text = if (estado.cargando) "Actualizando..." else "Actualizar"
        noticias = estado.noticias
        actualizarFuentes()
        aplicarFiltros()

        txtEstado.text = when {
            estado.cargando && estado.noticias.isEmpty() -> "Consultando fuentes oficiales y medios nacionales..."
            estado.error && estado.noticias.isEmpty() -> "No fue posible consultar las fuentes. Revisa tu conexión e intenta nuevamente."
            estado.error && estado.desdeCache -> "Mostrando información guardada porque algunas fuentes no respondieron."
            estado.error -> "Actualización parcial · algunas fuentes no respondieron."
            estado.desdeCache -> "Información guardada · ${formatearActualizacion(estado.actualizadoEn)}"
            else -> "Actualizado ${formatearActualizacion(estado.actualizadoEn)}"
        }
    }

    private fun actualizarFuentes() {
        val seleccionActual = spinnerFuente.selectedItem?.toString() ?: "Todas las fuentes"
        val fuentes = listOf("Todas las fuentes") + noticias.map { it.fuente }.distinct().sorted()
        spinnerFuente.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, fuentes)
        val indice = fuentes.indexOf(seleccionActual).takeIf { it >= 0 } ?: 0
        spinnerFuente.setSelection(indice, false)
    }

    private fun aplicarFiltros() {
        val categoria = spinnerCategoria.selectedItem?.toString() ?: "Todas"
        val fuente = spinnerFuente.selectedItem?.toString() ?: "Todas las fuentes"
        val filtradas = noticias.filter { noticia ->
            (categoria == "Todas" || noticia.categoria == categoria) &&
                (fuente == "Todas las fuentes" || noticia.fuente == fuente)
        }
        listaNoticias.adapter = NoticiasAdapter(filtradas)
        txtVacio.visibility = if (filtradas.isEmpty() && progreso.visibility != View.VISIBLE) View.VISIBLE else View.GONE
        txtVacio.text = if (noticias.isEmpty()) {
            "No hay noticias disponibles en este momento."
        } else {
            "No hay noticias que coincidan con los filtros seleccionados."
        }
    }

    private fun abrirFuente(noticia: Noticia) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(noticia.enlace)))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "No se encontró una aplicación para abrir el enlace", Toast.LENGTH_SHORT).show()
        }
    }

    private fun formatearActualizacion(timestamp: Long): String {
        if (timestamp <= 0L) return "sin hora disponible"
        val formato = SimpleDateFormat("dd MMM · h:mm a", Locale("es", "PA"))
        formato.timeZone = TimeZone.getTimeZone("America/Panama")
        return formato.format(Date(timestamp))
    }

    private inner class NoticiasAdapter(private val datos: List<Noticia>) : BaseAdapter() {
        override fun getCount(): Int = datos.size
        override fun getItem(position: Int): Noticia = datos[position]
        override fun getItemId(position: Int): Long = getItem(position).id.hashCode().toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: LayoutInflater.from(this@NoticiasActivity)
                .inflate(R.layout.item_noticia, parent, false)
            val noticia = getItem(position)

            val txtCategoria = view.findViewById<TextView>(R.id.txtCategoriaNoticia)
            txtCategoria.text = noticia.categoria
            txtCategoria.setTextColor(ContextCompat.getColor(this@NoticiasActivity, colorCategoria(noticia.categoria)))
            view.findViewById<TextView>(R.id.txtFuenteNoticia).text = if (noticia.oficial) {
                "${noticia.fuente} · Fuente oficial"
            } else {
                noticia.fuente
            }
            view.findViewById<TextView>(R.id.txtFechaNoticia).text = noticia.fecha
            view.findViewById<TextView>(R.id.txtTituloNoticia).text = noticia.titulo
            val resumen = view.findViewById<TextView>(R.id.txtResumenNoticia)
            resumen.text = noticia.resumen
            resumen.visibility = if (noticia.resumen.isBlank()) View.GONE else View.VISIBLE
            view.findViewById<Button>(R.id.btnAbrirNoticia).setOnClickListener { abrirFuente(noticia) }
            view.setOnClickListener { abrirFuente(noticia) }
            return view
        }
    }

    private fun colorCategoria(categoria: String): Int {
        return when (categoria) {
            "Sismos" -> R.color.geo_warning
            "Incendios" -> R.color.geo_danger
            "Lluvias e inundaciones" -> R.color.geo_primary
            "Deslizamientos" -> R.color.geo_accent
            "Accidentes" -> R.color.geo_danger
            "Rescates" -> R.color.geo_success
            else -> R.color.geo_primary_dark
        }
    }
}
