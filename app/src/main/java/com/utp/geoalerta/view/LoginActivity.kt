package com.utp.geoalerta.view

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.utp.geoalerta.R
import com.utp.geoalerta.util.LatamLocations
import com.utp.geoalerta.viewmodel.GeoAlertaViewModel

class LoginActivity : AppCompatActivity() {
    private val viewModel: GeoAlertaViewModel by viewModels()
    private var modoRegistro = false

    private lateinit var tvTituloAuth: TextView
    private lateinit var tvSubtituloAuth: TextView
    private lateinit var layoutDatosRegistro: LinearLayout
    private lateinit var etNombre: EditText
    private lateinit var etCorreo: EditText
    private lateinit var etPassword: EditText
    private lateinit var etConfirmarPassword: EditText
    private lateinit var layoutConfirmarPassword: View
    private lateinit var spinnerPais: Spinner
    private lateinit var spinnerProvincia: Spinner
    private lateinit var etTelefono: EditText
    private lateinit var swNotif: Switch
    private lateinit var btnAccionPrincipal: Button
    private lateinit var btnCambiarModo: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        tvTituloAuth = findViewById(R.id.tvTituloAuth)
        tvSubtituloAuth = findViewById(R.id.tvSubtituloAuth)
        layoutDatosRegistro = findViewById(R.id.layoutDatosRegistro)
        etNombre = findViewById(R.id.etAuthNombre)
        etCorreo = findViewById(R.id.etAuthCorreo)
        etPassword = findViewById(R.id.etAuthPassword)
        etConfirmarPassword = findViewById(R.id.etAuthConfirmarPassword)
        layoutConfirmarPassword = findViewById(R.id.layoutAuthConfirmarPassword)
        spinnerPais = findViewById(R.id.spinnerAuthPais)
        spinnerProvincia = findViewById(R.id.spinnerAuthProvincia)
        etTelefono = findViewById(R.id.etAuthTelefono)
        swNotif = findViewById(R.id.swAuthNotif)
        btnAccionPrincipal = findViewById(R.id.btnAuthPrincipal)
        btnCambiarModo = findViewById(R.id.btnCambiarModo)

        configurarSpinners("Panamá", "Panamá")

        modoRegistro = !viewModel.hayCuentaRegistrada()
        configurarModo()

        btnCambiarModo.setOnClickListener {
            modoRegistro = !modoRegistro
            configurarModo()
        }

        btnAccionPrincipal.setOnClickListener {
            if (modoRegistro) registrarCuenta() else iniciarSesion()
        }
    }

    private fun configurarModo() {
        limpiarErrores()
        layoutDatosRegistro.visibility = if (modoRegistro) View.VISIBLE else View.GONE
        layoutConfirmarPassword.visibility = if (modoRegistro) View.VISIBLE else View.GONE

        if (modoRegistro) {
            tvTituloAuth.text = "Crear cuenta"
            tvSubtituloAuth.text = "Registra tu perfil, país y provincia para personalizar las alertas."
            btnAccionPrincipal.text = "Crear cuenta y entrar"
            btnCambiarModo.text = "Ya tengo cuenta"
        } else {
            tvTituloAuth.text = "Iniciar sesión"
            tvSubtituloAuth.text = "Entra a tu perfil de GeoAlerta para continuar."
            btnAccionPrincipal.text = "Entrar"
            btnCambiarModo.text = "Crear una cuenta nueva"
        }
    }

    private fun registrarCuenta() {
        val nombre = etNombre.text.toString().trim()
        val correo = etCorreo.text.toString().trim()
        val password = etPassword.text.toString()
        val confirmar = etConfirmarPassword.text.toString()
        val pais = spinnerPais.selectedItem?.toString().orEmpty()
        val provincia = spinnerProvincia.selectedItem?.toString().orEmpty()
        val telefono = etTelefono.text.toString().trim()

        if (!validarRegistro(nombre, correo, password, confirmar, pais, provincia, telefono)) return

        viewModel.registrarUsuario(nombre, correo, pais, provincia, telefono, password, swNotif.isChecked)
        Toast.makeText(this, "Cuenta creada correctamente", Toast.LENGTH_SHORT).show()
        abrirInicio()
    }

    private fun iniciarSesion() {
        val correo = etCorreo.text.toString().trim()
        val password = etPassword.text.toString()

        if (!validarLogin(correo, password)) return

        if (viewModel.iniciarSesion(correo, password)) {
            abrirInicio()
        } else {
            etPassword.error = "Correo o contraseña incorrectos"
            etPassword.requestFocus()
        }
    }

    private fun validarRegistro(
        nombre: String,
        correo: String,
        password: String,
        confirmar: String,
        pais: String,
        provincia: String,
        telefono: String
    ): Boolean {
        if (nombre.length < 3) {
            etNombre.error = "Ingresa tu nombre completo"
            etNombre.requestFocus()
            return false
        }
        if (!validarLogin(correo, password)) return false
        if (password != confirmar) {
            etConfirmarPassword.error = "Las contraseñas no coinciden"
            etConfirmarPassword.requestFocus()
            return false
        }
        if (pais.isBlank()) {
            Toast.makeText(this, "Selecciona un país", Toast.LENGTH_SHORT).show()
            return false
        }
        if (provincia.isBlank()) {
            Toast.makeText(this, "Selecciona una provincia/departamento", Toast.LENGTH_SHORT).show()
            return false
        }
        if (telefono.isNotBlank() && telefono.length < 7) {
            etTelefono.error = "Teléfono no válido"
            etTelefono.requestFocus()
            return false
        }
        return true
    }

    private fun validarLogin(correo: String, password: String): Boolean {
        if (correo.isBlank()) {
            etCorreo.error = "El correo es obligatorio"
            etCorreo.requestFocus()
            return false
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            etCorreo.error = "Correo no válido"
            etCorreo.requestFocus()
            return false
        }
        if (password.length < 6) {
            etPassword.error = "Mínimo 6 caracteres"
            etPassword.requestFocus()
            return false
        }
        return true
    }

    private fun configurarSpinners(paisInicial: String, provinciaInicial: String) {
        spinnerPais.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, LatamLocations.paises)

        fun actualizarProvincias(pais: String, provincia: String? = null) {
            val provincias = LatamLocations.provinciasDe(pais)
            spinnerProvincia.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, provincias)
            spinnerProvincia.setSelection(LatamLocations.posicionProvincia(pais, provincia.orEmpty()))
        }

        spinnerPais.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                actualizarProvincias(LatamLocations.paises[position])
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        spinnerPais.setSelection(LatamLocations.posicionPais(paisInicial))
        actualizarProvincias(paisInicial, provinciaInicial)
    }

    private fun limpiarErrores() {
        listOf(etNombre, etCorreo, etPassword, etConfirmarPassword, etTelefono).forEach { it.error = null }
    }

    private fun abrirInicio() {
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
    }
}
