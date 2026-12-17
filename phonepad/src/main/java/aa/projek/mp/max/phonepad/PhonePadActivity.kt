package aa.projek.mp.max.phonepad

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlin.math.roundToInt

// BtHid hanya dipakai setelah cek SDK_INT >= 28 di ensureBt(); izin dicek di ensureBt() juga.
@SuppressLint("NewApi", "MissingPermission")
class PhonePadActivity : ComponentActivity() {
    private var bt: BtHid? = null
    private var btStatus by mutableStateOf("Bluetooth belum dimulai")
    private var bonded by mutableStateOf<List<BluetoothDevice>>(emptyList())
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) startBt() else btStatus = "Izin Bluetooth ditolak"
    }
    private val prefs by lazy { getSharedPreferences("phonepad", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        PhonePad.targetW = prefs.getInt("tw", PhonePad.targetW)
        PhonePad.targetH = prefs.getInt("th", PhonePad.targetH)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { Root() } }
    }

    override fun onDestroy() { bt?.stop(); super.onDestroy() }

    private fun ensureBt() {
        when {
            Build.VERSION.SDK_INT < 28 -> btStatus = "Bluetooth HID butuh Android 9 atau lebih baru"
            Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED ->
                permission.launch(Manifest.permission.BLUETOOTH_CONNECT)
            else -> startBt()
        }
    }

    private fun startBt() {
        val b = bt ?: BtHid(this) { btStatus = it; bonded = bt?.bonded().orEmpty() }.also { bt = it; it.start() }
        bonded = b.bonded()
    }

    private fun load(): Layout = prefs.getString("layout", null)?.let { Layout.fromJson(it) } ?: Presets.gamepad
    private fun save(l: Layout) = prefs.edit().putString("layout", l.toJson()).apply()

    @Composable
    private fun Root() {
        var playing by remember { mutableStateOf(false) }
        var mode by remember { mutableStateOf(prefs.getString("mode", "bt") ?: "bt") }
        var layout by remember { mutableStateOf(load()) }
        val set = { l: Layout -> layout = l; save(l) }
        Box(Modifier.fillMaxSize().background(Color(0xFF0F1115))) {
            if (playing) Play(layout, mode, set) { playing = false }
            else Menu(layout, mode, { mode = it; prefs.edit().putString("mode", it).apply() }, set) { playing = true }
        }
    }

    @Composable
    private fun Menu(layout: Layout, mode: String, setMode: (String) -> Unit, setLayout: (Layout) -> Unit, start: () -> Unit) {
        var tw by remember { mutableStateOf(PhonePad.targetW.toString()) }
        var th by remember { mutableStateOf(PhonePad.targetH.toString()) }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("PhonePad", fontSize = 26.sp, color = Color.White)
            Text("Layout aktif: ${layout.name}", color = Color(0xFF9AA3B2))
            Row(Modifier.padding(top = 8.dp)) {
                ModeButton("Bluetooth (gamepad/keyboard/mouse asli)", mode == "bt") { setMode("bt") }
                ModeButton("Sentuhan via ADB (WiFi / USB tethering)", mode == "touch") { setMode("touch") }
            }
            if (mode == "bt") {
                Text(btStatus, color = Color.White, modifier = Modifier.padding(top = 12.dp))
                Row {
                    FilledTonalButton(::ensureBt) { Text("1. Mulai Bluetooth HID") }
                    FilledTonalButton({
                        startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120))
                    }, Modifier.padding(start = 8.dp)) { Text("2. Terlihat 2 menit") }
                }
                Text("Di HP B: Pengaturan Bluetooth, pasangkan dengan HP ini. Lalu ketuk perangkat di bawah (atau sambung dari HP B).", color = Color(0xFF9AA3B2), modifier = Modifier.padding(top = 8.dp))
                bonded.forEach { d -> TextButton({ bt?.connect(d) }) { Text("Sambung ke ${d.name ?: d.address}") } }
            } else {
                Text(if (PhonePad.touchReady()) "Server injeksi siap" else "Server injeksi belum siap. Sambungkan HP B di layar utama (kartu PhonePad).",
                    color = Color.White, modifier = Modifier.padding(top = 12.dp))
                Row {
                    OutlinedTextField(tw, { tw = it.filter(Char::isDigit) }, label = { Text("Lebar layar HP B (px)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(th, { th = it.filter(Char::isDigit) }, label = { Text("Tinggi (px)") }, singleLine = true, modifier = Modifier.weight(1f).padding(start = 8.dp))
                }
                tw.toIntOrNull()?.let { PhonePad.targetW = it }; th.toIntOrNull()?.let { PhonePad.targetH = it }
                prefs.edit().putInt("tw", PhonePad.targetW).putInt("th", PhonePad.targetH).apply()
            }
            Text("Preset layout", color = Color.White, modifier = Modifier.padding(top = 16.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).fillMaxWidth()) {
                Presets.all.forEach { p -> FilledTonalButton({ setLayout(p) }, Modifier.padding(end = 8.dp)) { Text(p.name) } }
            }
            Row {
                TextButton({
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("layout", layout.toJson()))
                }) { Text("Salin layout (JSON)") }
                TextButton({
                    val t = (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    Layout.fromJson(t)?.let(setLayout)
                }) { Text("Tempel layout (JSON)") }
            }
            Button(start, Modifier.padding(top = 12.dp)) { Text("Mulai") }
        }
    }

    @Composable
    private fun ModeButton(text: String, on: Boolean, click: () -> Unit) {
        if (on) Button(click, Modifier.padding(end = 8.dp)) { Text(text) } else FilledTonalButton(click, Modifier.padding(end = 8.dp)) { Text(text) }
    }

    @Composable
    private fun Play(layout: Layout, mode: String, setLayout: (Layout) -> Unit, exit: () -> Unit) {
        val els = remember { mutableStateListOf<Element>().apply { addAll(layout.elements) } }
        var edit by remember { mutableStateOf(false) }
        var sel by remember { mutableStateOf<String?>(null) }
        var dialog by remember { mutableStateOf(false) }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val ctl = remember {
                Controller(object : Out {
                    override fun report(id: Int, data: ByteArray) { if (mode == "bt") bt?.send(id, data) }
                    override fun touch(line: String) { if (mode == "touch") PhonePad.touchSink?.invoke(line) }
                }, PhonePad.targetW, PhonePad.targetH)
            }
            DisposableEffect(Unit) { onDispose { ctl.releaseAll() } }
            els.forEach { e ->
                key(e.id) {
                    El(e, ctl, edit, e.id == sel, w, h, { dx, dy ->
                        val i = els.indexOfFirst { it.id == e.id }
                        if (i >= 0) els[i] = els[i].let { it.copy(x = (it.x + dx).coerceIn(0f, 1f - it.w), y = (it.y + dy).coerceIn(0f, 1f - it.h)) }
                    }) { sel = e.id }
                }
            }
            Row(Modifier.align(Alignment.TopCenter).padding(top = 2.dp)) {
                TextButton({ ctl.releaseAll(); setLayout(Layout(layout.name, els.toList())); exit() }) { Text("✕ Keluar", fontSize = 11.sp) }
                TextButton({ ctl.releaseAll(); if (edit) setLayout(Layout(layout.name, els.toList())); edit = !edit }) { Text(if (edit) "✔ Selesai edit" else "✎ Edit", fontSize = 11.sp) }
                if (edit) {
                    TextButton({ els.add(Element(System.nanoTime().toString(), "BTN", "key:44", .4f, .4f, .10f, .18f)) }) { Text("+Tombol", fontSize = 11.sp) }
                    TextButton({ els.add(Element(System.nanoTime().toString(), "", "stick:L", .4f, .3f, .22f, .40f)) }) { Text("+Stik", fontSize = 11.sp) }
                    TextButton({ els.add(Element(System.nanoTime().toString(), "", "dpad", .4f, .3f, .18f, .30f)) }) { Text("+Dpad", fontSize = 11.sp) }
                    TextButton({ els.add(Element(System.nanoTime().toString(), "PAD", "touchpad", .5f, .1f, .4f, .8f)) }) { Text("+Touchpad", fontSize = 11.sp) }
                    sel?.let { id ->
                        fun scale(f: Float) {
                            val i = els.indexOfFirst { it.id == id }
                            if (i >= 0) {
                                val e = els[i]
                                els[i] = e.copy(w = (e.w * f).coerceIn(.04f, 1f - e.x), h = (e.h * f).coerceIn(.04f, 1f - e.y))
                            }
                        }
                        TextButton({ scale(0.9f) }) { Text("−", fontSize = 11.sp) }
                        TextButton({ scale(1.1f) }) { Text("+", fontSize = 11.sp) }
                        TextButton({ dialog = true }) { Text("Ubah", fontSize = 11.sp) }
                        TextButton({ els.removeAll { it.id == id }; sel = null }) { Text("Hapus", fontSize = 11.sp) }
                    }
                }
            }
        }
        val cur = els.firstOrNull { it.id == sel }
        if (dialog && cur != null) {
            var label by remember(cur.id) { mutableStateOf(cur.label) }
            var action by remember(cur.id) { mutableStateOf(cur.action) }
            AlertDialog(onDismissRequest = { dialog = false },
                confirmButton = {
                    TextButton({
                        val i = els.indexOfFirst { it.id == cur.id }
                        if (i >= 0 && Action.parse(action) != null) els[i] = els[i].copy(label = label, action = action.trim())
                        dialog = false
                    }) { Text("Simpan") }
                },
                title = { Text("Ubah elemen") },
                text = {
                    Column {
                        OutlinedTextField(label, { label = it }, label = { Text("Label") }, singleLine = true)
                        OutlinedTextField(action, { action = it }, label = { Text("Aksi") }, singleLine = true, isError = Action.parse(action) == null)
                        Text("pad:0 (A) | trig:L | key:26 (W, kode HID) | mouse:0 | tap:0.5,0.5 | stick:L | stick:R | stick:keys:26,4,22,7 | stick:touch:0.2,0.7,0.1 | dpad | touchpad", fontSize = 11.sp)
                    }
                })
        }
    }
}

@Composable
private fun El(e: Element, ctl: Controller, edit: Boolean, selected: Boolean, w: Int, h: Int, move: (Float, Float) -> Unit, select: () -> Unit) {
    val act = remember(e.action) { Action.parse(e.action) }
    val d = LocalDensity.current
    var lit by remember { mutableStateOf(false) }
    var knob by remember { mutableStateOf(Offset.Zero) }
    val round = act is Action.StickPad || act is Action.StickKeys || act is Action.StickTouch
    val shape: Shape = if (round) CircleShape else RoundedCornerShape(14.dp)
    val input: Modifier = if (edit) {
        Modifier.pointerInput(e.id) { detectTapGestures { select() } }
            .pointerInput(e.id + "d") { detectDragGestures(onDragStart = { select() }) { c, a -> c.consume(); move(a.x / w, a.y / h) } }
    } else when (act) {
        is Action.Pad, is Action.Trigger, is Action.Key, is Action.Mouse, is Action.Tap -> Modifier.pointerInput(e.action) {
            awaitEachGesture {
                val down = awaitFirstDown()
                lit = true; press(e.id, act, ctl, true)
                do { val ev = awaitPointerEvent() } while (ev.changes.any { it.id == down.id && it.pressed })
                lit = false; press(e.id, act, ctl, false)
            }
        }
        is Action.StickPad, is Action.StickKeys, is Action.StickTouch -> Modifier.pointerInput(e.action) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val r = min(size.width, size.height) / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                lit = true
                if (act is Action.StickTouch) ctl.touchDown(e.id, act.fx, act.fy)
                fun upd(p: Offset) {
                    val v = (p - c) / r
                    val l = v.getDistance()
                    val u = if (l > 1f) v / l else v
                    knob = u
                    stickOut(e.id, act, ctl, u.x, u.y)
                }
                upd(down.position)
                while (true) {
                    val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (ch == null || !ch.pressed) break
                    upd(ch.position)
                }
                lit = false; knob = Offset.Zero
                stickOut(e.id, act, ctl, 0f, 0f)
                if (act is Action.StickTouch) ctl.touchUp(e.id)
            }
        }
        Action.Dpad -> Modifier.pointerInput(e.action) {
            awaitEachGesture {
                val down = awaitFirstDown()
                fun upd(p: Offset) {
                    val cw = size.width / 3f; val ch = size.height / 3f
                    val up = p.y < ch
                    val right = p.x > 2 * cw
                    val down = p.y > 2 * ch
                    val left = p.x < cw
                    ctl.hat(Hid.hatOf(up, right, down, left))
                }
                lit = true; upd(down.position)
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                    if (c == null || !c.pressed) break
                    upd(c.position)
                }
                lit = false; ctl.hat(-1)
            }
        }
        Action.Touchpad -> Modifier.pointerInput(e.action) {
            awaitEachGesture {
                val down = awaitFirstDown()
                var moved = 0f; var ax = 0f; var ay = 0f
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    val dl = c.position - c.previousPosition
                    moved += dl.getDistance(); ax += dl.x * SENS; ay += dl.y * SENS
                    val ix = ax.toInt(); val iy = ay.toInt()
                    if (ix != 0 || iy != 0) { ctl.mouseMove(ix, iy); ax -= ix; ay -= iy }
                    if (!c.pressed) {
                        // ketukan singkat tanpa geser = klik kiri
                        if (moved < 12f && c.uptimeMillis - down.uptimeMillis < 250) { ctl.mouseButtons(e.id, 1); ctl.mouseButtons(e.id, 0) }
                        break
                    }
                }
            }
        }
        null -> Modifier
    }
    Box(
        Modifier.offset { IntOffset((e.x * w).roundToInt(), (e.y * h).roundToInt()) }
            .size(with(d) { (e.w * w).toDp() }, with(d) { (e.h * h).toDp() })
            .padding(3.dp)
            .background(Color(if (lit) 0x884F8CFF else 0x33FFFFFF), shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) Color.Yellow else Color(0x55FFFFFF), shape)
            .drawBehind {
                if (round) drawCircle(Color(0xAAFFFFFF), size.minDimension * 0.22f, center + Offset(knob.x, knob.y) * (size.minDimension / 2f * 0.78f))
            }
            .then(input),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (act == null) "?" else if (act is Action.Dpad && e.label.isEmpty()) "✥" else e.label, color = Color.White, fontSize = 13.sp)
    }
}

private const val SENS = 1.5f

private fun press(id: String, a: Action?, c: Controller, down: Boolean) {
    when (a) {
        is Action.Pad -> c.pad(id, a.btn, down)
        is Action.Trigger -> c.trigger(a.right, if (down) 255 else 0)
        is Action.Key -> c.keys(id, if (down) setOf(a.usage) else emptySet())
        is Action.Mouse -> c.mouseButtons(id, if (down) 1 shl a.btn else 0)
        is Action.Tap -> if (down) c.touchDown(id, a.fx, a.fy) else c.touchUp(id)
        else -> Unit
    }
}

private fun stickOut(id: String, a: Action?, c: Controller, x: Float, y: Float) {
    when (a) {
        is Action.StickPad -> c.stick(a.right, x, y)
        is Action.StickKeys -> {
            val t = 0.35f
            c.keys(id, buildSet { if (y < -t) add(a.up); if (x < -t) add(a.left); if (y > t) add(a.down); if (x > t) add(a.right) })
        }
        is Action.StickTouch -> c.touchMove(id, a.fx + x * a.fr * c.th / c.tw, a.fy + y * a.fr)
        else -> Unit
    }
}
