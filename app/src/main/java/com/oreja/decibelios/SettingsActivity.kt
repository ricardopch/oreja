package com.oreja.decibelios

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

/** Pantalla de ajustes, construida por código para no depender de más archivos XML. */
class SettingsActivity : Activity() {

    private lateinit var fYellow: EditText
    private lateinit var fRed: EditText
    private lateinit var fCal: EditText
    private lateinit var fBlock: EditText
    private lateinit var fHold: EditText
    private lateinit var fDisplay: EditText
    private lateinit var fDays: EditText
    private lateinit var fClose: EditText
    private lateinit var spRate: Spinner
    private lateinit var spSource: Spinner
    private lateinit var chkAutostart: CheckBox

    private var dp = 1f
    private val grey = Color.rgb(160, 160, 160)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dp = resources.displayMetrics.density

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(Color.BLACK)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        val pad = (20 * dp).toInt()
        col.setPadding(pad, pad, pad, pad)
        scroll.addView(
            col,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        col.addView(label("Ajustes", 30f, Color.WHITE, true), lp())
        col.addView(
            label("Al guardar, la medición se reinicia con los nuevos valores.", 14f, grey),
            lp(4)
        )

        col.addView(label("COLORES DE LA OREJA", 16f, Config.GREEN, true), lp(28))
        fYellow = field(
            col, "Amarillo a partir de (dB)",
            "Por debajo de este nivel la oreja es verde. Entre 0 y 130.", false
        )
        fRed = field(
            col, "Rojo a partir de (dB)",
            "Debe ser mayor que el nivel de amarillo. Entre 0 y 130.", false
        )

        col.addView(label("MEDIDA", 16f, Config.GREEN, true), lp(28))
        fCal = field(
            col, "Calibración (dB)",
            "Se suma al nivel digital del micrófono. Compara con un sonómetro de " +
                "referencia y sube o baja este valor hasta que coincidan. Entre 0 y 200.",
            true
        )
        spRate = spinner(
            col, "Frecuencia de muestreo",
            "44100 Hz es lo más fiable. Si la tablet no admite la elegida, usa 44100. " +
                "Cambiarla puede variar un poco las lecturas.",
            Settings.SAMPLE_RATES.map { if (it == 44100) "$it Hz (recomendado)" else "$it Hz" }
        )
        spSource = spinner(
            col, "Entrada de micrófono",
            "\"Sin procesar\" evita el control automático de ganancia de la tablet, que " +
                "puede aplastar los golpes fuertes. Si la cambias, vuelve a calibrar.",
            listOf("Normal", "Sin procesar")
        )
        fBlock = field(
            col, "Tiempo de respuesta (ms)",
            "Duración de cada medida. Cuanto más pequeño, mejor detecta golpes y ruidos " +
                "muy breves. Entre 5 y 500.",
            false
        )
        fHold = field(
            col, "Retención de picos (ms)",
            "Tras un ruido fuerte, la cifra y el color se mantienen este tiempo antes de " +
                "bajar. 0 = sin retención. Entre 0 y 60000.",
            false
        )
        fDisplay = field(
            col, "Actualización de la pantalla (ms)",
            "Cada cuánto se refresca la cifra. Entre 50 y 5000.", false
        )

        col.addView(label("HISTORIAL Y GRÁFICO", 16f, Config.GREEN, true), lp(28))
        fDays = field(
            col, "Días de historial",
            "Lo más antiguo se borra solo. Entre 1 y 365.", false
        )
        fClose = field(
            col, "Cerrar el gráfico tras (segundos)",
            "Segundos sin tocar la pantalla para volver a la oreja. 0 = nunca. Entre 0 y 3600.",
            false
        )

        col.addView(label("ARRANQUE", 16f, Config.GREEN, true), lp(28))
        chkAutostart = CheckBox(this)
        chkAutostart.text = "Abrir la app automáticamente al encender la tablet"
        chkAutostart.setTextColor(Color.WHITE)
        col.addView(chkAutostart, lp(8))

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val save = Button(this)
        save.text = "Guardar"
        val reset = Button(this)
        reset.text = "Valores por defecto"
        val cancel = Button(this)
        cancel.text = "Cancelar"
        row.addView(save)
        row.addView(reset)
        row.addView(cancel)
        col.addView(row, lp(28))

        save.setOnClickListener { save() }
        reset.setOnClickListener { fill(Settings.DEFAULT) }
        cancel.setOnClickListener { finish() }

        fill(Settings.load(this))
        setContentView(scroll)
    }

    // ---------- Construcción de la interfaz ----------

    private fun lp(top: Int = 0, width: Int = ViewGroup.LayoutParams.MATCH_PARENT) =
        LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT).also {
            it.topMargin = (top * dp).toInt()
        }

    private fun label(t: String, sizeSp: Float, color: Int, bold: Boolean = false): TextView {
        val v = TextView(this)
        v.text = t
        v.textSize = sizeSp
        v.setTextColor(color)
        if (bold) v.setTypeface(null, Typeface.BOLD)
        return v
    }

    private fun field(parent: LinearLayout, title: String, help: String, decimal: Boolean): EditText {
        parent.addView(label(title, 18f, Color.WHITE), lp(18))
        val e = EditText(this)
        e.setTextColor(Color.WHITE)
        e.setSingleLine(true)
        e.inputType = if (decimal) {
            InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        } else {
            InputType.TYPE_CLASS_NUMBER
        }
        parent.addView(e, lp(0, (280 * dp).toInt()))
        parent.addView(label(help, 13f, grey), lp())
        return e
    }

    private fun spinner(parent: LinearLayout, title: String, help: String, items: List<String>): Spinner {
        parent.addView(label(title, 18f, Color.WHITE), lp(18))
        val s = Spinner(this)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, items)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        s.adapter = adapter
        parent.addView(s, lp(0, (320 * dp).toInt()))
        parent.addView(label(help, 13f, grey), lp())
        return s
    }

    // ---------- Datos ----------

    private fun fmt(d: Double): String =
        if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()

    private fun fill(c: Cfg) {
        fYellow.setText(c.yellowFromDb.toString())
        fRed.setText(c.redFromDb.toString())
        fCal.setText(fmt(c.calibrationDb))
        fBlock.setText(c.blockMs.toString())
        fHold.setText(c.holdMs.toString())
        fDisplay.setText(c.displayMs.toString())
        fDays.setText(c.retentionDays.toString())
        fClose.setText(c.autoCloseSec.toString())
        spRate.setSelection(Settings.SAMPLE_RATES.indexOf(c.sampleRate).coerceAtLeast(0))
        spSource.setSelection(c.micSource.coerceIn(0, 1))
        chkAutostart.isChecked = c.autostart
    }

    private fun complain(msg: String, f: EditText) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        f.requestFocus()
    }

    private fun intOf(f: EditText, name: String, min: Int, max: Int): Int? {
        val v = f.text.toString().trim().toIntOrNull()
        if (v == null || v < min || v > max) {
            complain("$name: escribe un número entre $min y $max", f)
            return null
        }
        return v
    }

    private fun decimalOf(f: EditText, name: String, min: Double, max: Double): Double? {
        val v = f.text.toString().trim().replace(',', '.').toDoubleOrNull()
        if (v == null || v < min || v > max) {
            complain("$name: escribe un número entre ${fmt(min)} y ${fmt(max)}", f)
            return null
        }
        return v
    }

    private fun save() {
        val yellow = intOf(fYellow, "Amarillo", 0, 130) ?: return
        val red = intOf(fRed, "Rojo", 0, 130) ?: return
        if (yellow >= red) {
            complain("El nivel de amarillo debe ser menor que el de rojo", fYellow)
            return
        }
        val cal = decimalOf(fCal, "Calibración", 0.0, 200.0) ?: return
        val block = intOf(fBlock, "Tiempo de respuesta", 5, 500) ?: return
        val hold = intOf(fHold, "Retención de picos", 0, 60000) ?: return
        val display = intOf(fDisplay, "Actualización", 50, 5000) ?: return
        val days = intOf(fDays, "Días de historial", 1, 365) ?: return
        val close = intOf(fClose, "Cierre del gráfico", 0, 3600) ?: return

        Settings.save(
            this,
            Cfg(
                yellowFromDb = yellow,
                redFromDb = red,
                calibrationDb = cal,
                sampleRate = Settings.SAMPLE_RATES[spRate.selectedItemPosition],
                displayMs = display,
                blockMs = block,
                holdMs = hold,
                retentionDays = days,
                autoCloseSec = close,
                micSource = spSource.selectedItemPosition,
                autostart = chkAutostart.isChecked
            )
        )
        Toast.makeText(this, "Guardado", Toast.LENGTH_SHORT).show()
        finish()
    }
}
