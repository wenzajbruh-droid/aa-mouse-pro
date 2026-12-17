package aa.projek.mp.max.phonepad

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import androidx.annotation.RequiresApi

/** HP ini tampil sebagai gamepad + keyboard + mouse Bluetooth. Pemanggil harus sudah memegang izin BLUETOOTH_CONNECT (Android 12+). */
@RequiresApi(28)
@SuppressLint("MissingPermission")
class BtHid(private val ctx: Context, private val onState: (String) -> Unit) {
    private val adapter: BluetoothAdapter? = ctx.getSystemService(BluetoothManager::class.java)?.adapter
    private var proxy: BluetoothHidDevice? = null
    @Volatile var host: BluetoothDevice? = null
        private set

    private val callback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) =
            onState(if (registered) "Terdaftar sebagai gamepad + keyboard + mouse. Pasangkan dari HP lain, lalu sambung." else "Pendaftaran HID dicabut")

        override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> { host = device; onState("Tersambung ke ${device.name ?: device.address}") }
                BluetoothProfile.STATE_DISCONNECTED -> { if (host == device) host = null; onState("Terputus dari ${device.name ?: device.address}") }
            }
        }
    }

    private val listener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, p: BluetoothProfile) {
            val h = p as BluetoothHidDevice
            proxy = h
            val sdp = BluetoothHidDeviceAppSdpSettings("PhonePad", "Gamepad, keyboard, mouse", "PhonePad", BluetoothHidDevice.SUBCLASS1_COMBO, Hid.DESCRIPTOR)
            if (!h.registerApp(sdp, null, null, ctx.mainExecutor, callback)) onState("Gagal mendaftarkan HID. Aplikasi lain mungkin sedang memakai profil ini.")
        }

        override fun onServiceDisconnected(profile: Int) { proxy = null }
    }

    fun start() {
        val a = adapter
        when {
            a == null -> onState("HP ini tidak punya Bluetooth")
            !a.isEnabled -> onState("Nyalakan Bluetooth dulu")
            !a.getProfileProxy(ctx, listener, BluetoothProfile.HID_DEVICE) -> onState("HP ini tidak mendukung profil HID Device (beberapa merek memblokirnya). Pakai jalur WiFi/USB.")
        }
    }

    fun bonded(): List<BluetoothDevice> = adapter?.bondedDevices?.toList().orEmpty()

    fun connect(d: BluetoothDevice) { if (proxy?.connect(d) != true) onState("Gagal memulai sambungan ke ${d.name ?: d.address}") }

    fun send(id: Int, data: ByteArray) {
        val h = host ?: return
        proxy?.sendReport(h, id, data)
    }

    fun stop() {
        proxy?.let { it.unregisterApp(); adapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, it) }
        proxy = null; host = null
    }
}
