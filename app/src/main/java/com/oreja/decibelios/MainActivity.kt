package com.oreja.decibelios

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PorterDuff
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val REQ_AUDIO = 1

class MainActivity : Activity() {

    private lateinit var store: Store

    private lateinit var earPanel: View
    private lateinit var ear: ImageView
    private lateinit var valueText: TextView

    private lateinit var chartPanel: View
    private lateinit var chart: ChartView
    private lateinit var summary: TextView
    private lateinit var btnHours: Button
    private lateinit var btnDays: Button
    private lateinit var btnSettings: Button
    private lateinit var btnClose: Button

    private val ui = Handler(Looper.getMainLooper())

    @Volatile
    private var running = false
    private var worker: Thread? = null
    private var askedPermission = false
    private var mode = Mode.HOURS
    private var cfg: Cfg = Settings.DEFAULT

    private val autoClose = Runnable { closeChart() }
    private val autoRefresh = object : Runnable {
        override fun run() {
            refreshChart()
            ui.postDelayed(this, Config.CHART_REFRESH_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        cfg = Settings.load(this)
        store = Store(this)

        earPanel = findViewById(R.id.earPanel)
        ear = findViewById(R.id.ear)
        valueText = findViewById(R.id.value)
        chartPanel = findViewById(R.id.chartPanel)
        chart = findViewById(R.id.chart)
        summary = findViewById(R.id.summary)
        btnHours = findViewById(R.id.btnHours)
        btnDays = findViewById(R.id.btnDays)
        btnSettings = findViewById(R.id.btnSettings)
        btnClose = findViewById(R.id.btnClose)

        earPanel.setOnClickListener { openChart() }
        btnHours.setOnClickListener { setMode(Mode.HOURS) }
        btnDays.setOnClickListener { setMode(Mode.DAYS) }
        btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        btnClose.setOnClickListener { closeChart() }

        showLevel(null)
    }

    override fun onResume() {
        super.onResume()
        cfg = Settings.load(this) // por si se acaban de cambiar los ajustes
        if (hasMicPermission()) {
            startMeasuring()
        } else if (!askedPermission) {
            askedPermission = true
            if (Build.VERSION.SDK_INT >= 23) {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_AUDIO)
            }
        }
    }

    override fun onPause() {
        closeChart()
        stopMeasuring()
        super.onPause()
    }

    override fun onDestroy() {
        store.close()
        super.onDestroy()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_AUDIO &&
            grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            startMeasuring()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (chartPanel.visibility == View.VISIBLE) restartAutoClose()
        return super.dispatchTouchEvent(ev)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (chartPanel.visibility == View.VISIBLE) closeChart() else super.onBackPressed()
    }

    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
    }

    private fun hasMicPermission(): Boolean =
        Build.VERSION.SDK_INT < 23 ||
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    // ---------- Pantalla de la oreja ----------

    private fun showLevel(db: Int?) {
        if (db == null) {
            ear.setColorFilter(Config.GRAY, PorterDuff.Mode.SRC_IN)
            valueText.setTextColor(Config.GRAY)
            valueText.text = "-- dB"
            return
        }
        val color = cfg.colorFor(db.toDouble())
        ear.setColorFilter(color, PorterDuff.Mode.SRC_IN)
        valueText.setTextColor(color)
        valueText.text = "$db dB"
    }

    // ---------- Pantalla del gráfico ----------

    private fun openChart() {
        earPanel.visibility = View.GONE
        chartPanel.visibility = View.VISIBLE
        styleToggles()
        restartAutoClose()
        ui.removeCallbacks(autoRefresh)
        ui.post(autoRefresh)
    }

    private fun closeChart() {
        ui.removeCallbacks(autoClose)
        ui.removeCallbacks(autoRefresh)
        chartPanel.visibility = View.GONE
        earPanel.visibility = View.VISIBLE
    }

    private fun restartAutoClose() {
        ui.removeCallbacks(autoClose)
        if (cfg.autoCloseSec > 0) ui.postDelayed(autoClose, cfg.autoCloseSec * 1000L)
    }

    private fun setMode(m: Mode) {
        mode = m
        styleToggles()
        refreshChart()
    }

    private fun styleToggles() {
        val on = Color.rgb(80, 80, 80)
        val off = Color.rgb(25, 25, 25)
        btnHours.setBackgroundColor(if (mode == Mode.HOURS) on else off)
        btnDays.setBackgroundColor(if (mode == Mode.DAYS) on else off)
    }

    private fun refreshChart() {
        val m = mode
        val c = cfg
        Thread {
            try {
                val result = store.load(m)
                ui.post {
                    if (chartPanel.visibility == View.VISIBLE && m == mode) {
                        chart.setData(result.buckets, m, c)
                        summary.text = summaryText(m, result)
                    }
                }
            } catch (e: Exception) {
                // Si falla la lectura, se deja el gráfico como estaba.
            }
        }.start()
    }

    private fun summaryText(m: Mode, data: ChartData): String {
        val period = if (m == Mode.HOURS) "Últimas 24 horas" else "Últimos 30 días"
        val avg = data.leq ?: return "$period · sin datos todavía"
        val peak = data.max ?: avg
        return "$period · media ${avg.roundToInt()} dB · máx ${peak.roundToInt()} dB\n" +
            "Barra = nivel medio · raya blanca = máximo"
    }

    // ---------- Medición ----------

    private fun startMeasuring() {
        if (running) return
        running = true
        val c = cfg
        worker = Thread({ measureLoop(c) }, "oreja-audio").also { it.start() }
    }

    private fun stopMeasuring() {
        running = false
        worker?.join(2000)
        worker = null
    }

    /** Abre el micrófono con los ajustes elegidos; si no se puede, cae a valores seguros. */
    private fun openRecord(c: Cfg): Pair<AudioRecord, Int> {
        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT

        val sources = ArrayList<Int>()
        if (c.micSource == 1) {
            sources.add(
                if (Build.VERSION.SDK_INT >= 24) MediaRecorder.AudioSource.UNPROCESSED
                else MediaRecorder.AudioSource.VOICE_RECOGNITION
            )
        }
        sources.add(MediaRecorder.AudioSource.MIC)
        val rates = if (c.sampleRate == 44100) listOf(44100) else listOf(c.sampleRate, 44100)

        for (src in sources) {
            for (rate in rates) {
                val minBuf = AudioRecord.getMinBufferSize(rate, channel, encoding)
                if (minBuf <= 0) continue
                val blockSamples = max(1, rate * c.blockMs / 1000)
                val bytes = max(minBuf, blockSamples * 2 * 8)
                var rec: AudioRecord? = null
                try {
                    rec = AudioRecord(src, rate, channel, encoding, bytes)
                    if (rec.state == AudioRecord.STATE_INITIALIZED) return Pair(rec, rate)
                    rec.release()
                } catch (e: Exception) {
                    rec?.release()
                }
            }
        }
        throw IllegalStateException("No se pudo abrir el micrófono")
    }

    private fun measureLoop(c: Cfg) {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        } catch (e: Exception) {
            // ignorar
        }
        try {
            store.purge(c.retentionDays)
        } catch (e: Exception) {
            // ignorar
        }

        // Acumulador del minuto en curso (para el historial)
        var accMinute = -1L
        var accPower = 0.0
        var accN = 0
        var accMax = 0.0

        fun flush() {
            if (accN > 0) {
                try {
                    store.addMinute(accMinute, accPower, accN, accMax)
                    if (accMinute % 1440L == 0L) store.purge(c.retentionDays)
                } catch (e: Exception) {
                    // un fallo de disco no debe parar la medición
                }
            }
            accPower = 0.0
            accN = 0
            accMax = 0.0
        }

        // Estado de la cifra en pantalla (máximo del intervalo + retención de picos)
        var intervalMax = -1.0
        var lastEmit = 0L
        var lastTick = 0L
        var held = 0.0
        var holdUntil = 0L

        // Si algo falla (otra app usa el micro, error de audio...) reintenta cada 2 s.
        while (running) {
            var rec: AudioRecord? = null
            try {
                val opened = openRecord(c)
                rec = opened.first
                val samples = ShortArray(max(1, opened.second * c.blockMs / 1000))
                rec.startRecording()
                while (running) {
                    val n = rec.read(samples, 0, samples.size)
                    if (n <= 0) throw IllegalStateException("Error de lectura: $n")
                    val db = computeDb(samples, n, c.calibrationDb)
                    val now = System.currentTimeMillis()

                    // Historial por minutos (cada bloque cuenta, y el máximo es el del bloque más alto)
                    val minute = now / 60000L
                    if (minute != accMinute) {
                        flush()
                        accMinute = minute
                    }
                    accPower += 10.0.pow(db / 10.0)
                    accN++
                    accMax = max(accMax, db)

                    // Pantalla: se muestra el bloque MÁS ALTO del intervalo, no la media
                    if (db > intervalMax) intervalMax = db
                    if (now - lastEmit >= c.displayMs) {
                        val level = intervalMax
                        intervalMax = -1.0
                        val dtSec = if (lastTick == 0L) 0.0 else (now - lastTick) / 1000.0
                        lastTick = now
                        lastEmit = now

                        val shown: Double
                        if (c.holdMs <= 0) {
                            shown = level
                        } else {
                            if (level >= held) {
                                held = level
                                holdUntil = now + c.holdMs
                            } else if (now > holdUntil) {
                                held = max(level, held - Config.DECAY_DB_PER_S * dtSec)
                            }
                            shown = held
                        }
                        val text = shown.roundToInt()
                        ui.post { showLevel(text) }
                    }
                }
            } catch (e: Exception) {
                ui.post { showLevel(null) }
                try {
                    Thread.sleep(2000)
                } catch (ie: InterruptedException) {
                    // ignorar
                }
            } finally {
                try {
                    rec?.stop()
                } catch (e: Exception) {
                    // ignorar
                }
                rec?.release()
            }
        }
        flush()
    }

    private fun computeDb(buf: ShortArray, n: Int, calibration: Double): Double {
        var sum = 0.0
        for (i in 0 until n) {
            val s = buf[i].toDouble()
            sum += s * s
        }
        val rms = max(sqrt(sum / n), 1.0)
        val dbfs = 20.0 * log10(rms / 32768.0)
        return (dbfs + calibration).coerceIn(0.0, 130.0)
    }
}
