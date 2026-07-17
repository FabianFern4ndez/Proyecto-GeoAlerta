package com.utp.geoalerta.view

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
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
import com.utp.geoalerta.util.LocationHelper
import com.utp.geoalerta.viewmodel.GeoAlertaViewModel
import kotlinx.coroutines.launch

class MapaActivity : AppCompatActivity(), OnMapReadyCallback {
    private val viewModel: GeoAlertaViewModel by viewModels()
    private var googleMap: GoogleMap? = null
    private lateinit var spinnerFiltro: Spinner
    private var ultimaSeleccionMapa: LatLng = LatLng(LocationHelper.DEFAULT_LAT, LocationHelper.DEFAULT_LNG)

    private val requestLocationPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true || permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (concedido) activarMiUbicacion() else Toast.makeText(this, "Mapa sin permiso de ubicación", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mapa)

        spinnerFiltro = findViewById(R.id.spinnerFiltroMapa)
        val btnNueva = findViewById<Button>(R.id.btnNuevaDesdeMapa)
        val btnVolver = findViewById<Button>(R.id.btnVolverMapa)

        val tipos = listOf("Todos", "Inundación", "Sismo", "Incendio", "Deslizamiento", "Accidente vial", "Otro")
        spinnerFiltro.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, tipos)
        spinnerFiltro.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                pintarMarcadores(viewModel.reportes.value)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val mapFragment = supportFragmentManager.findFragmentById(R.id.mapFragment) as SupportMapFragment
        mapFragment.getMapAsync(this)

        lifecycleScope.launch {
            viewModel.reportes.collect { reportes -> pintarMarcadores(reportes) }
        }

        btnNueva.setOnClickListener { abrirRegistroDesdeMapa(ultimaSeleccionMapa) }
        btnVolver.setOnClickListener { finish() }
    }

    override fun onResume() {
        super.onResume()
        viewModel.cargarReportes()
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        val panama = LatLng(LocationHelper.DEFAULT_LAT, LocationHelper.DEFAULT_LNG)
        ultimaSeleccionMapa = panama
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(panama, 11f))
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isMapToolbarEnabled = true
        solicitarUbicacionSiHaceFalta()

        map.setOnMapLongClickListener { latLng ->
            ultimaSeleccionMapa = latLng
            Toast.makeText(this, "Ubicación seleccionada. Pulsa Crear reporte aquí.", Toast.LENGTH_SHORT).show()
        }

        map.setOnInfoWindowClickListener { marker ->
            val id = marker.tag as? Long
            if (id != null) {
                startActivity(Intent(this, DetalleReporteActivity::class.java).putExtra(DetalleReporteActivity.EXTRA_REPORTE_ID, id))
            }
        }

        pintarMarcadores(viewModel.reportes.value)
    }

    private fun solicitarUbicacionSiHaceFalta() {
        if (LocationHelper.tienePermisoUbicacion(this)) activarMiUbicacion()
        else requestLocationPermissions.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    private fun activarMiUbicacion() {
        val map = googleMap ?: return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        ) {
            map.isMyLocationEnabled = true
            val actual = LocationHelper.obtenerUltimaUbicacion(this)
            if (actual != null) {
                val latLng = LatLng(actual.latitude, actual.longitude)
                ultimaSeleccionMapa = latLng
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 13f))
            }
        }
    }

    private fun pintarMarcadores(reportes: List<Reporte>) {
        val map = googleMap ?: return
        map.clear()
        val filtro = spinnerFiltro.selectedItem?.toString() ?: "Todos"
        val visibles = if (filtro == "Todos") reportes else reportes.filter { it.tipo == filtro }
        visibles.forEach { reporte ->
            val marker = map.addMarker(
                MarkerOptions()
                    .position(LatLng(reporte.latitud, reporte.longitud))
                    .title("${reporte.tipo} - ${reporte.estado}")
                    .snippet(reporte.zona)
            )
            marker?.tag = reporte.id
        }
    }

    private fun abrirRegistroDesdeMapa(latLng: LatLng) {
        val intent = Intent(this, RegistroReporteActivity::class.java).apply {
            putExtra(RegistroReporteActivity.EXTRA_LATITUD, latLng.latitude)
            putExtra(RegistroReporteActivity.EXTRA_LONGITUD, latLng.longitude)
            putExtra(RegistroReporteActivity.EXTRA_ZONA_DEFAULT, "Ubicación seleccionada en mapa")
        }
        startActivity(intent)
    }
}
