package com.oreja.decibelios

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Calendar
import kotlin.math.log10
import kotlin.math.max

enum class Mode(val buckets: Int) {
    /** Últimas 24 horas, una barra por hora. */
    HOURS(24),

    /** Últimos 30 días, una barra por día. */
    DAYS(30)
}

data class Bucket(val startMs: Long, val leq: Double?, val max: Double?)

data class ChartData(val buckets: List<Bucket>, val leq: Double?, val max: Double?)

/**
 * Historial de ruido guardado en SQLite, un registro por minuto:
 * energía acumulada (para calcular la media correcta en dB), nº de muestras y máximo.
 */
class Store(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "decibelios.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE minutes (" +
                "minute INTEGER PRIMARY KEY, " +
                "psum REAL NOT NULL, " +
                "n INTEGER NOT NULL, " +
                "maxdb REAL NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // De momento no hay migraciones.
    }

    /** Suma una medida parcial al minuto indicado (minutos desde 1970). */
    fun addMinute(minute: Long, psum: Double, n: Int, maxDb: Double) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            var ps = psum
            var nn = n
            var mx = maxDb
            val c = db.rawQuery(
                "SELECT psum, n, maxdb FROM minutes WHERE minute = ?",
                arrayOf(minute.toString())
            )
            try {
                if (c.moveToFirst()) {
                    ps += c.getDouble(0)
                    nn += c.getInt(1)
                    mx = max(mx, c.getDouble(2))
                }
            } finally {
                c.close()
            }
            val v = ContentValues()
            v.put("minute", minute)
            v.put("psum", ps)
            v.put("n", nn)
            v.put("maxdb", mx)
            db.insertWithOnConflict("minutes", null, v, SQLiteDatabase.CONFLICT_REPLACE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Borra lo que supere el periodo de retención. */
    fun purge(retentionDays: Int) {
        val cutoff = System.currentTimeMillis() / 60000L - retentionDays * 1440L
        writableDatabase.delete("minutes", "minute < ?", arrayOf(cutoff.toString()))
    }

    /** Agrupa el historial por hora (24) o por día (30) en hora local. */
    fun load(mode: Mode): ChartData {
        val count = mode.buckets
        val cal = Calendar.getInstance()
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (mode == Mode.DAYS) cal.set(Calendar.HOUR_OF_DAY, 0)

        // starts[count-1] = periodo actual; hacia atrás, los anteriores.
        val starts = LongArray(count)
        for (i in count - 1 downTo 0) {
            starts[i] = cal.timeInMillis
            if (mode == Mode.HOURS) cal.add(Calendar.HOUR_OF_DAY, -1)
            else cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        val ps = DoubleArray(count)
        val ns = IntArray(count)
        val mx = DoubleArray(count) { -1.0 }
        var totalPs = 0.0
        var totalN = 0
        var totalMax = -1.0

        val c = readableDatabase.rawQuery(
            "SELECT minute, psum, n, maxdb FROM minutes WHERE minute >= ? ORDER BY minute",
            arrayOf((starts[0] / 60000L).toString())
        )
        try {
            var idx = 0
            while (c.moveToNext()) {
                val t = c.getLong(0) * 60000L
                if (t < starts[0]) continue
                while (idx + 1 < count && t >= starts[idx + 1]) idx++
                val p = c.getDouble(1)
                val n = c.getInt(2)
                val m = c.getDouble(3)
                ps[idx] += p
                ns[idx] += n
                mx[idx] = max(mx[idx], m)
                totalPs += p
                totalN += n
                totalMax = max(totalMax, m)
            }
        } finally {
            c.close()
        }

        val buckets = ArrayList<Bucket>(count)
        for (i in 0 until count) {
            buckets.add(
                Bucket(
                    starts[i],
                    leqOf(ps[i], ns[i]),
                    if (ns[i] > 0) mx[i] else null
                )
            )
        }
        return ChartData(buckets, leqOf(totalPs, totalN), if (totalN > 0) totalMax else null)
    }

    private fun leqOf(psum: Double, n: Int): Double? =
        if (n > 0 && psum > 0.0) 10.0 * log10(psum / n) else null
}
