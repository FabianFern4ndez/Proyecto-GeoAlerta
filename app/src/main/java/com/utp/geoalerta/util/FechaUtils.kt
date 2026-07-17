package com.utp.geoalerta.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FechaUtils {
    fun ahora(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
}
