package aa.projek.browser

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.*
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebChromeClient
import android.widget.*

/** Jendela browser melayang: bisa digeser, diubah ukurannya, diperkecil jadi gelembung, dan diatur transparansinya. */
class OverlayService : Service() {
    companion object {
        const val A_SHOW = "aa.projek.browser.SHOW"
        const val A_STOP = "aa.projek.browser.STOP"
        @Volatile var running = false
    }

    private lateinit var wm: WindowManager
    private var root: FrameLayout? = null
    private lateinit var lp: WindowManager.LayoutParams
    private lateinit var column: LinearLayout
    private lateinit var webHost: FrameLayout
    private lateinit var title: TextView
    private lateinit var urlBox: EditText
    private lateinit var tabBtn: TextView
    private lateinit var backBtn: TextView
    private lateinit var fwdBtn: TextView
    private lateinit var prog: ProgressBar
    private lateinit var grip: View
    private lateinit var bubble: TextView
    private var minimized = false
    private var editing = false
    private var sw = 0
    private var sh = 0
    private val listener: () -> Unit = { refreshUi() }
    private val alphas = floatArrayOf(1f, .8f, .6f, .4f)

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("ov", "Jendela overlay", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, OverlayService::class.java).setAction(A_STOP), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "ov").setSmallIcon(R.drawable.ic_notif).setContentTitle("AA Browser tampil sebagai overlay").setContentIntent(open)
            .addAction(Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_notif), "Tutup", stop).build()).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(9, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(9, n)
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == A_STOP) { stopSelf(); return START_NOT_STICKY }
        Core.ensure()
        i?.getStringExtra("url")?.takeIf { it.isNotBlank() }?.let { Core.newTab(it) }
        if (root == null) show()
        return START_NOT_STICKY
    }

    private fun screen() { val m = resources.displayMetrics; sw = m.widthPixels; sh = m.heightPixels }

    private fun ov(): Store.Ov {
        Store.ov?.let { return it }
        val land = sw > sh
        return Store.Ov(if (land) .3f else .05f, if (land) .08f else .1f, if (land) .55f else .9f, if (land) .8f else .5f, 1f).also { Store.ov = it }
    }

    private fun show() {
        screen()
        val o = ov()
        val ctx = this
        val r = object : FrameLayout(ctx) {
            override fun dispatchKeyEvent(e: KeyEvent): Boolean {
                if (e.keyCode == KeyEvent.KEYCODE_BACK && e.action == KeyEvent.ACTION_UP && editing) { setEditing(false); return true }
                return super.dispatchKeyEvent(e)
            }
        }.apply { background = GradientDrawable().apply { setColor(Color.parseColor("#F014171C")); cornerRadius = dp(8).toFloat(); setStroke(dp(1), Color.parseColor("#4F8CFF")) } }

        // baris 1: judul (tempat menggeser) + tombol jendela
        title = TextView(ctx).apply { setTextColor(Color.WHITE); textSize = 12f; maxLines = 1; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), 0, 0, 0) }
        val bMin = iconBtn("—") { setMinimized(true) }
        val bApp = iconBtn("⤢") { startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); stopSelf() }
        val bClose = iconBtn("✕") { Log.i(Core.TAG, "OV_CLOSED"); stopSelf() }
        val row1 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; setBackgroundColor(Color.parseColor("#1A1E26"))
            addView(title, LinearLayout.LayoutParams(0, -1, 1f)); addView(bMin, LinearLayout.LayoutParams(dp(40), -1))
            addView(bApp, LinearLayout.LayoutParams(dp(40), -1)); addView(bClose, LinearLayout.LayoutParams(dp(40), -1))
        }
        // baris 2: navigasi
        backBtn = iconBtn("◀", 34) { Core.current()?.web?.let { if (it.canGoBack()) it.goBack() } }
        fwdBtn = iconBtn("▶", 34) { Core.current()?.web?.let { if (it.canGoForward()) it.goForward() } }
        val reload = iconBtn("⟳", 34) { Core.current()?.web?.let { if ((Core.current()?.progress ?: 100) < 100) it.stopLoading() else it.reload() } }
        urlBox = EditText(ctx).apply {
            setSingleLine(); textSize = 12f; setTextColor(Color.WHITE); setHintTextColor(Color.parseColor("#7D8799")); hint = "Cari atau ketik alamat"
            imeOptions = EditorInfo.IME_ACTION_GO; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setPadding(dp(10), 0, dp(10), 0)
            background = GradientDrawable().apply { setColor(Color.parseColor("#2A3140")); cornerRadius = dp(14).toFloat() }
            setOnTouchListener { v, e -> if (e.actionMasked == MotionEvent.ACTION_DOWN && !editing) { setEditing(true); v.requestFocus(); v.post { (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(v, 0) } }; false }
            setOnEditorActionListener { v, a, e ->
                if (a == EditorInfo.IME_ACTION_GO || (e?.keyCode == KeyEvent.KEYCODE_ENTER && e.action == KeyEvent.ACTION_DOWN)) {
                    Core.go(v.text.toString()); setEditing(false); true
                } else false
            }
        }
        tabBtn = iconBtn("⧉1", 38) { val n = Core.tabs.size; if (n > 0) Core.select((Core.cur + 1) % n) }.apply {
            textSize = 13f; setOnLongClickListener { Core.closeTab(Core.cur); true }
        }
        val bNew = iconBtn("＋", 32) { Core.newTab(null) }
        val bAlpha = iconBtn("◐", 32) {
            val a = ov(); val i = (alphas.indexOfFirst { Math.abs(it - a.alpha) < .05f } + 1) % alphas.size
            a.alpha = alphas[i]; lp.alpha = a.alpha; Store.save(); wm.updateViewLayout(root, lp)
        }
        val row2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.parseColor("#14171C"))
            addView(backBtn, LinearLayout.LayoutParams(dp(34), -1)); addView(fwdBtn, LinearLayout.LayoutParams(dp(34), -1)); addView(reload, LinearLayout.LayoutParams(dp(34), -1))
            addView(urlBox, LinearLayout.LayoutParams(0, dp(28), 1f).apply { marginStart = dp(2); marginEnd = dp(4) })
            addView(tabBtn, LinearLayout.LayoutParams(dp(38), -1)); addView(bNew, LinearLayout.LayoutParams(dp(32), -1)); addView(bAlpha, LinearLayout.LayoutParams(dp(32), -1))
        }
        prog = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progressDrawable.setTint(Color.parseColor("#4F8CFF")) }
        webHost = FrameLayout(ctx)
        column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(row1, LinearLayout.LayoutParams(-1, dp(34))); addView(row2, LinearLayout.LayoutParams(-1, dp(36)))
            addView(prog, LinearLayout.LayoutParams(-1, dp(2))); addView(webHost, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        r.addView(column, FrameLayout.LayoutParams(-1, -1))
        grip = View(ctx).apply { background = GradientDrawable().apply { setColor(Color.parseColor("#4F8CFF")); cornerRadius = dp(4).toFloat() } }
        r.addView(grip, FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM or Gravity.END))
        bubble = TextView(ctx).apply {
            text = "🌐"; textSize = 24f; gravity = Gravity.CENTER; visibility = View.GONE
            background = GradientDrawable().apply { setColor(Color.parseColor("#14171C")); cornerRadius = dp(26).toFloat(); setStroke(dp(2), Color.parseColor("#4F8CFF")) }
        }
        r.addView(bubble, FrameLayout.LayoutParams(-1, -1))

        lp = WindowManager.LayoutParams((o.w * sw).toInt(), (o.h * sh).toInt(), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = (o.x * sw).toInt(); y = (o.y * sh).toInt(); alpha = o.alpha; softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN }

        // geser lewat judul
        var dx = 0f; var dy = 0f; var ox = 0; var oy = 0
        title.setOnTouchListener { _, e ->
            Log.i(Core.TAG, "OV_TOUCH ${e.actionMasked}")
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; ox = lp.x; oy = lp.y }
                MotionEvent.ACTION_MOVE -> { moveTo(ox + (e.rawX - dx).toInt(), oy + (e.rawY - dy).toInt()) }
                MotionEvent.ACTION_UP -> saveFrame()
            }
            true
        }
        // gelembung: geser, ketuk = kembali besar
        var moved = false
        bubble.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; ox = lp.x; oy = lp.y; moved = false }
                MotionEvent.ACTION_MOVE -> { if (Math.abs(e.rawX - dx) + Math.abs(e.rawY - dy) > dp(8)) { moved = true; moveTo(ox + (e.rawX - dx).toInt(), oy + (e.rawY - dy).toInt()) } }
                MotionEvent.ACTION_UP -> { if (moved) saveFrame() else setMinimized(false) }
            }
            true
        }
        // ubah ukuran
        var rw = 0; var rh = 0
        grip.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; rw = lp.width; rh = lp.height }
                MotionEvent.ACTION_MOVE -> {
                    lp.width = (rw + e.rawX - dx).toInt().coerceIn(dp(200), sw); lp.height = (rh + e.rawY - dy).toInt().coerceIn(dp(160), sh)
                    wm.updateViewLayout(root, lp)
                }
                MotionEvent.ACTION_UP -> saveFrame()
            }
            true
        }
        root = r
        wm.addView(r, lp)
        Log.i(Core.TAG, "OVERLAY_ADDED lp=${lp.x},${lp.y} size=${lp.width}x${lp.height} screen=${sw}x${sh}")
        running = true
        Core.onCustomView = { v, cb -> showCustom(v, cb) }
        Core.onHideCustom = { hideCustom() }
        Core.addListener(listener)
        Core.changed()
    }

    private var customView: View? = null
    private var customCb: WebChromeClient.CustomViewCallback? = null
    private fun showCustom(v: View, cb: WebChromeClient.CustomViewCallback) {
        hideCustom(); customView = v; customCb = cb; root?.addView(v, FrameLayout.LayoutParams(-1, -1))
    }
    private fun hideCustom() {
        customView?.let { (it.parent as? ViewGroup)?.removeView(it) }; customView = null
        customCb?.onCustomViewHidden(); customCb = null
    }

    private fun moveTo(x: Int, y: Int) {
        lp.x = x.coerceIn(0, (sw - dp(40)).coerceAtLeast(0)); lp.y = y.coerceIn(0, (sh - dp(40)).coerceAtLeast(0))
        wm.updateViewLayout(root, lp)
    }

    private fun saveFrame() {
        val o = ov()
        o.x = lp.x / sw.toFloat(); o.y = lp.y / sh.toFloat()
        if (!minimized) { o.w = lp.width / sw.toFloat(); o.h = lp.height / sh.toFloat() }
        Store.save()
    }

    private fun setMinimized(m: Boolean) {
        minimized = m
        val o = ov()
        if (m) {
            Log.i(Core.TAG, "OV_MIN")
            setEditing(false)
            bubble.visibility = View.VISIBLE; column.visibility = View.INVISIBLE; grip.visibility = View.GONE
            lp.width = dp(52); lp.height = dp(52)
        } else {
            Log.i(Core.TAG, "OV_RESTORE")
            bubble.visibility = View.GONE; column.visibility = View.VISIBLE; grip.visibility = View.VISIBLE
            lp.width = (o.w * sw).toInt(); lp.height = (o.h * sh).toInt()
            lp.x = lp.x.coerceIn(0, (sw - lp.width).coerceAtLeast(0)); lp.y = lp.y.coerceIn(0, (sh - lp.height).coerceAtLeast(0))
        }
        wm.updateViewLayout(root, lp)
    }

    /** Jendela dibuat tidak fokus agar keyboard fisik tetap ke game; hanya fokus saat mengetik alamat. */
    private fun setEditing(e: Boolean) {
        editing = e
        lp.flags = if (e) lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv() else lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        Log.i(Core.TAG, "OV_EDITING $e")
        try { wm.updateViewLayout(root, lp) } catch (_: Throwable) {}
        if (!e) {
            urlBox.clearFocus()
            (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(urlBox.windowToken, 0)
        }
    }

    private fun refreshUi() {
        val t = Core.current() ?: return
        if (root == null) return
        if (t.web.parent !== webHost) {
            (t.web.parent as? ViewGroup)?.removeView(t.web)
            webHost.removeAllViews(); webHost.addView(t.web, FrameLayout.LayoutParams(-1, -1))
        }
        title.text = t.title
        if (!urlBox.hasFocus()) urlBox.setText(t.url)
        tabBtn.text = "⧉" + Core.tabs.size
        prog.progress = t.progress; prog.visibility = if (t.progress in 1..99) View.VISIBLE else View.INVISIBLE
        backBtn.alpha = if (t.web.canGoBack()) 1f else .35f
        fwdBtn.alpha = if (t.web.canGoForward()) 1f else .35f
    }

    override fun onConfigurationChanged(c: Configuration) {
        super.onConfigurationChanged(c)
        if (root == null) return
        screen(); val o = ov()
        if (!minimized) { lp.width = (o.w * sw).toInt(); lp.height = (o.h * sh).toInt() }
        lp.x = (o.x * sw).toInt().coerceIn(0, (sw - dp(40)).coerceAtLeast(0)); lp.y = (o.y * sh).toInt().coerceIn(0, (sh - dp(40)).coerceAtLeast(0))
        wm.updateViewLayout(root, lp)
    }

    override fun onDestroy() {
        running = false
        Core.removeListener(listener)
        Core.onCustomView = null; Core.onHideCustom = null
        hideCustom()
        root?.let { r ->
            Core.current()?.web?.let { (it.parent as? ViewGroup)?.removeView(it) }
            try { wm.removeView(r) } catch (_: Throwable) {}
        }
        root = null
        Core.changed()
        super.onDestroy()
    }
}
