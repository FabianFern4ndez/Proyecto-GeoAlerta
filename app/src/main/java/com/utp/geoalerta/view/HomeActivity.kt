package com.utp.geoalerta.view

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.utp.geoalerta.R
import com.utp.geoalerta.model.Reporte
import com.utp.geoalerta.util.DistanceUtils
import com.utp.geoalerta.util.LatamLocations
import com.utp.geoalerta.util.LocationHelper
import com.utp.geoalerta.util.NotificationHelper
import com.utp.geoalerta.viewmodel.GeoAlertaViewModel
import kotlinx.coroutines.launch

class HomeActivity : AppCompatActivity(), OnMapReadyCallback {
    private val viewModel: GeoAlertaViewModel by viewModels()
    private var mapaPreview: GoogleMap? = null
    private var centroPreview = LatLng(LocationHelper.DEFAULT_LAT, LocationHelper.DEFAULT_LNG)
    private var reportesPreview: List<Reporte> = emptyList()

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    private val registroLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            Toast.makeText(this, "Reporte registrado exitosamente", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)
        if (!viewModel.haySesionLocal()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        NotificationHelper.crearCanal(this)
        solicitarPermisoNotificaciones()

        val txtBienvenida = findViewById<TextView>(R.id.txtBienvenida)
        val txtZona = findViewById<TextView>(R.id.txtZonaUsuario)
        val txtActivos = findViewById<TextView>(R.id.txtReportesActivos)
        val txtValidados = findViewById<TextView>(R.id.txtReportesValidados)
        val txtPendientes = findViewById<TextView>(R.id.txtReportesPendientes)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.mapPreviewFragment) as SupportMapFragment
        mapFragment.getMapAsync(this)

        val abrirMapaCompleto = View.OnClickListener {
            startActivity(Intent(this, MapaActivity::class.java))
        }
        findViewById<View>(R.id.mapPreviewContainer).setOnClickListener(abrirMapaCompleto)
        findViewById<View>(R.id.mapPreviewTouchArea).setOnClickListener(abrirMapaCompleto)

        lifecycleScope.launch {
            viewModel.usuario.collect { usuario ->
                txtBienvenida.text = if (usuario.nombre.isBlank()) "Bienvenido" else "Hola, ${usuario.nombre}"
                txtZona.text = "Monitoreando ${usuario.zona}"
                val coordenadasZona = LatamLocations.coordenadasDe(usuario.pais, usuario.provincia)
                centroPreview = LatLng(coordenadasZona.latitud, coordenadasZona.longitud)
                actualizarMapaPreview()
            }
        }

        lifecycleScope.launch {
            viewModel.reportes.collect { reportes ->
                reportesPreview = reportes
                val usuario = viewModel.usuario.value
                val ultimaUbicacion = if (LocationHelper.tienePermisoUbicacion(this@HomeActivity)) {
                    LocationHelper.obtenerUltimaUbicacion(this@HomeActivity)
                } else {
                    null
                }

                val baseLat: Double
                val baseLng: Double
                if (ultimaUbicacion != null) {
                    baseLat = ultimaUbicacion.latitude
                    baseLng = ultimaUbicacion.longitude
                } else {
                    val coordenadasZona = LatamLocations.coordenadasDe(usuario.pais, usuario.provincia)
                    baseLat = coordenadasZona.latitud
                    baseLng = coordenadasZona.longitud
                }

                centroPreview = LatLng(baseLat, baseLng)
                val cercanos = reportes.count { reporte ->
                    DistanceUtils.distanciaKm(baseLat, baseLng, reporte.latitud, reporte.longitud) <= 25.0
                }

                txtActivos.text = reportes.size.toString()
                txtValidados.text = reportes.count { it.estado == "Validado" }.toString()
                txtPendientes.text = cercanos.toString()
                actualizarMapaPreview()
            }
        }

        findViewById<Button>(R.id.btnLista).setOnClickListener {
            startActivity(Intent(this, ListaReportesActivity::class.java))
        }

        findViewById<Button>(R.id.btnNuevaAlerta).setOnClickListener {
            registroLauncher.launch(Intent(this, RegistroReporteActivity::class.java))
        }

        findViewById<Button>(R.id.btnPerfil).setOnClickListener {
            startActivity(Intent(this, PerfilActivity::class.java))
        }

        findViewById<Button>(R.id.btnNoticias).setOnClickListener {
            startActivity(Intent(this, NoticiasActivity::class.java))
        }

        findViewById<Button>(R.id.btnEmergencia).setOnClickListener {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:911"))
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                Toast.makeText(this, "No se puede abrir el marcador", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.cargarReportes()
    }

    override fun onMapReady(map: GoogleMap) {
        mapaPreview = map
        map.uiSettings.isScrollGesturesEnabled = false
        map.uiSettings.isZoomGesturesEnabled = false
        map.uiSettings.isRotateGesturesEnabled = false
        map.uiSettings.isTiltGesturesEnabled = false
        map.uiSettings.isZoomControlsEnabled = false
        map.uiSettings.isCompassEnabled = false
        map.uiSettings.isMapToolbarEnabled = false
        actualizarMapaPreview()
    }

    private fun actualizarMapaPreview() {
        val map = mapaPreview ?: return
        map.clear()
        reportesPreview.forEach { reporte ->
            map.addMarker(
                MarkerOptions()
                    .position(LatLng(reporte.latitud, reporte.longitud))
                    .title(reporte.tipo)
            )
        }
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(centroPreview, 11f))
    }

    private fun solicitarPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val concedido = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!concedido) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
