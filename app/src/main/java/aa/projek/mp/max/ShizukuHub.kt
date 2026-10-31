package aa.projek.mp.max

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

/** Pembungkus Shizuku (API: dev.rikka.shizuku, Apache-2.0). */
object ShizukuHub {
    const val REQ = 4711

    fun running(): Boolean = try { Shizuku.pingBinder() } catch (_: Throwable) { false }

    fun granted(): Boolean = try {
        running() && !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun uid(): Int = try { Shizuku.getUid() } catch (_: Throwable) { -1 }

    fun requestPermission(onResult: (Boolean) -> Unit) {
        try {
            if (!running()) { onResult(false); return }
            if (granted()) { onResult(true); return }
            lateinit var l: Shizuku.OnRequestPermissionResultListener
            l = Shizuku.OnRequestPermissionResultListener { code, res ->
                if (code == REQ) { Shizuku.removeRequestPermissionResultListener(l); onResult(res == PackageManager.PERMISSION_GRANTED) }
            }
            Shizuku.addRequestPermissionResultListener(l)
            Shizuku.requestPermission(REQ)
        } catch (_: Throwable) { onResult(false) }
    }

    /** Shizuku.newProcess bersifat private sejak API 13.1; dipanggil lewat refleksi (cara yang dipakai aplikasi lain juga). */
    fun exec(cmd: Array<String>): Process {
        val m = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
        m.isAccessible = true
        return m.invoke(null, cmd, null, null) as Process
    }
}
