package aa.projek.browser

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebChromeClient
import android.widget.*

class MainActivity : Activity() {
    private lateinit var content: FrameLayout
    private lateinit var urlBox: EditText
    private lateinit var prog: ProgressBar
    private lateinit var tabBtn: TextView
    private lateinit var backBtn: TextView
    private lateinit var fwdBtn: TextView
    private var placeholder: View? = null
    private var customView: View? = null
    private var customCb: WebChromeClient.CustomViewCallback? = null
    private val listener: () -> Unit = { refresh() }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.statusBarColor = Color.parseColor("#14171C"); window.navigationBarColor = Color.parseColor("#14171C")
        window.decorView.systemUiVisibility = 0
        Core.ensure()
        buildUi()
        handleIntent(intent)
    }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); handleIntent(i) }

    private fun handleIntent(i: Intent?) {
        val u = i?.data?.toString()
        if (i?.action == Intent.ACTION_VIEW && u != null) { Core.newTab(u); i.data = null }
        if (i?.getStringExtra("open")?.isNotBlank() == true) { Core.newTab(i.getStringExtra("open")); i.removeExtra("open") }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.parseColor("#14171C")) }
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(4), dp(4), dp(4), dp(4)) }
        backBtn = iconBtn("◀") { Core.current()?.web?.let { if (it.canGoBack()) it.goBack() } }
        fwdBtn = iconBtn("▶") { Core.current()?.web?.let { if (it.canGoForward()) it.goForward() } }
        val reload = iconBtn("⟳") { Core.current()?.web?.let { if ((Core.current()?.progress ?: 100) < 100) it.stopLoading() else it.reload() } }
        urlBox = EditText(this).apply {
            setSingleLine(); textSize = 14f; setTextColor(Color.WHITE); setHintTextColor(Color.parseColor("#7D8799"))
            hint = "Cari atau ketik alamat"; imeOptions = EditorInfo.IME_ACTION_GO
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setPadding(dp(14), 0, dp(14), 0)
            background = GradientDrawable().apply { setColor(Color.parseColor("#232933")); cornerRadius = dp(20).toFloat() }
            setOnEditorActionListener { v, a, e ->
                if (a == EditorInfo.IME_ACTION_GO || (e?.keyCode == KeyEvent.KEYCODE_ENTER && e.action == KeyEvent.ACTION_DOWN)) {
                    Core.go(v.text.toString()); v.clearFocus()
                    (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0); true
                } else false
            }
            setOnFocusChangeListener { v, f -> if (f) (v as EditText).selectAll() }
        }
        tabBtn = iconBtn("1") { showTabs() }.apply {
            background = GradientDrawable().apply { setStroke(dp(2), Color.WHITE); cornerRadius = dp(6).toFloat() }
            textSize = 12f; minWidth = dp(26); minHeight = dp(26)
        }
        val menu = iconBtn("⋮") { showMenu() }
        bar.addView(backBtn); bar.addView(fwdBtn); bar.addView(reload)
        bar.addView(urlBox, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(2); marginEnd = dp(6) })
        bar.addView(tabBtn, LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginEnd = dp(4) }); bar.addView(menu)
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))
        prog = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; progressDrawable.setTint(Color.parseColor("#4F8CFF")) }
        root.addView(prog, LinearLayout.LayoutParams(-1, dp(3)))
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        Core.onCustomView = { v, cb -> showCustom(v, cb) }
        Core.onHideCustom = { hideCustom() }
    }

    private fun showCustom(v: View, cb: WebChromeClient.CustomViewCallback) {
        customView?.let { hideCustom() }
        customView = v; customCb = cb
        (window.decorView as ViewGroup).addView(v, ViewGroup.LayoutParams(-1, -1))
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    private fun hideCustom() {
        val v = customView ?: return
        (v.parent as? ViewGroup)?.removeView(v); customView = null
        customCb?.onCustomViewHidden(); customCb = null
        window.decorView.systemUiVisibility = 0
    }

    private fun refresh() {
        val t = Core.current() ?: return
        if (OverlayService.running) showPlaceholder() else {
            placeholder?.let { content.removeView(it); placeholder = null }
            if (t.web.parent !== content) {
                (t.web.parent as? ViewGroup)?.removeView(t.web)
                content.removeAllViews(); content.addView(t.web, FrameLayout.LayoutParams(-1, -1))
            }
        }
        if (!urlBox.hasFocus()) urlBox.setText(t.url)
        prog.progress = t.progress; prog.visibility = if (t.progress in 1..99) View.VISIBLE else View.INVISIBLE
        tabBtn.text = Core.tabs.size.toString()
        backBtn.alpha = if (t.web.canGoBack()) 1f else .35f
        fwdBtn.alpha = if (t.web.canGoForward()) 1f else .35f
    }

    private fun showPlaceholder() {
        if (placeholder != null) return
        content.removeAllViews()
        val p = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(dp(24), dp(24), dp(24), dp(24))
            addView(TextView(this@MainActivity).apply { text = "Browser sedang tampil sebagai jendela overlay."; setTextColor(Color.WHITE); textSize = 16f; gravity = Gravity.CENTER })
            addView(Button(this@MainActivity).apply { text = "Kembalikan ke aplikasi"; setOnClickListener { startService(Intent(this@MainActivity, OverlayService::class.java).setAction(OverlayService.A_STOP)) } })
        }
        placeholder = p; content.addView(p, FrameLayout.LayoutParams(-1, -1))
    }

    override fun onResume() { super.onResume(); Core.addListener(listener); refresh() }
    override fun onPause() { super.onPause(); Core.removeListener(listener); Core.persistTabs() }

    override fun onBackPressed() {
        if (customView != null) { Core.current()?.web?.webChromeClient?.onHideCustomView(); return }
        val w = Core.current()?.web
        if (!OverlayService.running && w != null && w.canGoBack()) w.goBack() else moveTaskToBack(true)
    }

    private fun showTabs() {
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(8), dp(8), dp(8)) }
        lateinit var dlg: AlertDialog
        Core.tabs.forEachIndexed { i, t ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(10), dp(8), dp(10)) }
            row.addView(TextView(this).apply { text = (if (i == Core.cur) "● " else "○ ") + t.title.take(40); setTextColor(Color.BLACK); textSize = 15f; setOnClickListener { Core.select(i); dlg.dismiss() } }, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(TextView(this).apply { text = "✕"; textSize = 18f; setPadding(dp(14), 0, dp(6), 0); setOnClickListener { Core.closeTab(i); dlg.dismiss(); showTabs() } })
            list.addView(row)
        }
        dlg = AlertDialog.Builder(this).setTitle("Tab (${Core.tabs.size})").setView(ScrollView(this).apply { addView(list) })
            .setPositiveButton("Tab baru") { _, _ -> Core.newTab(null) }.setNegativeButton("Tutup", null).create()
        dlg.show()
    }

    private fun showMenu() {
        val t = Core.current()
        val isBm = t != null && Store.bookmarks.any { it.url == t.url }
        val items = arrayOf("Tab baru", if (isBm) "Hapus bookmark" else "Tambah bookmark", "Bookmark", "Riwayat",
            if (t?.desktop == true) "Mode desktop: nyala (ketuk untuk matikan)" else "Mode desktop: mati", "Jadikan jendela overlay", "Bersihkan data penjelajahan")
        AlertDialog.Builder(this).setItems(items) { _, w ->
            when (w) {
                0 -> Core.newTab(null)
                1 -> if (t != null && t.url.isNotBlank()) toast(if (Store.toggleBookmark(t.title, t.url)) "Bookmark ditambahkan" else "Bookmark dihapus") else toast("Buka halaman dulu")
                2 -> showList("Bookmark", Store.bookmarks.reversed())
                3 -> showList("Riwayat", Store.history.reversed().take(100))
                4 -> t?.let { Core.toggleDesktop(it) }
                5 -> startOverlay()
                6 -> AlertDialog.Builder(this).setMessage("Hapus cookie, cache, dan riwayat?").setPositiveButton("Hapus") { _, _ ->
                    android.webkit.CookieManager.getInstance().removeAllCookies(null); Core.tabs.forEach { it.web.clearCache(true); it.web.clearHistory() }
                    Store.history.clear(); Store.save(); toast("Dibersihkan") }.setNegativeButton("Batal", null).show()
            }
        }.show()
    }

    private fun showList(title: String, items: List<Store.Bm>) {
        if (items.isEmpty()) { toast("$title kosong"); return }
        AlertDialog.Builder(this).setTitle(title).setItems(items.map { it.title.take(40).ifBlank { it.url } + "\n" + it.url.take(50) }.toTypedArray()) { _, i -> Core.go(items[i].url) }
            .setNegativeButton("Tutup", null).show()
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            toast("Izinkan 'Tampil di atas aplikasi lain' lalu coba lagi")
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))); return
        }
        if (android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        startForegroundService(Intent(this, OverlayService::class.java).setAction(OverlayService.A_SHOW))
        moveTaskToBack(true)
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()
}
