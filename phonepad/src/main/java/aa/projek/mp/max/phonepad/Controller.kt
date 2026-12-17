package aa.projek.mp.max.phonepad

/** Tujuan keluaran: report = laporan HID (Bluetooth), touch = baris perintah Injector (ADB). Salah satu diabaikan sesuai mode. */
interface Out {
    fun report(id: Int, data: ByteArray)
    fun touch(line: String)
}

/**
 * Menyimpan status gamepad/keyboard/mouse. Tiap elemen ("owner") menahan tombolnya sendiri,
 * hasil akhirnya gabungan semua owner, jadi dua elemen yang menahan tombol sama tidak saling melepas.
 * shortcut: dipanggil dari thread UI dan langsung mengirim; pindahkan ke thread pengirim bila latensi Bluetooth terasa.
 */
class Controller(private val out: Out, val tw: Int, val th: Int) {
    private val pad = Hid.PadState()
    private val padHeld = HashMap<String, Int>()
    private val keysHeld = HashMap<String, Set<Int>>()
    private val mouseHeld = HashMap<String, Int>()
    private val slots = HashMap<String, Int>()

    private fun sendPad() = out.report(Hid.ID_PAD, Hid.padReport(pad))
    private fun mouseMask() = mouseHeld.values.fold(0) { a, b -> a or b }

    fun pad(owner: String, btn: Int, down: Boolean) {
        if (down) padHeld[owner] = 1 shl btn else padHeld.remove(owner)
        pad.buttons = padHeld.values.fold(0) { a, b -> a or b }
        sendPad()
    }

    fun trigger(right: Boolean, v: Int) { if (right) pad.rt = v else pad.lt = v; sendPad() }

    fun stick(right: Boolean, x: Float, y: Float) {
        val i = if (right) 2 else 0
        pad.axes[i] = Hid.axis(x); pad.axes[i + 1] = Hid.axis(y)
        sendPad()
    }

    fun hat(h: Int) { pad.hat = h; sendPad() }

    fun keys(owner: String, set: Set<Int>) {
        if (set.isEmpty()) keysHeld.remove(owner) else keysHeld[owner] = set
        out.report(Hid.ID_KEY, Hid.keyReport(keysHeld.values.flatten().distinct()))
    }

    fun mouseButtons(owner: String, mask: Int) {
        if (mask == 0) mouseHeld.remove(owner) else mouseHeld[owner] = mask
        out.report(Hid.ID_MOUSE, Hid.mouseReport(mouseMask(), 0, 0))
    }

    fun mouseMove(dx: Int, dy: Int) = out.report(Hid.ID_MOUSE, Hid.mouseReport(mouseMask(), dx, dy))

    private fun px(f: Float) = (f.coerceIn(0f, 1f) * tw).toInt()
    private fun py(f: Float) = (f.coerceIn(0f, 1f) * th).toInt()

    fun touchDown(owner: String, fx: Float, fy: Float) {
        if (owner in slots) return
        val s = (0..9).firstOrNull { it !in slots.values } ?: return
        slots[owner] = s
        out.touch("d $s ${px(fx)} ${py(fy)}")
    }

    fun touchMove(owner: String, fx: Float, fy: Float) {
        val s = slots[owner] ?: return
        out.touch("m $s ${px(fx)} ${py(fy)}")
    }

    fun touchUp(owner: String) {
        val s = slots.remove(owner) ?: return
        out.touch("u $s")
    }

    fun releaseAll() {
        padHeld.clear(); keysHeld.clear(); mouseHeld.clear(); slots.clear()
        pad.buttons = 0; pad.hat = -1; pad.lt = 0; pad.rt = 0; pad.axes.fill(128)
        sendPad()
        out.report(Hid.ID_KEY, Hid.keyReport(emptyList()))
        out.report(Hid.ID_MOUSE, Hid.mouseReport(0, 0, 0))
        out.touch("c")
    }
}
