package aa.projek.mp.max.phonepad

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhonePadTest {
    /** Menjumlahkan bit Input tiap Report ID langsung dari deskriptor, supaya ukuran laporan terbukti cocok. */
    private fun inputBytes(): Map<Int, Int> {
        val d = Hid.DESCRIPTOR
        val bits = HashMap<Int, Int>()
        var i = 0; var id = 0; var size = 0; var count = 0
        while (i < d.size) {
            val b = d[i].toInt() and 0xFF
            val n = if ((b and 3) == 3) 4 else b and 3
            var v = 0
            for (k in 0 until n) v = v or ((d[i + 1 + k].toInt() and 0xFF) shl (8 * k))
            when (b and 0xFC) {
                0x74 -> size = v      // Report Size
                0x94 -> count = v     // Report Count
                0x84 -> id = v        // Report ID
                0x80 -> bits[id] = (bits[id] ?: 0) + size * count   // Input
            }
            i += 1 + n
        }
        return bits.mapValues { it.value / 8 }
    }

    @Test fun descriptorReportSizesMatchBuilders() {
        val sizes = inputBytes()
        assertEquals(Hid.padReport(Hid.PadState()).size, sizes[Hid.ID_PAD])
        assertEquals(Hid.keyReport(emptyList()).size, sizes[Hid.ID_KEY])
        assertEquals(Hid.mouseReport(0, 0, 0).size, sizes[Hid.ID_MOUSE])
    }

    @Test fun descriptorCollectionsAreBalanced() {
        val d = Hid.DESCRIPTOR
        var open = 0; var i = 0
        while (i < d.size) {
            val b = d[i].toInt() and 0xFF
            if (b == 0xA1) open++ else if (b == 0xC0) open--
            i += 1 + (if ((b and 3) == 3) 4 else b and 3)
        }
        assertEquals(0, open)
    }

    @Test fun padReportLayout() {
        val s = Hid.PadState().apply { buttons = (1 shl Hid.A) or (1 shl Hid.START); hat = 2; rt = 255; axes[0] = Hid.axis(-1f) }
        val r = Hid.padReport(s)
        assertEquals(0x01, r[0].toInt()); assertEquals(0x08, r[1].toInt())   // bit 0 dan bit 11
        assertEquals(3, r[2].toInt())                                          // hat E = nilai 3
        assertEquals(1, r[3].toInt() and 0xFF)                                 // stik kiri penuh ke kiri
        assertEquals(255, r[8].toInt() and 0xFF)
    }

    @Test fun hatDirections() {
        assertEquals(-1, Hid.hatOf(false, false, false, false))
        assertEquals(0, Hid.hatOf(true, false, false, false))
        assertEquals(3, Hid.hatOf(false, true, true, false))
        assertEquals(6, Hid.hatOf(false, false, false, true))
        assertEquals(7, Hid.hatOf(true, false, false, true))
    }

    @Test fun keyboardModifiersAndRollover() {
        val r = Hid.keyReport(listOf(0xE1, 0x1A, 0x04))
        assertEquals(0x02, r[0].toInt())           // Left Shift
        assertEquals(0x1A, r[2].toInt()); assertEquals(0x04, r[3].toInt())
        assertEquals(6, Hid.keyReport((1..9).map { 0x04 + it }).drop(2).count { it.toInt() != 0 })
    }

    @Test fun mouseClamps() {
        val r = Hid.mouseReport(1, 500, -500)
        assertEquals(127, r[1].toInt()); assertEquals(-127, r[2].toInt())
    }

    @Test fun actionParsing() {
        assertEquals(Action.Pad(3), Action.parse("pad:3"))
        assertEquals(Action.StickKeys(26, 4, 22, 7), Action.parse("stick:keys:26,4,22,7"))
        assertEquals(Action.Tap(0.5f, 0.25f), Action.parse("tap:0.5,0.25"))
        assertEquals(Action.Dpad, Action.parse("dpad"))
        assertNull(Action.parse("pad:x")); assertNull(Action.parse("stick:keys:1,2")); assertNull(Action.parse("nonsense"))
    }

    @Test fun presetsRoundTripAndAllActionsValid() {
        for (p in Presets.all) {
            assertEquals(p, Layout.fromJson(p.toJson()))
            p.elements.forEach { assertNotNull("${p.name}/${it.id}", Action.parse(it.action)) }
            assertEquals("id unik di ${p.name}", p.elements.size, p.elements.map { it.id }.toSet().size)
            p.elements.forEach { assertTrue("${p.name}/${it.id} di luar layar", it.x >= 0 && it.y >= 0 && it.x + it.w <= 1.001f && it.y + it.h <= 1.001f) }
        }
    }

    @Test fun controllerCombinesOwnersAndTouchSlots() {
        val sent = ArrayList<String>()
        val c = Controller(object : Out {
            override fun report(id: Int, data: ByteArray) { if (id == Hid.ID_KEY) sent.add("k" + data[2]) }
            override fun touch(line: String) { sent.add(line) }
        }, 2000, 1000)
        c.keys("a", setOf(4)); c.keys("b", setOf(4)); c.keys("a", emptySet())
        assertEquals(listOf("k4", "k4", "k4"), sent)          // masih ditahan oleh "b"
        sent.clear()
        c.touchDown("x", 0.5f, 0.5f); c.touchMove("x", 1f, 0f); c.touchUp("x")
        assertEquals(listOf("d 0 1000 500", "m 0 2000 0", "u 0"), sent)
    }

    /** Bilah Keluar/Edit melayang di tengah-atas dan menelan sentuhan; tidak boleh menutupi tombol (touchpad layar penuh dikecualikan). */
    @Test fun noButtonUnderToolbar() {
        for (p in Presets.all) p.elements.filter { Action.parse(it.action) != Action.Touchpad }.forEach {
            val hit = it.x < 0.65f && it.x + it.w > 0.35f && it.y < 0.12f
            assertTrue("${p.name}/${it.id} tertutup bilah atas", !hit)
        }
    }
}
