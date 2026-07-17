package com.utp.geoalerta.view

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import com.utp.geoalerta.R
import com.utp.geoalerta.util.ImageStorage
import com.utp.geoalerta.util.LatamLocations
import com.utp.geoalerta.util.LocationHelper
import com.utp.geoalerta.util.NotificationHelper
import com.utp.geoalerta.viewmodel.GeoAlertaViewModel
import java.io.File

class RegistroReporteActivity : AppCompatActivity() {
    private val viewModel: GeoAlertaViewModel by viewModels()

    private lateinit var spinnerPais: Spinner
    private lateinit var spinnerProvincia: Spinner
    private lateinit var tvUbicacion: TextView
    private lateinit var imgEvidencia: ImageView

    private var latitud: Double = LocationHelper.DEFAULT_LAT
    private var longitud: Double = LocationHelper.DEFAULT_LNG
    private var origenUbicacion: String = "Coordenadas aproximadas según zona"
    private var imagenPath: String? = null
    private var fotoPendientePath: String? = null

    private val seleccionarUbicacionMapaLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            if (data != null) {
                latitud = data.getDoubleExtra(SeleccionarUbicacionActivity.EXTRA_LATITUD, latitud)
                longitud = data.getDoubleExtra(SeleccionarUbicacionActivity.EXTRA_LONGITUD, longitud)
                origenUbicacion = "Punto exacto seleccionado en mapa"
                actualizarTextoUbicacion()
                Toast.makeText(this, "Ubicación del reporte seleccionada", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val seleccionarImagenLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val path = ImageStorage.copiarUriAStoragePrivado(this, uri)
            if (path != null) {
                imagenPath = path
                imgEvidencia.setImageURI(Uri.fromFile(File(path)))
                Toast.makeText(this, "Imagen agregada", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "No se pudo copiar la imagen", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private val tomarFotoLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { ok ->
        if (ok && fotoPendientePath != null) {
            imagenPath = fotoPendientePath
            imgEvidencia.setImageURI(Uri.fromFile(File(fotoPendientePath!!)))
            Toast.makeText(this, "Foto agregada", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "No se capturó foto", Toast.LENGTH_SHORT).show()
        }
    }

    private val requestLocationPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true || permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (concedido) usarUbicacionActual() else Toast.makeText(this, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro_reporte)

        val spinnerTipo = findViewById<Spinner>(R.id.spinnerTipo)
        val etDescripcion = findViewById<EditText>(R.id.etDescripcion)
        val etReferencia = findViewById<EditText>(R.id.etReferencia)
        val etAfectados = findViewById<EditText>(R.id.etAfectados)
        val btnUbicacion = findViewById<Button>(R.id.btnUsarUbicacion)
        val btnSeleccionarMapa = findViewById<Button>(R.id.btnSeleccionarMapa)
        val btnSeleccionarImagen = findViewById<Button>(R.id.btnSeleccionarImagen)
        val btnTomarFoto = findViewById<Button>(R.id.btnTomarFoto)
        val btnGuardar = findViewById<Button>(R.id.btnGuardarAlerta)
        val btnCancelar = findViewById<Button>(R.id.btnCancelar)

        spinnerPais = findViewById(R.id.spinnerReportePais)
        spinnerProvincia = findViewById(R.id.spinnerReporteProvincia)
        tvUbicacion = findViewById(R.id.tvUbicacion)
        imgEvidencia = findViewById(R.id.imgEvidencia)

        val tipos = listOf("Inundación", "Sismo", "Incendio", "Deslizamiento", "Accidente vial", "Otro")
        spinnerTipo.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tipos)
        configurarSpinnersZona()

        if (intent.hasExtra(EXTRA_LATITUD) && intent.hasExtra(EXTRA_LONGITUD)) {
            latitud = intent.getDoubleExtra(EXTRA_LATITUD, LocationHelper.DEFAULT_LAT)
            longitud = intent.getDoubleExtra(EXTRA_LONGITUD, LocationHelper.DEFAULT_LNG)
            origenUbicacion = "Punto seleccionado previamente en mapa"
        }
        etReferencia.setText(intent.getStringExtra(EXTRA_ZONA_DEFAULT) ?: "")
        actualizarTextoUbicacion()

        btnUbicacion.setOnClickListener { verificarPermisoYUsarUbicacion() }
        btnSeleccionarMapa.setOnClickListener { abrirSelectorMapa() }
        btnSeleccionarImagen.setOnClickListener { seleccionarImagenLauncher.launch("image/*") }
        btnTomarFoto.setOnClickListener { tomarFoto() }
        btnCancelar.setOnClickListener { finish() }

        btnGuardar.setOnClickListener {
            val descripcion = etDescripcion.text.toString().trim()
            val referencia = etReferencia.text.toString().trim()
            val afectados = etAfectados.text.toString().trim().toIntOrNull()
            val pais = spinnerPais.selectedItem?.toString().orEmpty()
            val provincia = spinnerProvincia.selectedItem?.toString().orEmpty()
            val zonaBase = LatamLocations.zona(pais, provincia)
            val zona = if (referencia.isBlank()) zonaBase else "$referencia · $zonaBase"

            if (descripcion.length < 10) {
                etDescripcion.error = "Describe mejor la emergencia"
                etDescripcion.requestFocus()
                return@setOnClickListener
            }
            if (pais.isBlank() || provincia.isBlank()) {
                Toast.makeText(this, "Selecciona país y provincia", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (afectados == null || afectados < 0) {
                etAfectados.error = "Ingresa un número válido"
                etAfectados.requestFocus()
                return@setOnClickListener
            }

            val tipo = spinnerTipo.selectedItem.toString()
            viewModel.registrarReporte(tipo, descripcion, zona, afectados, latitud, longitud, imagenPath) {
                if (viewModel.usuario.value.notificaciones) {
                    NotificationHelper.mostrarReporteGuardado(this, tipo, zona)
                }
                setResult(RESULT_OK)
                finish()
            }
        }
    }

    private fun configurarSpinnersZona() {
        val usuario = viewModel.usuario.value
        spinnerPais.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, LatamLocations.paises)

        fun actualizarProvincias(pais: String, provinciaPreferida: String? = null) {
            val provincias = LatamLocations.provinciasDe(pais)
            spinnerProvincia.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, provincias)
            spinnerProvincia.setSelection(LatamLocations.posicionProvincia(pais, provinciaPreferida.orEmpty()))
            actualizarCoordenadasDesdeZona()
        }

        spinnerPais.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                actualizarProvincias(LatamLocations.paises[position])
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        spinnerProvincia.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                actualizarCoordenadasDesdeZona()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val paisInicial = usuario.pais.ifBlank { "Panamá" }
        spinnerPais.setSelection(LatamLocations.posicionPais(paisInicial))
        actualizarProvincias(paisInicial, usuario.provincia)
    }

    private fun actualizarCoordenadasDesdeZona() {
        val pais = spinnerPais.selectedItem?.toString().orEmpty()
        val provincia = spinnerProvincia.selectedItem?.toString().orEmpty()
        if (pais.isBlank() || provincia.isBlank()) return
        val coordenadas = LatamLocations.coordenadasDe(pais, provincia)
        latitud = coordenadas.latitud
        longitud = coordenadas.longitud
        origenUbicacion = "Coordenadas aproximadas según país/provincia"
        actualizarTextoUbicacion()
    }

    private fun abrirSelectorMapa() {
        val intent = Intent(this, SeleccionarUbicacionActivity::class.java).apply {
            putExtra(SeleccionarUbicacionActivity.EXTRA_LATITUD, latitud)
            putExtra(SeleccionarUbicacionActivity.EXTRA_LONGITUD, longitud)
        }
        seleccionarUbicacionMapaLauncher.launch(intent)
    }

    private fun verificarPermisoYUsarUbicacion() {
        if (LocationHelper.tienePermisoUbicacion(this)) {
            usarUbicacionActual()
        } else {
            requestLocationPermissions.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun usarUbicacionActual() {
        val ubicacion = LocationHelper.obtenerUltimaUbicacion(this)
        if (ubicacion != null) {
            latitud = ubicacion.latitude
            longitud = ubicacion.longitude
            origenUbicacion = "Ubicación actual del dispositivo"
            actualizarTextoUbicacion()
            Toast.makeText(this, "Ubicación actual cargada", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "No hay ubicación reciente; se mantiene la zona seleccionada", Toast.LENGTH_LONG).show()
        }
    }

    private fun tomarFoto() {
        val archivo = ImageStorage.crearArchivoEvidencia(this)
        fotoPendientePath = archivo.absolutePath
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", archivo)
        tomarFotoLauncher.launch(uri)
    }

    private fun actualizarTextoUbicacion() {
        tvUbicacion.text = "$origenUbicacion\nLat: %.5f  |  Lng: %.5f".format(latitud, longitud)
    }

    companion object {
        const val EXTRA_ZONA_DEFAULT = "zona_default"
        const val EXTRA_LATITUD = "latitud"
        const val EXTRA_LONGITUD = "longitud"
    }
}
