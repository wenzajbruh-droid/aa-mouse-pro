package aa.projek.mp.max.phonepad

import org.json.JSONArray
import org.json.JSONObject

/**
 * Aksi sebuah elemen, disimpan di JSON sebagai teks:
 *  pad:<bit> | trig:L|R | key:<usage HID> | mouse:<0 kiri,1 kanan,2 tengah> | tap:<fx>,<fy>
 *  stick:L | stick:R | stick:keys:<atas>,<kiri>,<bawah>,<kanan> | stick:touch:<fx>,<fy>,<radius>
 *  dpad | touchpad
 * fx/fy = pecahan layar HP B (0..1), radius = pecahan tinggi layar HP B.
 */
sealed interface Action {
    data class Pad(val btn: Int) : Action
    data class Trigger(val right: Boolean) : Action
    data class Key(val usage: Int) : Action
    data class Mouse(val btn: Int) : Action
    data class Tap(val fx: Float, val fy: Float) : Action
    data class StickPad(val right: Boolean) : Action
    data class StickKeys(val up: Int, val left: Int, val down: Int, val right: Int) : Action
    data class StickTouch(val fx: Float, val fy: Float, val fr: Float) : Action
    object Dpad : Action
    object Touchpad : Action

    companion object {
        fun parse(s: String): Action? = try {
            val p = s.trim().split(':')
            when (p[0]) {
                "pad" -> Pad(p[1].toInt())
                "trig" -> Trigger(p[1] == "R")
                "key" -> Key(p[1].toInt())
                "mouse" -> Mouse(p[1].toInt())
                "tap" -> p[1].split(',').let { Tap(it[0].toFloat(), it[1].toFloat()) }
                "stick" -> when (p[1]) {
                    "L", "R" -> StickPad(p[1] == "R")
                    "keys" -> p[2].split(',').map { it.toInt() }.let { StickKeys(it[0], it[1], it[2], it[3]) }
                    "touch" -> p[2].split(',').let { StickTouch(it[0].toFloat(), it[1].toFloat(), it[2].toFloat()) }
                    else -> null
                }
                "dpad" -> Dpad
                "touchpad" -> Touchpad
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }
}

/** Posisi dan ukuran (x, y, w, h) berupa pecahan 0..1 dari layar kontroler. */
data class Element(val id: String, val label: String, val action: String, val x: Float, val y: Float, val w: Float, val h: Float)

data class Layout(val name: String, val elements: List<Element>) {
    fun toJson(): String = JSONObject().put("name", name).put("elements", JSONArray().also { a ->
        elements.forEach {
            a.put(JSONObject().put("id", it.id).put("label", it.label).put("action", it.action)
                .put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("w", it.w.toDouble()).put("h", it.h.toDouble()))
        }
    }).toString()

    companion object {
        fun fromJson(s: String): Layout? = try {
            val o = JSONObject(s)
            val a = o.getJSONArray("elements")
            Layout(o.getString("name"), (0 until a.length()).map {
                val e = a.getJSONObject(it)
                Element(e.getString("id"), e.getString("label"), e.getString("action"),
                    e.getDouble("x").toFloat(), e.getDouble("y").toFloat(), e.getDouble("w").toFloat(), e.getDouble("h").toFloat())
            })
        } catch (_: Exception) {
            null
        }
    }
}

object Presets {
    private fun e(id: String, label: String, action: String, x: Float, y: Float, w: Float, h: Float) = Element(id, label, action, x, y, w, h)

    private const val W = 0x1A; private const val A = 0x04; private const val S = 0x16; private const val D = 0x07
    private const val SPACE = 0x2C; private const val SHIFT = 0xE1; private const val CTRL = 0xE0; private const val KEY_E = 0x08; private const val KEY_R = 0x15

    val gamepad = Layout("Gamepad Xbox/PS", listOf(
        e("lt", "LT", "trig:L", .03f, .03f, .10f, .14f), e("lb", "LB", "pad:${Hid.LB}", .14f, .03f, .10f, .14f),
        e("rb", "RB", "pad:${Hid.RB}", .76f, .03f, .10f, .14f), e("rt", "RT", "trig:R", .87f, .03f, .10f, .14f),
        e("sel", "SEL", "pad:${Hid.SELECT}", .40f, .04f, .08f, .10f), e("sta", "START", "pad:${Hid.START}", .52f, .04f, .08f, .10f),
        e("ls", "", "stick:L", .05f, .22f, .24f, .42f), e("dp", "", "dpad", .20f, .66f, .18f, .30f),
        e("rs", "", "stick:R", .60f, .62f, .22f, .36f),
        e("y", "Y", "pad:${Hid.Y}", .84f, .19f, .09f, .15f), e("x", "X", "pad:${Hid.X}", .76f, .34f, .09f, .15f),
        e("b", "B", "pad:${Hid.B}", .92f, .34f, .07f, .15f), e("a", "A", "pad:${Hid.A}", .84f, .49f, .09f, .15f),
    ))

    val fps = Layout("Keyboard + Mouse (FPS)", listOf(
        e("look", "LIHAT", "touchpad", .45f, .0f, .55f, 1f),
        e("move", "WASD", "stick:keys:$W,$A,$S,$D", .04f, .42f, .26f, .50f),
        e("jump", "SPASI", "key:$SPACE", .36f, .70f, .10f, .22f), e("run", "SHIFT", "key:$SHIFT", .36f, .44f, .10f, .22f),
        e("crouch", "CTRL", "key:$CTRL", .04f, .08f, .10f, .18f), e("reload", "R", "key:$KEY_R", .76f, .26f, .09f, .18f),
        e("fire", "TEMBAK", "mouse:0", .86f, .46f, .12f, .24f), e("aim", "BIDIK", "mouse:1", .74f, .62f, .11f, .24f),
    ))

    val hybrid = Layout("Hybrid (gamepad + keyboard + mouse)", listOf(
        e("look", "LIHAT", "touchpad", .50f, .0f, .50f, 1f),
        e("move", "WASD", "stick:keys:$W,$A,$S,$D", .04f, .40f, .26f, .52f),
        e("e", "E", "key:$KEY_E", .34f, .44f, .09f, .20f), e("jump", "SPASI", "key:$SPACE", .34f, .70f, .12f, .22f),
        e("lb", "LB", "pad:${Hid.LB}", .04f, .05f, .10f, .16f), e("rb", "RB", "pad:${Hid.RB}", .16f, .05f, .10f, .16f),
        e("a", "A", "pad:${Hid.A}", .78f, .64f, .09f, .20f), e("b", "B", "pad:${Hid.B}", .88f, .64f, .09f, .20f),
        e("fire", "TEMBAK", "mouse:0", .86f, .38f, .12f, .22f), e("rt", "RT", "trig:R", .88f, .06f, .10f, .16f),
    ))

    /** Mode sentuhan ke HP B (WiFi/USB tethering lewat ADB): koordinat dalam pecahan layar HP B. */
    val touch = Layout("Sentuh HP B", listOf(
        e("move", "GERAK", "stick:touch:0.16,0.68,0.14", .04f, .40f, .26f, .52f),
        e("fire", "TEMBAK", "tap:0.88,0.62", .84f, .44f, .13f, .26f), e("jump", "LOMPAT", "tap:0.78,0.82", .70f, .70f, .12f, .24f),
        e("reload", "ISI", "tap:0.70,0.50", .70f, .40f, .10f, .20f),
    ))

    val all = listOf(gamepad, fps, hybrid, touch)
}
