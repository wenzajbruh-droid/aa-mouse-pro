package aa.projek.mp.max

import android.content.Context
import android.view.KeyEvent
import android.view.MotionEvent
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Titik pada layar, koordinat 0..1 relatif ukuran layar (tidak tergantung resolusi). */
class Pt(var x: Float, var y: Float)

/** Mode tombol: tahan (jari turun selama tombol ditahan), ketuk sekali, ketuk berulang, ketuk dua kali. */
const val MODE_HOLD = 0
const val MODE_TAP = 1
const val MODE_REPEAT = 2
const val MODE_DOUBLE = 3

/** duration = lama jari menyentuh (ms), interval = jeda antar ketukan (ms). Dipakai oleh mode selain tahan. */
class KeyBtn(var key: Int, var x: Float, var y: Float, var label: String, var mode: Int = MODE_HOLD, var interval: Int = 50, var duration: Int = 30)

class Profile(
    var name: String = "Profil 1",
    // joystick WASD
    var joy: Pt = Pt(0.16f, 0.70f),
    var joyRadius: Float = 0.11f,          // relatif tinggi layar
    var kUp: Int = KeyEvent.KEYCODE_W,
    var kLeft: Int = KeyEvent.KEYCODE_A,
    var kDown: Int = KeyEvent.KEYCODE_S,
    var kRight: Int = KeyEvent.KEYCODE_D,
    // kamera (mouse look)
    var look: Pt = Pt(0.68f, 0.45f),
    var sens: Float = 1.6f,
    // tombol mouse
    var fire: Pt = Pt(0.88f, 0.70f),       // klik kiri
    var aim: Pt = Pt(0.80f, 0.58f),        // klik kanan
    var buttons: MutableList<KeyBtn> = mutableListOf(
        KeyBtn(KeyEvent.KEYCODE_SPACE, 0.92f, 0.50f, "Lompat"),
        KeyBtn(KeyEvent.KEYCODE_R, 0.80f, 0.85f, "Isi ulang"),
        KeyBtn(KeyEvent.KEYCODE_E, 0.72f, 0.72f, "Aksi"),
        KeyBtn(KeyEvent.KEYCODE_SHIFT_LEFT, 0.10f, 0.45f, "Lari"),
        KeyBtn(KeyEvent.KEYCODE_C, 0.92f, 0.85f, "Jongkok")
    ),
    var sensY: Float = 1.6f,               // sensitivitas vertikal kamera (sens = horizontal)
    var accel: Float = 0f                  // akselerasi kamera: gerakan cepat makin jauh (0 = mati)
) {
    fun toJson(): JSONObject = JSONObject()
        .put("name", name)
        .put("joy", pt(joy)).put("joyRadius", joyRadius.toDouble())
        .put("keys", JSONArray(listOf(kUp, kLeft, kDown, kRight)))
        .put("look", pt(look)).put("sens", sens.toDouble()).put("sensY", sensY.toDouble()).put("accel", accel.toDouble())
        .put("fire", pt(fire)).put("aim", pt(aim))
        .put("buttons", JSONArray().also { a ->
            for (b in buttons) a.put(JSONObject().put("key", b.key).put("x", b.x.toDouble()).put("y", b.y.toDouble()).put("label", b.label)
                .put("mode", b.mode).put("interval", b.interval).put("duration", b.duration))
        })

    companion object {
        private fun pt(p: Pt) = JSONObject().put("x", p.x.toDouble()).put("y", p.y.toDouble())
        private fun rpt(o: JSONObject, d: Pt) = Pt(o.optDouble("x", d.x.toDouble()).toFloat().coerceIn(0f, 1f), o.optDouble("y", d.y.toDouble()).toFloat().coerceIn(0f, 1f))

        fun fromJson(o: JSONObject): Profile {
            val d = Profile()
            val p = Profile(
                name = o.optString("name", d.name),
                joy = o.optJSONObject("joy")?.let { rpt(it, d.joy) } ?: d.joy,
                joyRadius = o.optDouble("joyRadius", d.joyRadius.toDouble()).toFloat().coerceIn(0.03f, 0.3f),
                look = o.optJSONObject("look")?.let { rpt(it, d.look) } ?: d.look,
                sens = o.optDouble("sens", d.sens.toDouble()).toFloat().coerceIn(0.2f, 6f),
                fire = o.optJSONObject("fire")?.let { rpt(it, d.fire) } ?: d.fire,
                aim = o.optJSONObject("aim")?.let { rpt(it, d.aim) } ?: d.aim
            )
            p.sensY = o.optDouble("sensY", p.sens.toDouble()).toFloat().coerceIn(0.2f, 6f)
            p.accel = o.optDouble("accel", 0.0).toFloat().coerceIn(0f, 2f)
            o.optJSONArray("keys")?.let { if (it.length() == 4) { p.kUp = it.getInt(0); p.kLeft = it.getInt(1); p.kDown = it.getInt(2); p.kRight = it.getInt(3) } }
            o.optJSONArray("buttons")?.let { a ->
                p.buttons = mutableListOf()
                for (i in 0 until a.length()) {
                    val b = a.getJSONObject(i)
                    p.buttons.add(KeyBtn(b.getInt("key"), b.optDouble("x", 0.5).toFloat().coerceIn(0f, 1f), b.optDouble("y", 0.5).toFloat().coerceIn(0f, 1f), b.optString("label", ""),
                        b.optInt("mode", MODE_HOLD).coerceIn(0, 3), b.optInt("interval", 50).coerceIn(10, 1000), b.optInt("duration", 30).coerceIn(10, 1000)))
                }
            }
            return p
        }

        /** id = nama paket game; kosong = profil umum. Nama paket aman dipakai sebagai nama file. */
        private fun file(ctx: Context, id: String) =
            File(ctx.filesDir, if (id.isEmpty()) "profile.json" else "profile_" + id.replace(Regex("[^A-Za-z0-9._]"), "_") + ".json")

        fun load(ctx: Context, id: String = ""): Profile = try {
            val f = file(ctx, id)
            if (f.exists()) fromJson(JSONObject(f.readText())) else Profile()
        } catch (_: Exception) { Profile() }

        fun save(ctx: Context, p: Profile, id: String = "") {
            val f = file(ctx, id)
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(p.toJson().toString())
            tmp.renameTo(f)
        }
    }
}
