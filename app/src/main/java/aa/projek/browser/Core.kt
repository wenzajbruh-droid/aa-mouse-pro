package aa.projek.browser

import android.app.Application
import android.app.DownloadManager
import android.graphics.Color
import android.net.Uri
import android.os.Environment
import android.os.Message
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.*

class Tab(val web: WebView) {
    var title = "Tab baru"
    var url = ""
    var progress = 100
    var desktop = false
}

/** Inti browser: daftar tab (WebView) yang dipakai bersama oleh Activity dan jendela overlay. */
object Core {
    const val TAG = "AABR"
    const val START = "aa:start"
    private const val DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    lateinit var app: Application
    val tabs = ArrayList<Tab>()
    var cur = 0
    private val listeners = ArrayList<() -> Unit>()
    var onCustomView: ((View, WebChromeClient.CustomViewCallback) -> Unit)? = null
    var onHideCustom: (() -> Unit)? = null

    fun addListener(l: () -> Unit) { if (!listeners.contains(l)) listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    fun changed() { for (l in listeners.toList()) l() }

    fun current(): Tab? = tabs.getOrNull(cur)

    fun ensure() { if (tabs.isEmpty()) restore() }

    fun restore() {
        val saved = Store.tabs.toList().take(8)
        if (saved.isEmpty()) newTab(START) else saved.forEach { newTab(it) }
        cur = (cur).coerceIn(0, tabs.lastIndex)
    }

    fun persistTabs() {
        Store.tabs.clear(); tabs.forEach { if (it.url.isNotBlank() && it.url.startsWith("http")) Store.tabs.add(it.url) }
        Store.save()
    }

    fun newTab(input: String?): Tab {
        val t = createTab()
        tabs.add(t); cur = tabs.lastIndex
        load(t, input ?: START)
        changed()
        return t
    }

    fun select(i: Int) { if (i in tabs.indices) { cur = i; changed() } }

    fun closeTab(i: Int) {
        val t = tabs.getOrNull(i) ?: return
        (t.web.parent as? ViewGroup)?.removeView(t.web)
        t.web.destroy(); tabs.removeAt(i)
        if (tabs.isEmpty()) newTab(START) else { if (i < cur) cur--; cur = cur.coerceIn(0, tabs.lastIndex) }
        persistTabs(); changed()
    }

    fun go(input: String) { val t = current() ?: newTab(null); load(t, input); changed() }

    fun normalize(raw: String): String {
        val s = raw.trim()
        if (s.isEmpty() || s == START) return START
        if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://.*").matches(s) || s.startsWith("about:") || s.startsWith("data:")) return s
        val host = s.substringBefore('/').substringBefore(':')
        val isLocal = host == "localhost" || Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(host)
        if (!s.contains(' ') && (isLocal || host.contains('.'))) return (if (isLocal) "http://" else "https://") + s
        return "https://www.google.com/search?q=" + Uri.encode(s, null).replace("%20", "+")
    }

    fun load(t: Tab, input: String) {
        val u = normalize(input)
        Log.i(TAG, "NAV $u")
        if (u == START) {
            t.url = ""; t.title = "Halaman awal"
            t.web.loadDataWithBaseURL("https://start.aa.local/", startHtml(), "text/html", "utf-8", null)
        } else { t.url = u; t.web.loadUrl(u) }
    }

    fun toggleDesktop(t: Tab) {
        t.desktop = !t.desktop
        t.web.settings.userAgentString = if (t.desktop) DESKTOP_UA else null
        t.web.reload(); changed()
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun startHtml(): String {
        val tiles = Store.bookmarks.take(12).joinToString("") { "<a class=t href=\"${esc(it.url)}\"><b>${esc(it.title.take(1).uppercase())}</b><span>${esc(it.title.take(18))}</span></a>" }
        return """<!doctype html><html><head><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1"><title>Halaman awal</title>
<style>body{margin:0;background:#14171c;color:#e8ebf2;font-family:sans-serif;text-align:center;padding:8vh 16px}
h1{font-weight:500;margin:0 0 18px}form{max-width:560px;margin:0 auto 28px}
input{width:100%;box-sizing:border-box;padding:14px 18px;border-radius:26px;border:1px solid #333a46;background:#1e232b;color:#fff;font-size:16px;outline:none}
.g{display:flex;flex-wrap:wrap;justify-content:center;gap:14px;max-width:560px;margin:0 auto}
.t{width:78px;color:#c8d0e0;text-decoration:none;font-size:12px}.t b{display:flex;width:48px;height:48px;margin:0 auto 6px;border-radius:24px;background:#2a3140;align-items:center;justify-content:center;font-size:20px}
.t span{display:block;overflow:hidden;white-space:nowrap;text-overflow:ellipsis}p{color:#7d8799;font-size:12px;margin-top:30px}</style></head><body>
<h1>AA Browser</h1><form action="https://www.google.com/search" method=get><input name=q placeholder="Cari di Google atau ketik alamat" autocomplete=off></form>
<div class=g>$tiles</div><p>Tambahkan bookmark lewat menu ⋮ agar muncul di sini.</p></body></html>"""
    }

    private fun createTab(): Tab {
        val w = WebView(app)
        val t = Tab(w)
        val s = w.settings
        s.javaScriptEnabled = true; s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.useWideViewPort = true; s.loadWithOverviewMode = true
        s.builtInZoomControls = true; s.displayZoomControls = false
        s.setSupportMultipleWindows(true); s.javaScriptCanOpenWindowsAutomatically = true
        s.allowFileAccess = false; s.allowContentAccess = false
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)
        w.setBackgroundColor(Color.WHITE)
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean =
                r.url.scheme?.lowercase() !in listOf("http", "https", "about", "data", "blob")
            override fun onPageStarted(v: WebView, url: String?, f: android.graphics.Bitmap?) {
                if (url != null && !url.startsWith("https://start.aa.local")) t.url = url
                t.progress = 0; changed()
            }
            override fun onPageFinished(v: WebView, url: String?) {
                val isStart = url?.startsWith("https://start.aa.local") == true
                if (isStart) { t.url = ""; t.title = "Halaman awal" } else { t.url = url ?: t.url; t.title = (v.title ?: t.url).ifBlank { t.url } }
                t.progress = 100
                Log.i(TAG, "PAGE_FINISHED ${if (isStart) "start" else url}")
                if (!isStart) Store.addHistory(t.title, t.url)
                persistTabs(); changed()
            }
            override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) {
                if (r.isForMainFrame) Log.i(TAG, "PAGE_ERROR ${r.url} ${e.description}")
            }
        }
        w.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(v: WebView, title: String?) { if (!title.isNullOrBlank() && t.url.isNotBlank()) { t.title = title; changed() } }
            override fun onProgressChanged(v: WebView, p: Int) { t.progress = p; changed() }
            override fun onConsoleMessage(m: ConsoleMessage): Boolean { Log.i(TAG, "JS ${m.message()}"); return true }
            override fun onCreateWindow(v: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean {
                val nt = createTab(); tabs.add(nt); cur = tabs.lastIndex
                (resultMsg.obj as WebView.WebViewTransport).webView = nt.web
                resultMsg.sendToTarget(); changed(); return true
            }
            override fun onShowCustomView(view: View, cb: CustomViewCallback) { onCustomView?.invoke(view, cb) ?: cb.onCustomViewHidden() }
            override fun onHideCustomView() { onHideCustom?.invoke() }
        }
        w.setDownloadListener { url, ua, cd, mime, _ ->
            try {
                val r = DownloadManager.Request(Uri.parse(url))
                r.setMimeType(mime); r.addRequestHeader("User-Agent", ua)
                CookieManager.getInstance().getCookie(url)?.let { r.addRequestHeader("Cookie", it) }
                r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, cd, mime))
                app.getSystemService(DownloadManager::class.java).enqueue(r)
                android.widget.Toast.makeText(app, "Mengunduh…", android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: Throwable) { Log.w(TAG, "download gagal: $e") }
        }
        return t
    }
}
