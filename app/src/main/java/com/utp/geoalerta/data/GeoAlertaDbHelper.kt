package com.utp.geoalerta.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.utp.geoalerta.model.Comentario
import com.utp.geoalerta.model.Reporte

class GeoAlertaDbHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_REPORTES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TIPO TEXT NOT NULL,
                $COL_DESCRIPCION TEXT NOT NULL,
                $COL_ZONA TEXT NOT NULL,
                $COL_AFECTADOS INTEGER NOT NULL,
                $COL_FECHA_HORA TEXT NOT NULL,
                $COL_LATITUD REAL NOT NULL,
                $COL_LONGITUD REAL NOT NULL,
                $COL_IMAGEN_PATH TEXT,
                $COL_ESTADO TEXT NOT NULL DEFAULT 'Pendiente',
                $COL_VALIDACIONES INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_COMENTARIOS (
                $COM_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COM_REPORTE_ID INTEGER NOT NULL,
                $COM_AUTOR TEXT NOT NULL,
                $COM_TEXTO TEXT NOT NULL,
                $COM_FECHA_HORA TEXT NOT NULL,
                FOREIGN KEY($COM_REPORTE_ID) REFERENCES $TABLE_REPORTES($COL_ID) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_VALIDACIONES (
                $VAL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $VAL_REPORTE_ID INTEGER NOT NULL,
                $VAL_USUARIO_ID TEXT NOT NULL,
                $VAL_FECHA_HORA TEXT NOT NULL,
                UNIQUE($VAL_REPORTE_ID, $VAL_USUARIO_ID),
                FOREIGN KEY($VAL_REPORTE_ID) REFERENCES $TABLE_REPORTES($COL_ID) ON DELETE CASCADE
            )
            """.trimIndent()
        )

        insertarDatosIniciales(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_VALIDACIONES")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_COMENTARIOS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_REPORTES")
        onCreate(db)
    }

    fun insertarReporte(reporte: Reporte): Long {
        val values = reporte.toValues()
        return writableDatabase.insert(TABLE_REPORTES, null, values)
    }

    fun obtenerReportes(): List<Reporte> {
        val reportes = mutableListOf<Reporte>()
        val cursor = readableDatabase.query(
            TABLE_REPORTES,
            null,
            null,
            null,
            null,
            null,
            "$COL_ID DESC"
        )
        cursor.use { c ->
            while (c.moveToNext()) {
                reportes.add(c.toReporte())
            }
        }
        return reportes
    }

    fun obtenerReportePorId(id: Long): Reporte? {
        val cursor = readableDatabase.query(
            TABLE_REPORTES,
            null,
            "$COL_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        )
        cursor.use { c ->
            return if (c.moveToFirst()) c.toReporte() else null
        }
    }

    fun eliminarReporte(id: Long): Int = writableDatabase.delete(TABLE_REPORTES, "$COL_ID = ?", arrayOf(id.toString()))

    fun eliminarTodosReportes(): Int = writableDatabase.delete(TABLE_REPORTES, null, null)

    fun usuarioYaValido(reporteId: Long, usuarioId: String): Boolean {
        if (usuarioId.isBlank()) return false
        val cursor = readableDatabase.query(
            TABLE_VALIDACIONES,
            arrayOf(VAL_ID),
            "$VAL_REPORTE_ID = ? AND $VAL_USUARIO_ID = ?",
            arrayOf(reporteId.toString(), usuarioId.trim().lowercase()),
            null,
            null,
            null
        )
        cursor.use { c -> return c.moveToFirst() }
    }

    fun validarReporte(id: Long, usuarioId: String, fechaHora: String): Boolean {
        val usuarioNormalizado = usuarioId.trim().lowercase()
        if (usuarioNormalizado.isBlank()) return false
        if (usuarioYaValido(id, usuarioNormalizado)) return false

        val db = writableDatabase
        db.beginTransaction()
        return try {
            val valuesValidacion = ContentValues().apply {
                put(VAL_REPORTE_ID, id)
                put(VAL_USUARIO_ID, usuarioNormalizado)
                put(VAL_FECHA_HORA, fechaHora)
            }
            val insertado = db.insert(TABLE_VALIDACIONES, null, valuesValidacion)
            if (insertado == -1L) {
                db.endTransaction()
                return false
            }

            val reporte = obtenerReportePorId(id)
            if (reporte == null) {
                db.endTransaction()
                return false
            }

            val nuevasValidaciones = reporte.validaciones + 1
            val nuevoEstado = when {
                nuevasValidaciones >= 3 -> "Validado"
                nuevasValidaciones >= 1 -> "En revisión"
                else -> "Pendiente"
            }
            val valuesReporte = ContentValues().apply {
                put(COL_VALIDACIONES, nuevasValidaciones)
                put(COL_ESTADO, nuevoEstado)
            }
            val actualizados = db.update(TABLE_REPORTES, valuesReporte, "$COL_ID = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
            actualizados > 0
        } finally {
            if (db.inTransaction()) db.endTransaction()
        }
    }

    fun insertarComentario(comentario: Comentario): Long {
        val values = ContentValues().apply {
            put(COM_REPORTE_ID, comentario.reporteId)
            put(COM_AUTOR, comentario.autor)
            put(COM_TEXTO, comentario.texto)
            put(COM_FECHA_HORA, comentario.fechaHora)
        }
        return writableDatabase.insert(TABLE_COMENTARIOS, null, values)
    }

    fun obtenerComentarios(reporteId: Long): List<Comentario> {
        val comentarios = mutableListOf<Comentario>()
        val cursor = readableDatabase.query(
            TABLE_COMENTARIOS,
            null,
            "$COM_REPORTE_ID = ?",
            arrayOf(reporteId.toString()),
            null,
            null,
            "$COM_ID DESC"
        )
        cursor.use { c ->
            while (c.moveToNext()) {
                comentarios.add(
                    Comentario(
                        id = c.getLong(c.getColumnIndexOrThrow(COM_ID)),
                        reporteId = c.getLong(c.getColumnIndexOrThrow(COM_REPORTE_ID)),
                        autor = c.getString(c.getColumnIndexOrThrow(COM_AUTOR)),
                        texto = c.getString(c.getColumnIndexOrThrow(COM_TEXTO)),
                        fechaHora = c.getString(c.getColumnIndexOrThrow(COM_FECHA_HORA))
                    )
                )
            }
        }
        return comentarios
    }

    private fun insertarDatosIniciales(db: SQLiteDatabase) {
        val semillas = listOf(
            Reporte(
                tipo = "Inundación",
                descripcion = "Reporte de acumulación de agua cerca de la vía principal. Precaución al transitar.",
                zona = "Panamá, Panamá",
                afectados = 12,
                fechaHora = "2026-06-01 08:30",
                latitud = 8.9824,
                longitud = -79.5199,
                estado = "Validado",
                validaciones = 3
            ),
            Reporte(
                tipo = "Deslizamiento",
                descripcion = "Posible deslizamiento reportado por vecinos. Se recomienda evitar el área.",
                zona = "Panamá, Panamá",
                afectados = 4,
                fechaHora = "2026-06-02 14:10",
                latitud = 8.9590,
                longitud = -79.5500,
                estado = "En revisión",
                validaciones = 1
            ),
            Reporte(
                tipo = "Incendio",
                descripcion = "Humo visible en zona residencial. Reporte comunitario pendiente de confirmación.",
                zona = "Panamá, Panamá",
                afectados = 7,
                fechaHora = "2026-06-03 18:45",
                latitud = 9.0333,
                longitud = -79.5000,
                estado = "Pendiente",
                validaciones = 0
            )
        )
        semillas.forEach { db.insert(TABLE_REPORTES, null, it.toValues()) }
    }

    private fun Reporte.toValues(): ContentValues = ContentValues().apply {
        put(COL_TIPO, tipo)
        put(COL_DESCRIPCION, descripcion)
        put(COL_ZONA, zona)
        put(COL_AFECTADOS, afectados)
        put(COL_FECHA_HORA, fechaHora)
        put(COL_LATITUD, latitud)
        put(COL_LONGITUD, longitud)
        put(COL_IMAGEN_PATH, imagenPath)
        put(COL_ESTADO, estado)
        put(COL_VALIDACIONES, validaciones)
    }

    private fun android.database.Cursor.toReporte(): Reporte = Reporte(
        id = getLong(getColumnIndexOrThrow(COL_ID)),
        tipo = getString(getColumnIndexOrThrow(COL_TIPO)),
        descripcion = getString(getColumnIndexOrThrow(COL_DESCRIPCION)),
        zona = getString(getColumnIndexOrThrow(COL_ZONA)),
        afectados = getInt(getColumnIndexOrThrow(COL_AFECTADOS)),
        fechaHora = getString(getColumnIndexOrThrow(COL_FECHA_HORA)),
        latitud = getDouble(getColumnIndexOrThrow(COL_LATITUD)),
        longitud = getDouble(getColumnIndexOrThrow(COL_LONGITUD)),
        imagenPath = getStringOrNull(COL_IMAGEN_PATH),
        estado = getString(getColumnIndexOrThrow(COL_ESTADO)),
        validaciones = getInt(getColumnIndexOrThrow(COL_VALIDACIONES))
    )

    private fun android.database.Cursor.getStringOrNull(column: String): String? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getString(index)
    }

    companion object {
        const val DATABASE_NAME = "geoalerta.db"
        const val DATABASE_VERSION = 5

        const val TABLE_REPORTES = "reportes"
        const val COL_ID = "id"
        const val COL_TIPO = "tipo"
        const val COL_DESCRIPCION = "descripcion"
        const val COL_ZONA = "zona"
        const val COL_AFECTADOS = "afectados"
        const val COL_FECHA_HORA = "fecha_hora"
        const val COL_LATITUD = "latitud"
        const val COL_LONGITUD = "longitud"
        const val COL_IMAGEN_PATH = "imagen_path"
        const val COL_ESTADO = "estado"
        const val COL_VALIDACIONES = "validaciones"

        const val TABLE_COMENTARIOS = "comentarios"
        const val COM_ID = "id"
        const val COM_REPORTE_ID = "reporte_id"
        const val COM_AUTOR = "autor"
        const val COM_TEXTO = "texto"
        const val COM_FECHA_HORA = "fecha_hora"

        const val TABLE_VALIDACIONES = "validaciones_usuario"
        const val VAL_ID = "id"
        const val VAL_REPORTE_ID = "reporte_id"
        const val VAL_USUARIO_ID = "usuario_id"
        const val VAL_FECHA_HORA = "fecha_hora"
    }
}
