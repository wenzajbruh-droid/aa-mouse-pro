package aa.projek.mp.max.horizon

/** Data yang ditampilkan launcher. Akan diisi dari engine Horizon (MIT) nanti. */
data class GameVersion(val id: String, val installed: Boolean, val sizeMb: Int)

data class Profile(val name: String, val version: String, val lastPlayed: String)

data class ModItem(val name: String, val description: String, var enabled: Boolean)

data class LauncherSettings(
    val fpsCap: Int = 144,
    val renderScale: Int = 100,
    val touchControls: TouchStyle = TouchStyle.JOYSTICK,
    val vsync: Boolean = true,
)

enum class TouchStyle(val label: String) {
    JOYSTICK("Joystick dinamis"),
    DPAD("D-pad tetap"),
    BEDROCK("Gaya Bedrock"),
    POINTER("Pointer virtual"),
}

/** Sumber data sementara: contoh statis sampai integrasi dengan Horizon selesai. */
object HorizonRepository {
    val version = GameVersion(id = "26.3", installed = true, sizeMb = 512)
    val profiles = listOf(
        Profile("Survival", "26.3", "Hari ini"),
        Profile("Creative", "26.3", "Kemarin"),
    )
    val mods = mutableListOf(
        ModItem("Zoom", "Perbesar pandangan dengan satu tombol", enabled = true),
        ModItem("FPS Counter", "Tampilkan jumlah FPS di pojok layar", enabled = false),
        ModItem("Minimap", "Peta kecil di pojok kanan atas", enabled = false),
    )
}
