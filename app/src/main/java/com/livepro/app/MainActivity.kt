package com.livepro.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var estado: TextView
    private val campos = LinkedHashMap<String, EditText>()

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun btn(t: String, f: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        setOnClickListener { f() }
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = getSharedPreferences("live", MODE_PRIVATE)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(32), dp(16), dp(24))
        }

        root.addView(TextView(this).apply {
            text = "🎬 Live Pro"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = "Panel flotante para tus lives: título, meta, pantallas, avatar y sonidos, sin mostrar tu cara."
            setPadding(0, dp(4), 0, dp(12))
        })

        root.addView(btn("1) Dar permiso para mostrarse sobre otras apps") {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        })

        val textos = listOf(
            "title" to "Título del live",
            "goalName" to "Nombre de la meta",
            "goalMax" to "Meta (número)",
            "t_back" to "Pantalla \"Ya vuelvo\"",
            "t_intro" to "Pantalla de intro",
            "t_end" to "Pantalla de despedida"
        )
        for ((k, hint) in textos) {
            root.addView(TextView(this).apply {
                text = hint
                setPadding(0, dp(10), 0, 0)
            })
            val e = EditText(this).apply {
                setText(Cfg.get(prefs, k))
                if (k == "goalMax") inputType = InputType.TYPE_CLASS_NUMBER
            }
            campos[k] = e
            root.addView(e)
        }

        root.addView(btn("2) Iniciar panel flotante") {
            if (!Settings.canDrawOverlays(this)) {
                toast("Primero dale el permiso (paso 1)")
            } else {
                guardar()
                startForegroundService(Intent(this, OverlayService::class.java))
                estado.text = "✅ Panel activo. Abrí TikTok y tocá el botón 🎛."
            }
        })
        root.addView(btn("Detener panel") {
            stopService(Intent(this, OverlayService::class.java))
            estado.text = "Panel detenido."
        })

        root.addView(btn("➕ Agregar un sonido mío") {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "audio/*"
                    addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }, 10
            )
        })
        root.addView(btn("🗑 Borrar mis sonidos") {
            prefs.edit().remove("custom").apply()
            estado.text = "Sonidos propios borrados. Reiniciá el panel."
        })

        estado = TextView(this).apply {
            textSize = 15f
            setPadding(0, dp(12), 0, dp(8))
        }
        root.addView(estado)

        root.addView(TextView(this).apply {
            text = "Cómo usarlo:\n" +
                "• Los overlays se ven en tu live solo si transmitís la pantalla del celular (modo juego / compartir pantalla).\n" +
                "• En el panel 🎛 tocá la meta, las pantallas, el avatar o los sonidos. Podés arrastrar el 🎛 y el avatar.\n" +
                "• Los sonidos salen por el parlante; el live los capta por el micrófono."
        })

        setContentView(ScrollView(this).apply { addView(root) })

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun guardar() {
        val ed = prefs.edit()
        for ((k, e) in campos) ed.putString(k, e.text.toString().trim())
        ed.apply()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (rc != 10 || res != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
        }
        var nombre = "Sonido"
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) nombre = c.getString(i) ?: nombre
            }
        }
        val actuales = prefs.getString("custom", "")!!.split("\n").filter { it.contains("\t") }
        if (actuales.size >= 6) {
            toast("Máximo 6 sonidos propios. Borrá los anteriores.")
            return
        }
        val limpio = nombre.replace("\t", " ").replace("\n", " ")
        val nuevos = actuales + "$limpio\t$uri"
        prefs.edit().putString("custom", nuevos.joinToString("\n")).apply()
        estado.text = "✅ Sonido agregado. Detené e iniciá el panel para verlo."
    }
}
