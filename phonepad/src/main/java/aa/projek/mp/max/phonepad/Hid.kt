package aa.projek.mp.max.phonepad

/** Deskriptor HID gabungan (gamepad + keyboard + mouse) dan pembuat laporan. Tanpa dependensi Android agar bisa diuji di JVM. */
object Hid {
    const val ID_PAD = 1
    const val ID_KEY = 2
    const val ID_MOUSE = 3

    // Indeks bit tombol gamepad. Urutan mengikuti hid-input Linux -> Generic.kl Android
    // (0=A 1=B 3=X 4=Y 6=L1 7=R1 10=Select 11=Start 12=Mode 13=L3 14=R3).
    const val A = 0; const val B = 1; const val X = 3; const val Y = 4
    const val LB = 6; const val RB = 7; const val SELECT = 10; const val START = 11
    const val MODE = 12; const val L3 = 13; const val R3 = 14

    private val RAW = intArrayOf(
        // ---- Gamepad (ID 1): 16 tombol, hat, X Y Z Rz (0..255), Brake + Accelerator sebagai trigger ----
        0x05, 0x01, 0x09, 0x05, 0xA1, 0x01, 0x85, ID_PAD,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x10, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x10, 0x81, 0x02,
        0x05, 0x01, 0x09, 0x39, 0x15, 0x01, 0x25, 0x08, 0x75, 0x04, 0x95, 0x01, 0x81, 0x42,
        0x75, 0x04, 0x95, 0x01, 0x81, 0x03,
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x32, 0x09, 0x35, 0x15, 0x00, 0x26, 0xFF, 0x00, 0x75, 0x08, 0x95, 0x04, 0x81, 0x02,
        0x05, 0x02, 0x09, 0xC5, 0x09, 0xC4, 0x15, 0x00, 0x26, 0xFF, 0x00, 0x75, 0x08, 0x95, 0x02, 0x81, 0x02,
        0xC0,
        // ---- Keyboard (ID 2): modifier, reserved, 6 tombol ----
        0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, ID_KEY,
        0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
        0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
        0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65, 0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00,
        0xC0,
        // ---- Mouse (ID 3): 3 tombol, dx, dy, roda ----
        0x05, 0x01, 0x09, 0x02, 0xA1, 0x01, 0x85, ID_MOUSE, 0x09, 0x01, 0xA1, 0x00,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x03, 0x15, 0x00, 0x25, 0x01, 0x95, 0x03, 0x75, 0x01, 0x81, 0x02,
        0x95, 0x01, 0x75, 0x05, 0x81, 0x03,
        0x05, 0x01, 0x09, 0x30, 0x09, 0x31, 0x09, 0x38, 0x15, 0x81, 0x25, 0x7F, 0x75, 0x08, 0x95, 0x03, 0x81, 0x06,
        0xC0, 0xC0,
    )
    val DESCRIPTOR = ByteArray(RAW.size) { RAW[it].toByte() }

    class PadState {
        var buttons = 0
        var hat = -1                      // -1 netral, 0=N 1=NE ... 7=NW
        val axes = IntArray(4) { 128 }    // X, Y (stik kiri), Z, Rz (stik kanan)
        var lt = 0
        var rt = 0
    }

    /** Data laporan tanpa byte ID (BluetoothHidDevice.sendReport menerima ID terpisah). */
    fun padReport(s: PadState) = byteArrayOf(
        s.buttons.toByte(), (s.buttons shr 8).toByte(), (if (s.hat < 0) 0 else s.hat + 1).toByte(),
        s.axes[0].toByte(), s.axes[1].toByte(), s.axes[2].toByte(), s.axes[3].toByte(), s.lt.toByte(), s.rt.toByte(),
    )

    fun hatOf(u: Boolean, r: Boolean, d: Boolean, l: Boolean): Int {
        val h = (if (r) 1 else 0) - (if (l) 1 else 0)
        val v = (if (d) 1 else 0) - (if (u) 1 else 0)
        return when {
            h == 0 && v == 0 -> -1
            h == 0 && v < 0 -> 0
            h > 0 && v < 0 -> 1
            h > 0 && v == 0 -> 2
            h > 0 && v > 0 -> 3
            h == 0 && v > 0 -> 4
            h < 0 && v > 0 -> 5
            h < 0 && v == 0 -> 6
            else -> 7
        }
    }

    /** -1..1 -> 1..255 (128 = tengah). */
    fun axis(v: Float) = (128 + v.coerceIn(-1f, 1f) * 127f).toInt()

    /** Usage >= 0xE0 adalah modifier (Ctrl/Shift/Alt/GUI); sisanya maksimal 6 tombol biasa. */
    fun keyReport(pressed: Collection<Int>): ByteArray {
        val r = ByteArray(8)
        var n = 2
        for (u in pressed) {
            if (u >= 0xE0) r[0] = (r[0].toInt() or (1 shl (u - 0xE0))).toByte()
            else if (n < 8) r[n++] = u.toByte()
        }
        return r
    }

    fun mouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int = 0) = byteArrayOf(
        buttons.toByte(), dx.coerceIn(-127, 127).toByte(), dy.coerceIn(-127, 127).toByte(), wheel.coerceIn(-127, 127).toByte(),
    )
}
