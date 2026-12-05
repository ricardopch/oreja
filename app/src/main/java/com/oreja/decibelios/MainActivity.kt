package com.oreja.decibelios

import android.Manifest
import android.app.Activity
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
    private lateinit var btnClose: Button

    private val ui = Handler(Looper.getMainLooper())

    @Volatile
    private var running = false
    private var worker: Thread? = null
    private var askedPermission = false
    private var mode = Mode.HOURS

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

        store = Store(this)

        earPanel = findViewById(R.id.earPanel)
        ear = findViewById(R.id.ear)
        valueText = findViewById(R.id.value)
        chartPanel = findViewById(R.id.chartPanel)
        chart = findViewById(R.id.chart)
        summary = findViewById(R.id.summary)
        btnHours = findViewById(R.id.btnHours)
        btnDays = findViewById(R.id.btnDays)
        btnClose = findViewById(R.id.btnClose)

        earPanel.setOnClickListener { openChart() }
        btnHours.setOnClickListener { setMode(Mode.HOURS) }
        btnDays.setOnClickListener { setMode(Mode.DAYS) }
        btnClose.setOnClickListener { closeChart() }

        showLevel(null)
    }

    override fun onResume() {
        super.onResume()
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
        val color = Config.colorFor(db.toDouble())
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
        ui.postDelayed(autoClose, Config.CHART_AUTOCLOSE_MS)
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
        Thread {
            try {
                val result = store.load(m)
                ui.post {
                    if (chartPanel.visibility == View.VISIBLE && m == mode) {
                        chart.setData(result.buckets, m)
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
        worker = Thread({ measureLoop() }, "oreja-audio").also { it.start() }
    }

    private fun stopMeasuring() {
        running = false
        worker?.join(2000)
        worker = null
    }

    private fun measureLoop() {
        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val windowSamples = Config.SAMPLE_RATE * Config.WINDOW_MS / 1000
        val bufferBytes = max(
            AudioRecord.getMinBufferSize(Config.SAMPLE_RATE, channel, encoding),
            windowSamples * 2 * 2
        )
        val samples = ShortArray(windowSamples)

        try {
            store.purge()
        } catch (e: Exception) {
            // ignorar
        }

        // Acumulador del minuto en curso
        var accMinute = -1L
        var accPower = 0.0
        var accN = 0
        var accMax = 0.0

        fun flush() {
            if (accN > 0) {
                try {
                    store.addMinute(accMinute, accPower, accN, accMax)
                    if (accMinute % 1440L == 0L) store.purge()
                } catch (e: Exception) {
                    // un fallo de disco no debe parar la medición
                }
            }
            accPower = 0.0
            accN = 0
            accMax = 0.0
        }

        // Si algo falla (otra app usa el micro, error de audio...) reintenta cada 2 s.
        while (running) {
            var rec: AudioRecord? = null
            try {
                rec = AudioRecord(
                    MediaRecorder.AudioSource.MIC, Config.SAMPLE_RATE, channel, encoding, bufferBytes
                )
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("AudioRecord no inicializado")
                }
                rec.startRecording()
                while (running) {
                    val n = rec.read(samples, 0, samples.size)
                    if (n <= 0) throw IllegalStateException("Error de lectura: $n")
                    val db = computeDb(samples, n)

                    val minute = System.currentTimeMillis() / 60000L
                    if (minute != accMinute) {
                        flush()
                        accMinute = minute
                    }
                    accPower += 10.0.pow(db / 10.0)
                    accN++
                    accMax = max(accMax, db)

                    val shown = db.roundToInt()
                    ui.post { showLevel(shown) }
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

    private fun computeDb(buf: ShortArray, n: Int): Double {
        var sum = 0.0
        for (i in 0 until n) {
            val s = buf[i].toDouble()
            sum += s * s
        }
        val rms = max(sqrt(sum / n), 1.0)
        val dbfs = 20.0 * log10(rms / 32768.0)
        return (dbfs + Config.CALIBRATION_OFFSET_DB).coerceIn(0.0, 130.0)
    }
}
