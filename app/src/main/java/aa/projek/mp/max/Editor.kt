package aa.projek.mp.max

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.hypot

/**
 * Editor keymap layar penuh di atas game: seret penanda untuk memindah, pilih untuk mengatur
 * tombol keyboard / ukuran / sensitivitas lewat bar atas. Koordinat disimpan relatif 0..1.
 */
class EditorView(ctx: Context, private val prof: Profile, private val done: (Boolean) -> Unit) : FrameLayout(ctx) {
    private class Item(val kind: Int, var x: Float, var y: Float, var key: Int = 0, var label: String = "", var mode: Int = MODE_HOLD, var interval: Int = 50, var duration: Int = 30)

    private val items = ArrayList<Item>()
    private var sel = -1
    private var drag = false
    private var listening = false
    private var joyR = prof.joyRadius
    private var sens = prof.sens
    private var sensY = prof.sensY
    private var accel = prof.accel
    private var row2Kind = -9999
    private val row2: LinearLayout
    private val acc = Color.parseColor("#1FE5A0")
    private val info: TextView
    private val canvasView: View

    private fun dp(v: Float) = v * resources.displayMetrics.density
    private fun keyName(code: Int) = KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_")

    init {
        items.add(Item(K_JOY, prof.joy.x, prof.joy.y))
        items.add(Item(K_LOOK, prof.look.x, prof.look.y))
        items.add(Item(K_FIRE, prof.fire.x, prof.fire.y))
        items.add(Item(K_AIM, prof.aim.x, prof.aim.y))
        for (b in prof.buttons) items.add(Item(K_BTN, b.x, b.y, b.key, b.label, b.mode, b.interval, b.duration))

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = dp(2f) }
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = dp(12f) }

        canvasView = object : View(ctx) {
            override fun onDraw(c: Canvas) {
                val w = width.toFloat()
                val h = height.toFloat()
                c.drawColor(0x66000000)
                for ((i, it) in items.withIndex()) {
                    val cx = it.x * w
                    val cy = it.y * h
                    val on = i == sel
                    fill.color = if (on) 0x551FE5A0 else 0x33FFFFFF
                    line.color = if (on) acc else Color.WHITE
                    line.strokeWidth = if (on) dp(3f) else dp(2f)
                    val label: String
                    when (it.kind) {
                        K_JOY -> { val r = joyR * h; c.drawCircle(cx, cy, r, fill); c.drawCircle(cx, cy, r, line); label = "WASD" }
                        K_LOOK -> {
                            val rc = RectF(cx - dp(70f), cy - dp(44f), cx + dp(70f), cy + dp(44f))
                            c.drawRoundRect(rc, dp(14f), dp(14f), fill); c.drawRoundRect(rc, dp(14f), dp(14f), line); label = "KAMERA"
                        }
                        K_FIRE -> { c.drawCircle(cx, cy, dp(34f), fill); c.drawCircle(cx, cy, dp(34f), line); label = "KLIK KIRI" }
                        K_AIM -> { c.drawCircle(cx, cy, dp(34f), fill); c.drawCircle(cx, cy, dp(34f), line); label = "KLIK KANAN" }
                        else -> {
                            c.drawCircle(cx, cy, dp(26f), fill); c.drawCircle(cx, cy, dp(26f), line)
                            label = if (it.key == 0) "?" else keyName(it.key)
                        }
                    }
                    c.drawText(label, cx, cy + dp(4f), txt)
                    if (on) {
                        line.strokeWidth = dp(1f)
                        c.drawLine(cx, 0f, cx, h, line); c.drawLine(0f, cy, w, cy, line)
                        c.drawText("${cx.toInt()}, ${cy.toInt()}", cx, cy - dp(40f), txt)
                    }
                }
            }

            override fun onTouchEvent(e: MotionEvent): Boolean {
                val w = width.toFloat()
                val h = height.toFloat()
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        var best = -1
                        var bd = dp(56f)
                        for ((i, it) in items.withIndex()) {
                            val d = hypot(it.x * w - e.x, it.y * h - e.y)
                            if (d < bd) { bd = d; best = i }
                        }
                        sel = best; drag = best >= 0; listening = false
                        refreshInfo()
                    }
                    MotionEvent.ACTION_MOVE -> if (drag && sel >= 0) {
                        items[sel].x = (e.x / w).coerceIn(0f, 1f)
                        items[sel].y = (e.y / h).coerceIn(0f, 1f)
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> drag = false
                }
                invalidate()
                return true
            }
        }
        addView(canvasView, LayoutParams(-1, -1))

        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xCC0B0F0E.toInt()); setPadding(dp(8f).toInt(), dp(6f).toInt(), dp(8f).toInt(), dp(6f).toInt())
        }
        info = TextView(ctx).apply { setTextColor(Color.WHITE); textSize = 12.5f; setPadding(dp(8f).toInt(), 0, dp(8f).toInt(), 0) }
        fun b(t: String, f: () -> Unit) = bar.addView(Button(ctx).apply { text = t; isAllCaps = false; textSize = 12f; setOnClickListener { f() } },
            LinearLayout.LayoutParams(-2, dp(40f).toInt()))
        b("+ Tombol") {
            val it = Item(K_BTN, 0.5f, 0.5f); items.add(it); sel = items.size - 1; listening = true; refreshInfo(); canvasView.invalidate()
        }
        b("Atur tombol") { if (sel >= 0 && items[sel].kind == K_BTN) { listening = true; refreshInfo() } }
        b("−") { adjust(-1) }
        b("+") { adjust(1) }
        b("Hapus") { if (sel >= 0 && items[sel].kind == K_BTN) { items.removeAt(sel); sel = -1; listening = false; refreshInfo(); canvasView.invalidate() } }
        bar.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        b("Simpan") { save(); done(true) }
        b("Batal") { done(false) }
        row2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; visibility = View.GONE
            setBackgroundColor(0xCC0B0F0E.toInt()); setPadding(dp(8f).toInt(), 0, dp(8f).toInt(), dp(6f).toInt())
        }
        val top = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        top.addView(bar); top.addView(row2)
        addView(top, LayoutParams(-1, -2, Gravity.TOP))
        refreshInfo()
    }

    private fun adjust(dir: Int) {
        if (sel < 0) return
        when (items[sel].kind) {
            K_JOY -> joyR = (joyR + 0.01f * dir).coerceIn(0.03f, 0.3f)
            K_LOOK -> { sens = (sens + 0.1f * dir).coerceIn(0.2f, 6f); sensY = (sensY + 0.1f * dir).coerceIn(0.2f, 6f) }
        }
        refreshInfo(); canvasView.invalidate()
    }

    /** Baris kedua: pengaturan rinci untuk item terpilih (kamera atau tombol). Dibangun ulang saat pilihan/mode berubah. */
    private fun rebuild2() {
        val kind = if (sel < 0) -1 else items[sel].kind
        val key = sel * 1000 + kind * 10 + (if (kind == K_BTN) items[sel].mode else 0)
        if (key == row2Kind) return
        row2Kind = key
        row2.removeAllViews()
        fun r(t: String, f: () -> Unit) = row2.addView(
            Button(context).apply { text = t; isAllCaps = false; textSize = 11f; setOnClickListener { f() } },
            LinearLayout.LayoutParams(-2, dp(36f).toInt()))
        val upd = { refreshInfo(); canvasView.invalidate() }
        if (kind == K_LOOK) {
            r("Sens X −") { sens = (sens - 0.1f).coerceAtLeast(0.2f); upd() }
            r("Sens X +") { sens = (sens + 0.1f).coerceAtMost(6f); upd() }
            r("Sens Y −") { sensY = (sensY - 0.1f).coerceAtLeast(0.2f); upd() }
            r("Sens Y +") { sensY = (sensY + 0.1f).coerceAtMost(6f); upd() }
            r("Akselerasi −") { accel = (accel - 0.1f).coerceAtLeast(0f); upd() }
            r("Akselerasi +") { accel = (accel + 0.1f).coerceAtMost(2f); upd() }
        } else if (kind == K_BTN) {
            val item = items[sel]
            r("Mode: ${MODE_NAMES[item.mode]}") { item.mode = (item.mode + 1) % 4; upd() }
            if (item.mode != MODE_HOLD) {
                r("Durasi −") { item.duration = (item.duration - 10).coerceAtLeast(10); upd() }
                r("Durasi +") { item.duration = (item.duration + 10).coerceAtMost(1000); upd() }
            }
            if (item.mode == MODE_REPEAT || item.mode == MODE_DOUBLE) {
                r("Interval −") { item.interval = (item.interval - 10).coerceAtLeast(10); upd() }
                r("Interval +") { item.interval = (item.interval + 10).coerceAtMost(1000); upd() }
            }
        }
        row2.visibility = if (row2.childCount == 0) View.GONE else View.VISIBLE
    }

    private fun refreshInfo() {
        rebuild2()
        info.text = when {
            listening -> "Tekan tombol di keyboard… (Back = batal)"
            sel < 0 -> "Seret penanda untuk memindah. Ketuk untuk memilih."
            else -> when (items[sel].kind) {
                K_JOY -> "Joystick WASD, ukuran ${(joyR * 100).toInt()}  (−/+ untuk ukuran)"
                K_LOOK -> "Kamera: X ${"%.1f".format(sens)}, Y ${"%.1f".format(sensY)}, akselerasi ${"%.1f".format(accel)}"
                K_FIRE -> "Tembak: klik kiri mouse"
                K_AIM -> "Bidik: klik kanan mouse"
                else -> {
                    val it = items[sel]
                    "Tombol ${if (it.key == 0) "(belum diatur)" else keyName(it.key)} · ${MODE_NAMES[it.mode]}" +
                        (if (it.mode != MODE_HOLD) " · durasi ${it.duration} ms" else "") +
                        (if (it.mode == MODE_REPEAT || it.mode == MODE_DOUBLE) " · interval ${it.interval} ms" else "")
                }
            }
        }
    }

    private fun save() {
        prof.joy = Pt(items[0].x, items[0].y); prof.joyRadius = joyR
        prof.look = Pt(items[1].x, items[1].y); prof.sens = sens; prof.sensY = sensY; prof.accel = accel
        prof.fire = Pt(items[2].x, items[2].y); prof.aim = Pt(items[3].x, items[3].y)
        prof.buttons = items.filter { it.kind == K_BTN && it.key != 0 }
            .map { KeyBtn(it.key, it.x, it.y, if (it.label.isEmpty()) keyName(it.key) else it.label, it.mode, it.interval, it.duration) }.toMutableList()
    }

    override fun dispatchKeyEvent(ev: KeyEvent): Boolean {
        if (ev.action == KeyEvent.ACTION_DOWN) {
            val code = ev.keyCode
            if (listening && sel >= 0 && items[sel].kind == K_BTN) {
                val taken = code == KeyEvent.KEYCODE_F8 || code in intArrayOf(prof.kUp, prof.kLeft, prof.kDown, prof.kRight) ||
                    items.withIndex().any { (i, x) -> i != sel && x.kind == K_BTN && x.key == code }
                if (code == KeyEvent.KEYCODE_BACK || code == KeyEvent.KEYCODE_ESCAPE) listening = false
                else if (taken) { info.text = "Tombol itu sudah dipakai (F8 dan WASD dicadangkan). Pilih tombol lain."; return true }
                else { items[sel].key = code; items[sel].label = keyName(code); listening = false }
                refreshInfo(); canvasView.invalidate()
                return true
            }
            if (code == KeyEvent.KEYCODE_BACK) { done(false); return true }
        }
        return super.dispatchKeyEvent(ev)
    }

    companion object {
        const val K_JOY = 0
        const val K_LOOK = 1
        const val K_FIRE = 2
        const val K_AIM = 3
        const val K_BTN = 4
        private val MODE_NAMES = arrayOf("Tahan", "Ketuk", "Ulang", "Dua kali")
    }
}

/** Menampilkan EditorView sebagai jendela overlay (butuh izin tampil di atas aplikasi lain). */
class EditorService : Service() {
    private lateinit var wm: WindowManager
    private var view: EditorView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startFg()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        // Pemetaan aktif akan menangkap keyboard; hentikan dulu agar editor bisa menerima tombol.
        if (CaptureService.running) startService(Intent(this, CaptureService::class.java).setAction(CaptureService.ACTION_STOP))
        if (view == null) {
            val pkg = intent?.getStringExtra("pkg") ?: ""
            val p = Profile.load(this, pkg)
            val v = EditorView(this, p) { ok ->
                if (ok) Profile.save(this, p, pkg)
                stopSelf()
            }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            wm.addView(v, lp)
            view = v
        }
        return START_NOT_STICKY
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("cap", "AA Mouse Pro", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "cap").setSmallIcon(R.drawable.ic_notif).setContentTitle("Editor keymap terbuka").build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(8, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(8, n)
    }

    override fun onDestroy() {
        view?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        view = null
        super.onDestroy()
    }
}
