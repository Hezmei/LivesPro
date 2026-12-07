package com.livepro.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.content.pm.ServiceInfo
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs

private const val WRAP = -2
private const val MATCH = -1

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var prefs: SharedPreferences

    private var banner: TextView? = null
    private var goalBox: LinearLayout? = null
    private var goalText: TextView? = null
    private var goalBar: ProgressBar? = null
    private var avatar: AvatarView? = null
    private var scene: TextView? = null
    private var bubble: TextView? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var panel: View? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var panelOpen = false
    private var goal = 0
    private var goalMax = 50

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        prefs = getSharedPreferences("live", MODE_PRIVATE)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "STOP") {
            stopSelf()
            return START_NOT_STICKY
        }
        startFg()
        if (banner == null) build()
        refresh()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        listOf(banner, goalBox, avatar, scene, bubble).forEach { v -> if (v != null) remove(v) }
        if (panelOpen) panel?.let { remove(it) }
        super.onDestroy()
    }

    // ---------- Notificación obligatoria ----------

    private fun startFg() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel("live", "Panel de live", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, OverlayService::class.java).setAction("STOP"),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, "live")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Panel de live activo")
            .setContentText("Usá Detener para apagarlo")
            .addAction(Notification.Action.Builder(null, "Detener", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    // ---------- Construcción de overlays ----------

    private fun build() {
        val dm = resources.displayMetrics

        // Título arriba
        val b = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(8), dp(18), dp(8))
            background = rounded(0xCC6A1B9A.toInt(), 24)
        }
        banner = b
        add(b, lp(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL, false).apply { y = dp(40) })

        // Barra de meta
        val gt = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val gb = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        goalText = gt
        goalBar = gb
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(10))
            background = rounded(0xCC1E1E2E.toInt(), 16)
            addView(gt)
            addView(gb, LinearLayout.LayoutParams(dp(240), dp(10)))
        }
        goalBox = box
        add(box, lp(WRAP, WRAP, Gravity.TOP or Gravity.CENTER_HORIZONTAL, false).apply { y = dp(92) })

        // Avatar (se puede arrastrar)
        val av = AvatarView(this)
        avatar = av
        val alp = lp(dp(120), dp(120), Gravity.TOP or Gravity.START, true).apply {
            x = dp(8)
            y = dm.heightPixels / 2
        }
        add(av, alp)
        drag(av, alp)

        // Botón flotante 🎛 (se puede arrastrar; tocarlo abre el panel)
        val bb = TextView(this).apply {
            text = "🎛"
            textSize = 22f
            gravity = Gravity.CENTER
            background = rounded(0x99000000.toInt(), 40)
        }
        bubble = bb
        val blp = lp(dp(46), dp(46), Gravity.TOP or Gravity.START, true).apply {
            x = dm.widthPixels - dp(54)
            y = dp(200)
        }
        bubbleLp = blp
        add(bb, blp)
        drag(bb, blp) { togglePanel() }

        panelLp = lp(dm.widthPixels * 9 / 10, dm.heightPixels * 6 / 10, Gravity.CENTER, true)
    }

    private fun refresh() {
        banner?.text = Cfg.get(prefs, "title")
        goalMax = Cfg.get(prefs, "goalMax").toIntOrNull()?.coerceAtLeast(1) ?: 50
        goal = prefs.getInt("goal", 0).coerceIn(0, goalMax)
        refreshGoal()

        val estabaAbierto = panelOpen
        if (panelOpen) panel?.let { remove(it) }
        panelOpen = false
        panel = buildPanel()
        if (estabaAbierto) togglePanel()
    }

    private fun buildPanel(): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }

        box.addView(label("🎯 Meta"))
        box.addView(row(listOf(
            btn("-1") { addGoal(-1) },
            btn("+1") { addGoal(1) },
            btn("+5") { addGoal(5) },
            btn("Reiniciar") { setGoal(0) }
        )))

        box.addView(label("🖼 Pantallas"))
        box.addView(row(listOf(
            btn("⏳ Ya vuelvo") { showScene(Cfg.get(prefs, "t_back"), 0xFF37474F.toInt()) },
            btn("👋 Intro") { showScene(Cfg.get(prefs, "t_intro"), 0xFF6A1B9A.toInt()) }
        )))
        box.addView(row(listOf(
            btn("💜 Despedida") { showScene(Cfg.get(prefs, "t_end"), 0xFF1565C0.toInt()) },
            btn("✖ Quitar") { hideScene() }
        )))

        box.addView(label("🐱 Avatar"))
        val caras = listOf("😀", "😮", "😂", "😢", "😡")
        box.addView(row(caras.mapIndexed { idx, e -> btn(e) { avatar?.mood = idx } }))

        box.addView(label("🔊 Sonidos"))
        Sonidos.nombres.indices.toList().chunked(3).forEach { grupo ->
            box.addView(row(grupo.map { i -> btn(Sonidos.nombres[i]) { Sonidos.play(i) } }))
        }
        val propios = prefs.getString("custom", "")!!.split("\n").filter { it.contains("\t") }
        propios.chunked(3).forEach { grupo ->
            box.addView(row(grupo.map { linea ->
                val partes = linea.split("\t")
                btn("🎵 " + partes[0].take(10)) { playUri(Uri.parse(partes[1])) }
            }))
        }

        box.addView(label("👁 Mostrar / ocultar"))
        box.addView(row(listOf(
            btn("Título") { toggle(banner) },
            btn("Meta") { toggle(goalBox) },
            btn("Avatar") { toggle(avatar) }
        )))

        box.addView(row(listOf(
            btn("Cerrar panel") { togglePanel() },
            btn("Apagar todo") { stopSelf() }
        )))

        return ScrollView(this).apply {
            background = rounded(0xEE1E1E2E.toInt(), 16)
            addView(box)
        }
    }

    // ---------- Acciones ----------

    private fun togglePanel() {
        val p = panel ?: return
        val l = panelLp ?: return
        if (panelOpen) remove(p) else add(p, l)
        panelOpen = !panelOpen
    }

    private fun toggle(v: View?) {
        if (v == null) return
        v.visibility = if (v.visibility == View.VISIBLE) View.GONE else View.VISIBLE
    }

    private fun addGoal(d: Int) {
        val antes = goal
        setGoal(goal + d)
        if (antes < goalMax && goal >= goalMax) Sonidos.play(1)
    }

    private fun setGoal(v: Int) {
        goal = v.coerceIn(0, goalMax)
        prefs.edit().putInt("goal", goal).apply()
        refreshGoal()
    }

    private fun refreshGoal() {
        goalText?.text = "🎯 ${Cfg.get(prefs, "goalName")}: $goal / $goalMax" + if (goal >= goalMax) " ✅" else ""
        goalBar?.max = goalMax
        goalBar?.progress = goal
    }

    private fun showScene(msg: String, color: Int) {
        hideScene()
        val s = TextView(this).apply {
            this.text = msg
            setTextColor(Color.WHITE)
            textSize = 34f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            setBackgroundColor(color)
        }
        scene = s
        add(s, lp(MATCH, MATCH, Gravity.CENTER, false))
        front()
    }

    private fun hideScene() {
        scene?.let { remove(it) }
        scene = null
    }

    /** Vuelve a poner el botón y el panel por encima de todo. */
    private fun front() {
        val b = bubble
        val bl = bubbleLp
        if (b != null && bl != null) {
            remove(b)
            add(b, bl)
        }
        if (panelOpen) {
            val p = panel
            val pl = panelLp
            if (p != null && pl != null) {
                remove(p)
                add(p, pl)
            }
        }
    }

    private fun playUri(u: Uri) {
        try {
            MediaPlayer.create(this, u)?.apply {
                setOnCompletionListener { it.release() }
                start()
            }
        } catch (_: Exception) {
        }
    }

    // ---------- Helpers de UI ----------

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun label(t: String) = TextView(this).apply {
        text = t
        setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(0, dp(10), 0, dp(2))
    }

    private fun btn(t: String, f: () -> Unit) = Button(this).apply {
        text = t
        textSize = 12f
        isAllCaps = false
        setOnClickListener { f() }
    }

    private fun row(vs: List<View>) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        vs.forEach { addView(it, LinearLayout.LayoutParams(0, WRAP, 1f)) }
    }

    private fun lp(w: Int, h: Int, gravity: Int, touchable: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT
        ).apply { this.gravity = gravity }
    }

    private fun add(v: View, p: WindowManager.LayoutParams) {
        try { wm.addView(v, p) } catch (_: Exception) {}
    }

    private fun remove(v: View) {
        try { wm.removeView(v) } catch (_: Exception) {}
    }

    private fun drag(v: View, p: WindowManager.LayoutParams, onTap: () -> Unit = {}) {
        var sx = 0
        var sy = 0
        var tx = 0f
        var ty = 0f
        var moved = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = p.x
                    sy = p.y
                    tx = e.rawX
                    ty = e.rawY
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - tx
                    val dy = e.rawY - ty
                    if (abs(dx) > 10 || abs(dy) > 10) moved = true
                    if (moved) {
                        p.x = sx + dx.toInt()
                        p.y = sy + dy.toInt()
                        try { wm.updateViewLayout(v, p) } catch (_: Exception) {}
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) onTap()
                }
            }
            true
        }
    }
}
