package com.utp.geoalerta.view

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.utp.geoalerta.R
import com.utp.geoalerta.viewmodel.GeoAlertaViewModel
import kotlinx.coroutines.launch
import java.io.File

class DetalleReporteActivity : AppCompatActivity() {
    private val viewModel: GeoAlertaViewModel by viewModels()
    private var reporteId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalle_reporte)

        reporteId = intent.getLongExtra(EXTRA_REPORTE_ID, -1L)
        if (reporteId == -1L) {
            Toast.makeText(this, "Reporte no encontrado", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val tvTitulo = findViewById<TextView>(R.id.tvTituloDetalle)
        val tvDescripcion = findViewById<TextView>(R.id.tvDescripcionDetalle)
        val tvDatos = findViewById<TextView>(R.id.tvDatosDetalle)
        val imgEvidencia = findViewById<ImageView>(R.id.imgDetalleEvidencia)
        val btnValidar = findViewById<Button>(R.id.btnValidar)
        val btnVerMapa = findViewById<Button>(R.id.btnVerMapa)
        val btnVolver = findViewById<Button>(R.id.btnVolverDetalle)
        val btnEliminar = findViewById<Button>(R.id.btnEliminarDetalle)
        val etComentario = findViewById<EditText>(R.id.etComentario)
        val btnComentar = findViewById<Button>(R.id.btnComentar)
        val lvComentarios = findViewById<ListView>(R.id.lvComentarios)

        lifecycleScope.launch {
            viewModel.reporteSeleccionado.collect { reporte ->
                if (reporte != null) {
                    tvTitulo.text = "${reporte.tipo} - ${reporte.estado}"
                    tvDescripcion.text = reporte.descripcion
                    tvDatos.text = "Zona: ${reporte.zona}\nFecha: ${reporte.fechaHora}\nAfectados: ${reporte.afectados}\nValidaciones: ${reporte.validaciones}\nLat/Lng: %.5f, %.5f".format(reporte.latitud, reporte.longitud)
                    if (!reporte.imagenPath.isNullOrBlank() && File(reporte.imagenPath).exists()) {
                        imgEvidencia.setImageBitmap(BitmapFactory.decodeFile(reporte.imagenPath))
                    } else {
                        imgEvidencia.setImageResource(R.drawable.ic_launcher_foreground)
                    }
                    val yaValidado = viewModel.usuarioYaValido(reporte.id)
                    btnValidar.text = if (yaValidado) "Validado por ti" else "Validar reporte"
                    btnValidar.isEnabled = !yaValidado
                    btnValidar.alpha = if (yaValidado) 0.55f else 1f

                    btnVerMapa.setOnClickListener {
                        val uri = Uri.parse("geo:${reporte.latitud},${reporte.longitud}?q=${reporte.latitud},${reporte.longitud}(${Uri.encode(reporte.tipo)})")
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }
                }
            }
        }

        lifecycleScope.launch {
            viewModel.comentarios.collect { comentarios ->
                val textos = comentarios.map { "${it.autor} (${it.fechaHora})\n${it.texto}" }
                lvComentarios.adapter = ArrayAdapter(this@DetalleReporteActivity, android.R.layout.simple_list_item_1, textos)
            }
        }

        btnValidar.setOnClickListener {
            viewModel.validarReporte(reporteId) { ok ->
                val mensaje = if (ok) "Reporte validado" else "Ya validaste este reporte"
                Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
            }
        }

        btnComentar.setOnClickListener {
            val texto = etComentario.text.toString().trim()
            if (texto.isBlank()) {
                Toast.makeText(this, "Escribe un comentario", Toast.LENGTH_SHORT).show()
            } else {
                viewModel.agregarComentario(reporteId, texto)
                etComentario.text.clear()
            }
        }

        btnEliminar.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Eliminar reporte")
                .setMessage("¿Deseas eliminar este reporte? Esta acción no se puede deshacer.")
                .setPositiveButton("Eliminar") { _, _ ->
                    viewModel.eliminarReporte(reporteId)
                    Toast.makeText(this, "Reporte eliminado", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        btnVolver.setOnClickListener { finish() }
        viewModel.cargarReporte(reporteId)
    }

    companion object {
        const val EXTRA_REPORTE_ID = "reporte_id"
    }
}
