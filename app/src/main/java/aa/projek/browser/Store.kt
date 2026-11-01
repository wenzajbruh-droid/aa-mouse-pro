package aa.projek.browser

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Penyimpanan sederhana (bookmark, riwayat, tab terakhir, posisi jendela overlay) di filesDir/browser.json. */
object Store {
    class Bm(val title: String, val url: String)
    class Ov(var x: Float, var y: Float, var w: Float, var h: Float, var alpha: Float)

    val bookmarks = ArrayList<Bm>()
    val history = ArrayList<Bm>()
    val tabs = ArrayList<String>()
    var ov: Ov? = null
    private var file: File? = null

    fun init(ctx: Context) {
        file = File(ctx.filesDir, "browser.json")
        try {
            val o = JSONObject(file!!.readText())
            fun read(a: JSONArray?, into: ArrayList<Bm>) {
                if (a == null) return
                for (i in 0 until a.length()) { val b = a.getJSONObject(i); into.add(Bm(b.optString("t"), b.optString("u"))) }
            }
            read(o.optJSONArray("bm"), bookmarks); read(o.optJSONArray("hi"), history)
            o.optJSONArray("tabs")?.let { for (i in 0 until it.length()) tabs.add(it.getString(i)) }
            o.optJSONObject("ov")?.let { ov = Ov(it.optDouble("x", .05).toFloat(), it.optDouble("y", .1).toFloat(), it.optDouble("w", .9).toFloat(), it.optDouble("h", .5).toFloat(), it.optDouble("a", 1.0).toFloat()) }
        } catch (_: Throwable) {}
    }

    fun save() {
        try {
            fun arr(l: List<Bm>) = JSONArray().also { a -> l.forEach { a.put(JSONObject().put("t", it.title).put("u", it.url)) } }
            val o = JSONObject().put("bm", arr(bookmarks)).put("hi", arr(history.takeLast(200)))
                .put("tabs", JSONArray().also { a -> tabs.forEach { a.put(it) } })
            ov?.let { o.put("ov", JSONObject().put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("w", it.w.toDouble()).put("h", it.h.toDouble()).put("a", it.alpha.toDouble())) }
            file?.writeText(o.toString())
        } catch (_: Throwable) {}
    }

    fun addHistory(title: String, url: String) {
        if (url.isBlank() || history.lastOrNull()?.url == url) return
        history.add(Bm(title, url)); save()
    }

    fun toggleBookmark(title: String, url: String): Boolean {
        val i = bookmarks.indexOfFirst { it.url == url }
        val added = i < 0
        if (added) bookmarks.add(Bm(title.ifBlank { url }, url)) else bookmarks.removeAt(i)
        save(); return added
    }
}
