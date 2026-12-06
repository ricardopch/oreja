package com.oreja.decibelios

import android.content.Context
import android.graphics.Color

/** Constantes fijas y colores. */
object Config {
    /** El gráfico se actualiza solo cada este tiempo mientras está abierto. */
    const val CHART_REFRESH_MS = 30_000L

    /** Velocidad a la que baja la cifra cuando termina la retención de picos. */
    const val DECAY_DB_PER_S = 30.0

    val GREEN = Color.rgb(0, 230, 118)
    val YELLOW = Color.rgb(255, 214, 0)
    val RED = Color.rgb(255, 23, 68)
    val GRAY = Color.rgb(90, 90, 90)
}

/** Ajustes que el usuario cambia desde la pantalla "Ajustes". */
data class Cfg(
    /** A partir de este nivel (dB) la oreja pasa a amarillo. */
    val yellowFromDb: Int,
    /** A partir de este nivel (dB) la oreja pasa a rojo. */
    val redFromDb: Int,
    /** dB mostrados = nivel digital (dBFS, negativo) + este valor. */
    val calibrationDb: Double,
    /** Frecuencia de muestreo del micrófono (Hz). */
    val sampleRate: Int,
    /** Cada cuánto se refresca la cifra en pantalla (ms). */
    val displayMs: Int,
    /** Duración de cada bloque de análisis (ms). Más corto = detecta golpes más breves. */
    val blockMs: Int,
    /** Tiempo que se mantiene el nivel máximo tras un ruido fuerte (ms). 0 = sin retención. */
    val holdMs: Int,
    /** Días de historial que se guardan. */
    val retentionDays: Int,
    /** Segundos sin tocar para que el gráfico vuelva a la oreja. 0 = nunca. */
    val autoCloseSec: Int,
    /** 0 = micrófono normal, 1 = sin procesar (sin control automático de ganancia). */
    val micSource: Int,
    /** Abrir la app al encender la tablet. */
    val autostart: Boolean
) {
    fun colorFor(db: Double): Int = when {
        db >= redFromDb -> Config.RED
        db >= yellowFromDb -> Config.YELLOW
        else -> Config.GREEN
    }
}

object Settings {
    val DEFAULT = Cfg(
        yellowFromDb = 60,
        redFromDb = 80,
        calibrationDb = 90.0,
        sampleRate = 44100,
        displayMs = 250,
        blockMs = 20,
        holdMs = 2000,
        retentionDays = 60,
        autoCloseSec = 60,
        micSource = 0,
        autostart = true
    )

    val SAMPLE_RATES = intArrayOf(8000, 16000, 22050, 44100, 48000)

    private const val PREFS = "oreja"

    fun load(context: Context): Cfg {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val d = DEFAULT
        return Cfg(
            yellowFromDb = p.getInt("yellow", d.yellowFromDb),
            redFromDb = p.getInt("red", d.redFromDb),
            calibrationDb = p.getString("calibration", null)?.toDoubleOrNull() ?: d.calibrationDb,
            sampleRate = p.getInt("sampleRate", d.sampleRate),
            displayMs = p.getInt("displayMs", d.displayMs),
            blockMs = p.getInt("blockMs", d.blockMs),
            holdMs = p.getInt("holdMs", d.holdMs),
            retentionDays = p.getInt("retentionDays", d.retentionDays),
            autoCloseSec = p.getInt("autoCloseSec", d.autoCloseSec),
            micSource = p.getInt("micSource", d.micSource),
            autostart = p.getBoolean("autostart", d.autostart)
        )
    }

    fun save(context: Context, c: Cfg) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("yellow", c.yellowFromDb)
            .putInt("red", c.redFromDb)
            .putString("calibration", c.calibrationDb.toString())
            .putInt("sampleRate", c.sampleRate)
            .putInt("displayMs", c.displayMs)
            .putInt("blockMs", c.blockMs)
            .putInt("holdMs", c.holdMs)
            .putInt("retentionDays", c.retentionDays)
            .putInt("autoCloseSec", c.autoCloseSec)
            .putInt("micSource", c.micSource)
            .putBoolean("autostart", c.autostart)
            .apply()
    }
}
