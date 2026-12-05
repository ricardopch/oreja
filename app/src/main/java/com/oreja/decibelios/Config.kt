package com.oreja.decibelios

import android.graphics.Color

/** Ajustes de la app: cámbialos aquí. */
object Config {
    /** A partir de este nivel (dB) la oreja pasa a AMARILLO. */
    const val YELLOW_FROM_DB = 60

    /** A partir de este nivel (dB) la oreja pasa a ROJO. */
    const val RED_FROM_DB = 80

    /**
     * Calibración: dB mostrados = nivel digital (dBFS, siempre negativo) + este valor.
     * El micrófono de cada tablet es distinto: compara con un sonómetro o app de
     * referencia y sube/baja este número hasta que coincidan.
     */
    const val CALIBRATION_OFFSET_DB = 90.0

    /** Cada cuánto se refresca la medida en pantalla (ms). */
    const val WINDOW_MS = 250

    const val SAMPLE_RATE = 44100

    /** Días de historial que se guardan (los más antiguos se borran solos). */
    const val RETENTION_DAYS = 60

    /** La pantalla del gráfico vuelve sola a la oreja tras este tiempo sin tocar. */
    const val CHART_AUTOCLOSE_MS = 60_000L

    /** El gráfico se actualiza solo cada este tiempo mientras está abierto. */
    const val CHART_REFRESH_MS = 30_000L

    val GREEN = Color.rgb(0, 230, 118)
    val YELLOW = Color.rgb(255, 214, 0)
    val RED = Color.rgb(255, 23, 68)
    val GRAY = Color.rgb(90, 90, 90)

    fun colorFor(db: Double): Int = when {
        db >= RED_FROM_DB -> RED
        db >= YELLOW_FROM_DB -> YELLOW
        else -> GREEN
    }
}
