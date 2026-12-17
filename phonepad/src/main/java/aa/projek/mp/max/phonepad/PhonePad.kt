package aa.projek.mp.max.phonepad

/** Titik sambung ke :app untuk jalur sentuhan (ADB). :app mengisinya, supaya modul ini tidak bergantung pada :app. */
object PhonePad {
    @Volatile var touchSink: ((String) -> Unit)? = null
    @Volatile var touchReady: () -> Boolean = { false }
    @Volatile var targetW = 2400   // piksel layar HP B (lanskap)
    @Volatile var targetH = 1080
}
