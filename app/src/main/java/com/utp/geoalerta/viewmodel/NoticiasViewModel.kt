package com.utp.geoalerta.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.utp.geoalerta.model.Noticia
import com.utp.geoalerta.repository.NoticiasRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class NoticiasUiState(
    val cargando: Boolean = false,
    val noticias: List<Noticia> = emptyList(),
    val desdeCache: Boolean = false,
    val actualizadoEn: Long = 0L,
    val error: Boolean = false
)

class NoticiasViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = NoticiasRepository(app)
    private val _estado = MutableStateFlow(NoticiasUiState(cargando = true))
    val estado = _estado.asStateFlow()

    init {
        cargarNoticias()
    }

    fun cargarNoticias(forzar: Boolean = false) {
        if (_estado.value.cargando && forzar) return
        viewModelScope.launch {
            _estado.value = _estado.value.copy(cargando = true, error = false)
            val resultado = repository.obtenerNoticias(forzar)
            _estado.value = NoticiasUiState(
                cargando = false,
                noticias = resultado.noticias,
                desdeCache = resultado.desdeCache,
                actualizadoEn = resultado.actualizadoEn,
                error = resultado.huboError
            )
        }
    }
}
