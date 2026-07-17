package com.utp.geoalerta.view

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.utp.geoalerta.R
import com.utp.geoalerta.viewmodel.GeoAlertaViewModel

class SplashActivity : AppCompatActivity() {
    private val viewModel: GeoAlertaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        findViewById<Button>(R.id.btnContinuar).setOnClickListener {
            val destino = if (viewModel.haySesionLocal()) HomeActivity::class.java else LoginActivity::class.java
            startActivity(Intent(this, destino))
            finish()
        }
    }
}
