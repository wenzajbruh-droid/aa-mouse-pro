package aa.projek.mp.max

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.input.InputManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.InputDevice
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Cangkang aplikasi: rail samping (Mulai Game / Aktivasi / Akun Saya / Pengaturan) di mode landscape.
 * Logika aktivasi (Shizuku, pairing, ADB) dan Web Source sama seperti sebelumnya, hanya dipindah ke tab.
 */
class MainActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var devices: TextView
    private lateinit var cur: LinearLayout
    private lateinit var webList: LinearLayout
    private lateinit var gameList: LinearLayout
    private val tabs = ArrayList<TextView>()
    private val pages = ArrayList<ScrollView>()
    private val cols = ArrayList<LinearLayout>()
    private val BG = Color.parseColor("#0B0F0E")
    private val RAIL = Color.parseColor("#0F1513")
    private val CARD = Color.parseColor("#151C1A")
    private val ACC = Color.parseColor("#1FE5A0")
    private val INK = Color.parseColor("#04130D")
    private val GRAY = Color.parseColor("#9AA3B2")

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun pageTitle(t: String) = cur.addView(TextView(this).apply {
        text = t; setTextColor(Color.WHITE); textSize = 24f; typeface = Typeface.DEFAULT_BOLD
    })

    private fun card(title: String): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply { setColor(CARD); cornerRadius = dp(14).toFloat() }
            setPadding(dp(16), dp(14), dp(16), dp(16))
        }
        c.addView(TextView(this).apply { text = title; setTextColor(Color.WHITE); textSize = 16f; typeface = Typeface.DEFAULT_BOLD })
        cur.addView(c, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        return c
    }

    private fun note(parent: LinearLayout, t: String) = parent.addView(TextView(this).apply {
        text = t; setTextColor(GRAY); textSize = 12.5f; setPadding(0, dp(6), 0, dp(4))
    })

    private fun field(parent: LinearLayout, hint: String, text: String = "", number: Boolean = true): EditText {
        val e = EditText(this).apply {
            this.hint = hint; setText(text); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 14f
            if (number) inputType = InputType.TYPE_CLASS_NUMBER
            setSingleLine()
        }
        parent.addView(e, LinearLayout.LayoutParams(-1, -2))
        return e
    }

    private fun btn(parent: LinearLayout, t: String, primary: Boolean = false, onClick: () -> Unit): Button {
        val b = Button(this).apply {
            text = t; isAllCaps = false; setTextColor(if (primary) INK else Color.WHITE); textSize = 14f
            background = GradientDrawable().apply { setColor(if (primary) ACC else Color.parseColor("#232D2A")); cornerRadius = dp(10).toFloat() }
            setOnClickListener { onClick() }
        }
        parent.addView(b, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(8) })
        return b
    }

    private fun show(i: Int) {
        for ((k, p) in pages.withIndex()) p.visibility = if (k == i) View.VISIBLE else View.GONE
        for ((k, t) in tabs.withIndex()) {
            t.background = GradientDrawable().apply { setColor(if (k == i) ACC else Color.TRANSPARENT); cornerRadius = dp(10).toFloat() }
            t.setTextColor(if (k == i) INK else Color.parseColor("#C5CCDA"))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG; window.navigationBarColor = BG

        val root = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setBackgroundColor(BG) }
        val rail = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(RAIL); setPadding(dp(8), dp(24), dp(8), dp(16)) }
        rail.addView(TextView(this).apply {
            text = "AA\nMouse\nPro"; setTextColor(ACC); textSize = 15f; typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(16))
        })
        val names = listOf("Mulai Game", "Aktivasi", "Akun Saya", "Pengaturan")
        for ((i, n) in names.withIndex()) {
            val t = TextView(this).apply {
                text = n; gravity = Gravity.CENTER; textSize = 12.5f; typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(6), dp(14), dp(6), dp(14)); setOnClickListener { show(i) }
            }
            tabs.add(t); rail.addView(t, LinearLayout.LayoutParams(dp(96), -2).apply { topMargin = dp(6) })
        }
        root.addView(rail, LinearLayout.LayoutParams(-2, -1))
        val frame = FrameLayout(this)
        for (i in names.indices) {
            val sv = ScrollView(this)
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(20), dp(18), dp(24)) }
            sv.addView(col); frame.addView(sv, FrameLayout.LayoutParams(-1, -1)); pages.add(sv); cols.add(col)
        }
        root.addView(frame, LinearLayout.LayoutParams(0, -1, 1f))
        setContentView(root)

        // ---- Tab 1: Mulai Game
        cur = cols[0]
        pageTitle("Mulai Game")
        val st = card("Status")
        status = TextView(this).apply { setTextColor(Color.WHITE); textSize = 13.5f; setPadding(0, dp(8), 0, 0) }
        st.addView(status)
        btn(st, "Izinkan tampil di atas aplikasi lain") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        val gc = card("Game saya")
        note(gc, "Tambahkan game, atur keymap-nya, lalu tekan Mulai. F8 = jeda/lanjut pemetaan. Mouse disembunyikan saat aktif.")
        btn(gc, "+ Tambah Game", true) { addGameDialog() }
        gameList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        gc.addView(gameList)
        refreshGames()

        // ---- Tab 2: Aktivasi
        cur = cols[1]
        pageTitle("Aktivasi")
        val z = card("Shizuku")
        note(z, "Pasang & jalankan aplikasi Shizuku (via Debug nirkabel atau root) lebih dulu. Lalu beri izin dan mulai server di sini. Tidak perlu pairing ulang di aplikasi ini.")
        btn(z, "Beri izin Shizuku") {
            if (!ShizukuHub.running()) post("Shizuku belum berjalan. Buka aplikasi Shizuku dan mulai dulu.")
            else ShizukuHub.requestPermission { ok -> post(if (ok) "Izin Shizuku diberikan" else "Izin Shizuku ditolak") }
        }
        btn(z, "Mulai server lewat Shizuku", true) { AdbHub.startServerShizuku(this) { _, m -> post(m) } }

        val n = card("Pairing lewat notifikasi (disarankan)")
        note(n, "Hubungkan HP ke Wi-Fi. Tekan tombol di bawah, lalu buka Opsi pengembang > Debug nirkabel > Pasangkan perangkat dengan kode pairing. Tarik notifikasi AA Mouse Pro, ketuk 'Isi kode', ketik 6 digit kode. Selesai: ADB tersambung dan server siap otomatis.")
        btn(n, "Mulai pairing lewat notifikasi", true) {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
                toast("Izinkan notifikasi, lalu tekan tombol lagi")
            } else {
                startForegroundService(Intent(this, PairingService::class.java))
                startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
            }
        }

        val w = card("Debug nirkabel manual (Android 11+)")
        note(w, "Buka Opsi pengembang > Debug nirkabel > Pasangkan perangkat dengan kode. Isi port & kode pairing, lalu port koneksi (port di layar utama Debug nirkabel).")
        val pPort = field(w, "Port pairing (mis. 37123)")
        val pCode = field(w, "Kode pairing 6 digit")
        btn(w, "Pasangkan") {
            val port = pPort.text.toString().toIntOrNull(); val code = pCode.text.toString().trim()
            if (port == null || code.length < 6) toast("Isi port dan kode 6 digit") else AdbHub.pair(this, "127.0.0.1", port, code) { _, m -> post(m) }
        }
        val cPort = field(w, "Port koneksi (mis. 41234)")
        btn(w, "Sambung (port di atas)", true) {
            val port = cPort.text.toString().toIntOrNull()
            if (port == null) toast("Isi port koneksi") else AdbHub.connect(this, "127.0.0.1", port) { ok, m -> post(m); if (ok) startServer() }
        }
        btn(w, "Cari & sambung otomatis") { AdbHub.autoConnect(this) { ok, m -> post(m); if (ok) startServer() } }

        val u = card("Debugging USB (lewat komputer, sekali tiap restart)")
        note(u, "Colok HP ke komputer, aktifkan Debugging USB, lalu jalankan di komputer:  adb tcpip 5555  . Cabut kabel, lalu tekan tombol di bawah.")
        val tPort = field(u, "Port", "5555")
        btn(u, "Sambung ke 127.0.0.1", true) {
            val port = tPort.text.toString().toIntOrNull() ?: 5555
            AdbHub.connect(this, "127.0.0.1", port) { ok, m -> post(m); if (ok) startServer() }
        }

        // ---- Tab 3: Akun Saya
        cur = cols[2]
        pageTitle("Akun Saya")
        val dv = card("Info perangkat")
        note(dv, "Model: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "-"}")
        val lc = card("Lisensi")
        note(lc, "Gratis dan sumber terbuka (Apache-2.0). Tanpa iklan, tanpa batas kredit, tanpa akun.")

        // ---- Tab 4: Pengaturan
        cur = cols[3]
        pageTitle("Pengaturan")
        val dc = card("Perangkat input")
        devices = TextView(this).apply { setTextColor(Color.parseColor("#C5CCDA")); textSize = 12.5f; setPadding(0, dp(8), 0, 0) }
        dc.addView(devices)
        val g = card("Alat")
        btn(g, "Mulai pemetaan (profil umum, tanpa pilih game)", true) {
            when {
                !Settings.canDrawOverlays(this) -> toast("Izinkan tampil di atas aplikasi lain dulu")
                !AdbHub.serverReady -> toast("Aktifkan dulu di tab Aktivasi")
                else -> startForegroundService(Intent(this, CaptureService::class.java))
            }
        }
        btn(g, "Hentikan pemetaan") { startService(Intent(this, CaptureService::class.java).setAction(CaptureService.ACTION_STOP)) }
        btn(g, "Layar uji sentuhan") { startActivity(Intent(this, TestPadActivity::class.java)) }
        btn(g, "Putuskan ADB") { AdbHub.disconnect(this); post("Diputus") }

        val rc = card("Skala resolusi (perangkat)")
        note(rc, "Ubah resolusi/DPI layar lewat server injeksi (perlu Aktivasi). Hati-hati: nilai yang aneh bisa membuat layar sulit dipakai; tombol Reset mengembalikan bawaan. Kalau layar terlanjur rusak: adb shell wm size reset && adb shell wm density reset.")
        val dm = resources.displayMetrics
        val rW = field(rc, "Lebar (px)", maxOf(dm.widthPixels, dm.heightPixels).toString())
        val rH = field(rc, "Tinggi (px)", minOf(dm.widthPixels, dm.heightPixels).toString())
        val rD = field(rc, "DPI", dm.densityDpi.toString())
        btn(rc, "Terapkan", true) {
            val w = rW.text.toString().toIntOrNull(); val h = rH.text.toString().toIntOrNull(); val d = rD.text.toString().toIntOrNull()
            when {
                !AdbHub.serverReady -> toast("Aktifkan dulu di tab Aktivasi")
                w == null || h == null || d == null || w !in 320..4000 || h !in 320..4000 || d !in 120..800 -> toast("Angka di luar batas (lebar/tinggi 320-4000, DPI 120-800)")
                else -> { AdbHub.send("r $w $h $d"); toast("Dikirim. Layar bisa berkedip sebentar.") }
            }
        }
        btn(rc, "Reset ke bawaan") {
            if (AdbHub.serverReady) AdbHub.send("r reset") else toast("Aktifkan dulu di tab Aktivasi")
        }

        val wc = card("Web Source (suara, bisa dipindah, offline)")
        note(wc, "Panel web melayang di atas game. Geser lewat bilah atas, ubah ukuran lewat pegangan. Bisa memuat situs (butuh internet) atau file HTML/ZIP lokal (offline, suara tetap jalan).")
        val wUrl = field(wc, "Alamat situs, mis. example.com", "", false)
        val wName = field(wc, "Nama (opsional)", "", false)
        btn(wc, "Tambah Web Source", true) {
            val r = UrlUtil.normalize(wUrl.text.toString())
            if (r.url == null) toast(r.error ?: "URL tidak valid") else {
                val l = WebStore.load(this)
                l.add(SourceItem(name = wName.text.toString().trim().ifBlank { UrlUtil.hostOf(r.url) }, url = r.url).also { it.y = 0.08f + 0.06f * (l.size % 5); it.x = 0.52f - 0.02f * (l.size % 5) })
                WebStore.save(this, l); wUrl.setText(""); wName.setText(""); refreshWeb()
            }
        }
        btn(wc, "Impor file offline (.html / .zip)") {
            try {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                    .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/html", "application/zip", "application/x-zip-compressed", "application/octet-stream")), 7)
            } catch (_: Exception) { toast("Pemilih file tidak tersedia") }
        }
        webList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        wc.addView(webList)
        btn(wc, "Tampilkan panel di atas layar", true) {
            when {
                !Settings.canDrawOverlays(this) -> toast("Izinkan tampil di atas aplikasi lain dulu")
                else -> startForegroundService(Intent(this, WebService::class.java))
            }
        }
        btn(wc, "Tutup semua panel") { startService(Intent(this, WebService::class.java).setAction(WebService.ACTION_STOP)) }
        refreshWeb()

        (getSystemService(INPUT_SERVICE) as InputManager).registerInputDeviceListener(object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(id: Int) = refresh()
            override fun onInputDeviceRemoved(id: Int) = refresh()
            override fun onInputDeviceChanged(id: Int) = refresh()
        }, ui)
        show(0)
        refresh()
    }

    // ---- game
    private fun addGameDialog() {
        val have = Games.load(this)
        val list = Games.installed(this).filter { it.first !in have }
        if (list.isEmpty()) { toast("Tidak ada aplikasi lain untuk ditambahkan"); return }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Pilih game")
            .setItems(list.map { it.second }.toTypedArray()) { _, i -> have.add(list[i].first); Games.save(this, have); refreshGames() }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun refreshGames() {
        gameList.removeAllViews()
        val l = Games.load(this)
        if (l.isEmpty()) {
            gameList.addView(TextView(this).apply {
                text = "Belum Ada Game Nih!\nTambahkan game favoritmu untuk bermain dengan mouse dan keyboard."
                setTextColor(GRAY); textSize = 12.5f; setPadding(0, dp(10), 0, 0)
            })
            return
        }
        for (pkg in l) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(8), 0, 0) }
            val icon = ImageView(this)
            try { icon.setImageDrawable(packageManager.getApplicationIcon(pkg)) } catch (_: Exception) {}
            row.addView(icon, LinearLayout.LayoutParams(dp(44), dp(44)))
            row.addView(TextView(this).apply {
                text = Games.label(this@MainActivity, pkg); setTextColor(Color.WHITE); textSize = 14f; setPadding(dp(12), 0, dp(8), 0)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            fun small(t: String, f: () -> Unit) = row.addView(
                Button(this).apply { text = t; isAllCaps = false; textSize = 12f; setOnClickListener { f() } },
                LinearLayout.LayoutParams(-2, dp(40)).apply { marginStart = dp(6) })
            small("Mulai") { playGame(pkg) }
            small("Keymap") { editKeymap(pkg) }
            small("Hapus") { val x = Games.load(this); x.remove(pkg); Games.save(this, x); refreshGames() }
            gameList.addView(row)
        }
    }

    private fun needOverlay(): Boolean {
        if (Settings.canDrawOverlays(this)) return false
        toast("Izinkan tampil di atas aplikasi lain dulu")
        return true
    }

    private fun playGame(pkg: String) {
        when {
            needOverlay() -> {}
            !AdbHub.serverReady -> { toast("Aktifkan dulu di tab Aktivasi"); show(1) }
            else -> {
                startForegroundService(Intent(this, CaptureService::class.java).putExtra("pkg", pkg))
                if (!Games.launch(this, pkg)) toast("Game tidak bisa dibuka")
            }
        }
    }

    private fun editKeymap(pkg: String) {
        if (needOverlay()) return
        startForegroundService(Intent(this, EditorService::class.java).putExtra("pkg", pkg))
        if (!Games.launch(this, pkg)) toast("Game tidak bisa dibuka")
    }

    // ---- web source
    private fun refreshWeb() {
        webList.removeAllViews()
        val items = WebStore.load(this)
        if (items.isEmpty()) webList.addView(TextView(this).apply { text = "Belum ada Web Source."; setTextColor(GRAY); textSize = 12.5f; setPadding(0, dp(8), 0, 0) })
        for (it in items) {
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(6), 0, 0) }
            line.addView(TextView(this).apply { text = it.name + "\n" + it.url.take(48); setTextColor(Color.WHITE); textSize = 12.5f }, LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(Button(this).apply { text = "Hapus"; isAllCaps = false; textSize = 12f; setOnClickListener { _ ->
                val l = WebStore.load(this@MainActivity); l.removeAll { x -> x.id == it.id }; WebStore.save(this@MainActivity, l); refreshWeb() } }, LinearLayout.LayoutParams(-2, dp(40)))
            webList.addView(line)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != 7 || resultCode != RESULT_OK || uri == null) return
        Thread {
            val msg = try {
                val r = LocalWeb.import(this, uri)
                val l = WebStore.load(this)
                l.add(SourceItem(name = r.name, url = r.url).also { it.y = 0.08f + 0.06f * (l.size % 5) })
                WebStore.save(this, l)
                "Web Source offline ditambahkan"
            } catch (e: Exception) { e.message ?: "Gagal mengimpor" }
            ui.post { toast(msg); refreshWeb() }
        }.start()
    }

    private fun startServer() = AdbHub.startServer(this) { _, m -> post(m) }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
    private fun post(m: String) = ui.post { toast(m); refresh() }

    override fun onResume() { super.onResume(); refresh(); refreshGames() }

    private fun refresh() {
        val ov = Settings.canDrawOverlays(this)
        fun mark(ok: Boolean) = if (ok) "✔" else "✖"
        status.text = "${mark(ov)} Izin tampil di atas aplikasi lain\n" +
            "${mark(AdbHub.isLive(this))} ADB tersambung\n" +
            "${mark(ShizukuHub.granted())} Shizuku siap (berjalan + izin)\n" +
            "${mark(AdbHub.serverReady)} Server injeksi sentuhan\n" +
            "${mark(CaptureService.running)} Pemetaan aktif\n\n" + AdbHub.message
        val kb = ArrayList<String>(); val ms = ArrayList<String>()
        for (id in InputDevice.getDeviceIds()) {
            val d = InputDevice.getDevice(id) ?: continue
            if (d.isVirtual) continue
            val s = d.sources
            if (s and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE) ms.add(d.name)
            if (s and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD && d.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC) kb.add(d.name)
        }
        devices.text = "Keyboard: " + (if (kb.isEmpty()) "tidak terdeteksi" else kb.joinToString(", ")) +
            "\nMouse: " + (if (ms.isEmpty()) "tidak terdeteksi" else ms.joinToString(", "))
    }
}
