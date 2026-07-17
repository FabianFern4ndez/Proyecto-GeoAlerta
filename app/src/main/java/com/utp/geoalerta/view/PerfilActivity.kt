package com.utp.geoalerta.view

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.utp.geoalerta.R
import com.utp.geoalerta.model.Usuario
import com.utp.geoalerta.util.LatamLocations
import com.utp.geoalerta.viewmodel.GeoAlertaViewModel
import kotlinx.coroutines.launch

class PerfilActivity : AppCompatActivity() {
    private val viewModel: GeoAlertaViewModel by viewModels()
    private lateinit var etNombre: EditText
    private lateinit var etCorreo: EditText
    private lateinit var spinnerPais: Spinner
    private lateinit var spinnerProvincia: Spinner
    private lateinit var etTelefono: EditText
    private lateinit var swNotif: Switch
    private lateinit var tvZonaActual: TextView
    private var primeraCarga = true
    private var provinciaPendiente: String = "Panamá"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfil)

        etNombre = findViewById(R.id.etNombre)
        etCorreo = findViewById(R.id.etCorreo)
        spinnerPais = findViewById(R.id.spinnerPerfilPais)
        spinnerProvincia = findViewById(R.id.spinnerPerfilProvincia)
        etTelefono = findViewById(R.id.etTelefono)
        swNotif = findViewById(R.id.swNotif)
        tvZonaActual = findViewById(R.id.tvZonaActual)
        val btnGuardar = findViewById<Button>(R.id.btnGuardar)
        val btnCerrarSesion = findViewById<Button>(R.id.btnCerrarSesion)
        val btnVolver = findViewById<Button>(R.id.btnVolverPerfil)

        configurarSpinners("Panamá", "Panamá")

        lifecycleScope.launch {
            viewModel.usuario.collect { usuario ->
                if (primeraCarga) {
                    cargarDatosUsuario(usuario)
                    primeraCarga = false
                }
                tvZonaActual.text = "Zona activa: ${usuario.zona}"
            }
        }

        btnGuardar.setOnClickListener {
            if (guardarPerfil()) {
                Toast.makeText(this, "Perfil actualizado", Toast.LENGTH_SHORT).show()
            }
        }

        btnCerrarSesion.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Cerrar sesión")
                .setMessage("¿Deseas salir de tu perfil en este dispositivo?")
                .setPositiveButton("Salir") { _, _ ->
                    viewModel.cerrarSesion()
                    startActivity(Intent(this, LoginActivity::class.java))
                    finishAffinity()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }

        btnVolver.setOnClickListener { finish() }
    }

    private fun cargarDatosUsuario(usuario: Usuario) {
        etNombre.setText(usuario.nombre)
        etCorreo.setText(usuario.correo)
        etTelefono.setText(usuario.telefono)
        swNotif.isChecked = usuario.notificaciones
        provinciaPendiente = usuario.provincia
        configurarSpinners(usuario.pais, usuario.provincia)
    }

    private fun guardarPerfil(): Boolean {
        val nombre = etNombre.text.toString().trim()
        val correo = etCorreo.text.toString().trim()
        val pais = spinnerPais.selectedItem?.toString().orEmpty()
        val provincia = spinnerProvincia.selectedItem?.toString().orEmpty()
        val telefono = etTelefono.text.toString().trim()

        if (nombre.length < 3) {
            etNombre.error = "Ingresa tu nombre completo"
            etNombre.requestFocus()
            return false
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            etCorreo.error = "Correo no válido"
            etCorreo.requestFocus()
            return false
        }
        if (pais.isBlank() || provincia.isBlank()) {
            Toast.makeText(this, "Selecciona país y provincia", Toast.LENGTH_SHORT).show()
            return false
        }
        if (telefono.isNotBlank() && telefono.length < 7) {
            etTelefono.error = "Teléfono no válido"
            etTelefono.requestFocus()
            return false
        }

        viewModel.guardarPerfil(nombre, correo, pais, provincia, telefono, swNotif.isChecked)
        return true
    }

    private fun configurarSpinners(paisInicial: String, provinciaInicial: String) {
        provinciaPendiente = provinciaInicial
        spinnerPais.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, LatamLocations.paises)

        fun actualizarProvincias(pais: String, provincia: String? = null) {
            val provincias = LatamLocations.provinciasDe(pais)
            spinnerProvincia.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, provincias)
            val posProvincia = LatamLocations.posicionProvincia(pais, provincia.orEmpty())
            spinnerProvincia.setSelection(posProvincia)
            tvZonaActual.text = "Zona activa: ${LatamLocations.zona(pais, provincias.getOrElse(posProvincia) { "" })}"
        }

        spinnerPais.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val pais = LatamLocations.paises[position]
                actualizarProvincias(pais, provinciaPendiente)
                provinciaPendiente = ""
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        spinnerProvincia.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val pais = spinnerPais.selectedItem?.toString().orEmpty()
                val provincia = spinnerProvincia.selectedItem?.toString().orEmpty()
                tvZonaActual.text = "Zona activa: ${LatamLocations.zona(pais, provincia)}"
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        spinnerPais.setSelection(LatamLocations.posicionPais(paisInicial))
        actualizarProvincias(paisInicial, provinciaInicial)
    }

}
