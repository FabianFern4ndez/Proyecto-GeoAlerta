package com.utp.geoalerta.view

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.utp.geoalerta.R
import com.utp.geoalerta.model.Reporte
import com.utp.geoalerta.viewmodel.GeoAlertaViewModel
import kotlinx.coroutines.launch

class ListaReportesActivity : AppCompatActivity() {
    private val viewModel: GeoAlertaViewModel by viewModels()
    private var reportesFiltrados: List<Reporte> = emptyList()
    private lateinit var lvReportes: ListView
    private lateinit var tvContador: TextView
    private lateinit var spinnerFiltro: Spinner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lista_reportes)

        lvReportes = findViewById(R.id.lvReportes)
        tvContador = findViewById(R.id.tvContador)
        spinnerFiltro = findViewById(R.id.spinnerFiltro)
        val btnLimpiar = findViewById<Button>(R.id.btnLimpiar)
        val btnVolver = findViewById<Button>(R.id.btnVolver)

        val tipos = listOf("Todos", "Inundación", "Sismo", "Incendio", "Deslizamiento", "Accidente vial", "Otro")
        spinnerFiltro.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tipos)

        lifecycleScope.launch {
            viewModel.reportes.collect { lista -> mostrarReportes(lista) }
        }

        spinnerFiltro.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                mostrarReportes(viewModel.reportes.value)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        lvReportes.setOnItemClickListener { _, _, position, _ ->
            abrirDetalle(reportesFiltrados[position])
        }

        btnLimpiar.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Eliminar todos los reportes")
                .setMessage("¿Deseas eliminar todos los reportes locales? Esta acción se usa solo para limpiar datos de prueba.")
                .setPositiveButton("Eliminar") { _, _ -> viewModel.limpiarReportes() }
                .setNegativeButton("Cancelar", null)
                .show()
        }
        btnVolver.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        viewModel.cargarReportes()
    }

    private fun mostrarReportes(lista: List<Reporte>) {
        val filtro = spinnerFiltro.selectedItem?.toString() ?: "Todos"
        reportesFiltrados = if (filtro == "Todos") lista else lista.filter { it.tipo == filtro }
        lvReportes.adapter = ReporteAdapter(reportesFiltrados)
        tvContador.text = "${reportesFiltrados.size} reporte(s) visibles · ${reportesFiltrados.sumOf { it.validaciones }} validación(es)"
    }

    private fun abrirDetalle(reporte: Reporte) {
        startActivity(Intent(this, DetalleReporteActivity::class.java).putExtra(DetalleReporteActivity.EXTRA_REPORTE_ID, reporte.id))
    }

    private fun confirmarEliminacion(reporte: Reporte) {
        AlertDialog.Builder(this)
            .setTitle("Eliminar reporte")
            .setMessage("¿Deseas eliminar el reporte de ${reporte.tipo} en ${reporte.zona}?")
            .setPositiveButton("Eliminar") { _, _ -> viewModel.eliminarReporte(reporte.id) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private inner class ReporteAdapter(private val datos: List<Reporte>) : BaseAdapter() {
        override fun getCount(): Int = datos.size
        override fun getItem(position: Int): Reporte = datos[position]
        override fun getItemId(position: Int): Long = datos[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: LayoutInflater.from(this@ListaReportesActivity)
                .inflate(R.layout.item_reporte, parent, false)
            val reporte = getItem(position)

            view.findViewById<TextView>(R.id.tvItemTipo).text = reporte.tipo
            view.findViewById<TextView>(R.id.tvItemZona).text = reporte.zona
            view.findViewById<TextView>(R.id.tvItemDescripcion).text = reporte.descripcion
            view.findViewById<TextView>(R.id.tvItemFecha).text = "${reporte.fechaHora} · ${reporte.afectados} afectado(s)"
            view.findViewById<TextView>(R.id.tvItemValidaciones).text = "Validado por ${reporte.validaciones} usuario(s)"
            view.findViewById<TextView>(R.id.tvItemEstado).text = reporte.estado

            val btnValidar = view.findViewById<Button>(R.id.btnItemValidar)
            val yaValidado = viewModel.usuarioYaValido(reporte.id)
            btnValidar.text = if (yaValidado) "Validado por ti" else "Validar"
            btnValidar.isEnabled = !yaValidado
            btnValidar.alpha = if (yaValidado) 0.55f else 1f

            view.findViewById<Button>(R.id.btnItemDetalle).setOnClickListener { abrirDetalle(reporte) }
            btnValidar.setOnClickListener {
                viewModel.validarReporte(reporte.id) { ok ->
                    val mensaje = if (ok) "Reporte validado" else "Ya validaste este reporte"
                    Toast.makeText(this@ListaReportesActivity, mensaje, Toast.LENGTH_SHORT).show()
                }
            }
            view.findViewById<Button>(R.id.btnItemEliminar).setOnClickListener { confirmarEliminacion(reporte) }

            return view
        }
    }
}
