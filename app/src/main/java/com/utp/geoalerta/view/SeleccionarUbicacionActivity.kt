package com.utp.geoalerta.view

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.utp.geoalerta.R
import com.utp.geoalerta.util.LocationHelper

class SeleccionarUbicacionActivity : AppCompatActivity(), OnMapReadyCallback {
    private var googleMap: GoogleMap? = null
    private var marcadorSeleccionado: Marker? = null
    private lateinit var tvCoordenadas: TextView
    private var seleccionActual = LatLng(LocationHelper.DEFAULT_LAT, LocationHelper.DEFAULT_LNG)

    private val requestLocationPermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true || permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (concedido) activarMiUbicacion() else Toast.makeText(this, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seleccionar_ubicacion)

        tvCoordenadas = findViewById(R.id.tvSelectorCoordenadas)
        val btnConfirmar = findViewById<Button>(R.id.btnConfirmarUbicacion)
        val btnMiUbicacion = findViewById<Button>(R.id.btnSelectorMiUbicacion)
        val btnCancelar = findViewById<Button>(R.id.btnCancelarSelector)

        val latInicial = intent.getDoubleExtra(EXTRA_LATITUD, LocationHelper.DEFAULT_LAT)
        val lngInicial = intent.getDoubleExtra(EXTRA_LONGITUD, LocationHelper.DEFAULT_LNG)
        seleccionActual = LatLng(latInicial, lngInicial)
        actualizarTexto()

        val mapFragment = supportFragmentManager.findFragmentById(R.id.mapSelectorFragment) as SupportMapFragment
        mapFragment.getMapAsync(this)

        btnConfirmar.setOnClickListener {
            setResult(
                RESULT_OK,
                Intent().apply {
                    putExtra(EXTRA_LATITUD, seleccionActual.latitude)
                    putExtra(EXTRA_LONGITUD, seleccionActual.longitude)
                }
            )
            finish()
        }

        btnMiUbicacion.setOnClickListener { verificarPermisoYUsarUbicacion() }
        btnCancelar.setOnClickListener { finish() }
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isMapToolbarEnabled = true
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(seleccionActual, 13f))
        pintarMarcador(seleccionActual)

        map.setOnMapClickListener { latLng ->
            seleccionActual = latLng
            pintarMarcador(latLng)
            actualizarTexto()
        }

        if (LocationHelper.tienePermisoUbicacion(this)) activarMiUbicacion(soloActivarCapa = true)
    }

    private fun pintarMarcador(latLng: LatLng) {
        marcadorSeleccionado?.remove()
        marcadorSeleccionado = googleMap?.addMarker(
            MarkerOptions()
                .position(latLng)
                .title("Ubicación del reporte")
                .snippet("Pulsa Confirmar para usar este punto")
        )
    }

    private fun verificarPermisoYUsarUbicacion() {
        if (LocationHelper.tienePermisoUbicacion(this)) {
            activarMiUbicacion()
        } else {
            requestLocationPermissions.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    private fun activarMiUbicacion(soloActivarCapa: Boolean = false) {
        val map = googleMap ?: return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        ) {
            map.isMyLocationEnabled = true
            if (!soloActivarCapa) {
                val ubicacion = LocationHelper.obtenerUltimaUbicacion(this)
                if (ubicacion != null) {
                    seleccionActual = LatLng(ubicacion.latitude, ubicacion.longitude)
                    pintarMarcador(seleccionActual)
                    actualizarTexto()
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(seleccionActual, 15f))
                } else {
                    Toast.makeText(this, "No hay ubicación reciente disponible", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun actualizarTexto() {
        tvCoordenadas.text = "Punto seleccionado\nLat: %.5f  |  Lng: %.5f".format(seleccionActual.latitude, seleccionActual.longitude)
    }

    companion object {
        const val EXTRA_LATITUD = "selector_latitud"
        const val EXTRA_LONGITUD = "selector_longitud"
    }
}
