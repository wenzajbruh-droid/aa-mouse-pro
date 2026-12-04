package aa.projek.mp.max

import android.content.Context
import android.content.Intent
import org.json.JSONArray

/** Daftar game yang ditambahkan pengguna (nama paket), disimpan di SharedPreferences. */
object Games {
    private fun prefs(c: Context) = c.getSharedPreferences("games", Context.MODE_PRIVATE)

    fun load(c: Context): MutableList<String> {
        val out = mutableListOf<String>()
        try {
            val a = JSONArray(prefs(c).getString("list", "[]"))
            for (i in 0 until a.length()) out.add(a.getString(i))
        } catch (_: Exception) {}
        return out
    }

    fun save(c: Context, l: List<String>) {
        prefs(c).edit().putString("list", JSONArray(l).toString()).apply()
    }

    /** Aplikasi yang punya ikon launcher, selain aplikasi ini. Pasangan (paket, nama). */
    fun installed(c: Context): List<Pair<String, String>> {
        val pm = c.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != c.packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }

    fun label(c: Context, pkg: String): String = try {
        val pm = c.packageManager
        pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
    } catch (_: Exception) { pkg }

    fun launch(c: Context, pkg: String): Boolean {
        val i = c.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }
}
