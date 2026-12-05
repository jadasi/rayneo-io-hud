package io.lampyr.glasses.glasses

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class IoGridTest {
    private fun row(c: Char = 'x') = c.toString().repeat(IoGrid.COLS)
    private fun rejects(lines: List<String>) = try { IoGrid.frame(lines); fail("accepted $lines") } catch (_: IllegalArgumentException) {}

    @Test fun acceptsExactly26x7() = assertEquals(7, IoGrid.frame(List(7) { row() }).size)
    @Test fun rejects25Cols() = rejects(List(7) { "x".repeat(25) })
    @Test fun rejects27Cols() = rejects(List(7) { "x".repeat(27) })
    @Test fun rejects26x8() = rejects(List(8) { row() })
    @Test fun rejects26x6() = rejects(List(6) { row() })
    @Test fun rejectsDisallowedChars() {
        for (bad in listOf('▀', '▒', '─', '°', '\t', '　', 'é'))
            rejects(List(6) { row() } + (row().dropLast(1) + bad))
    }
    @Test fun allowsFillAndAscii() { IoGrid.frame(List(7) { row(IoGrid.FILL) }) }

    @Test fun fillIsFullBlockWithHashFallback() {
        assertEquals('█', IoGrid.FILL)
        assertEquals('#', IoGrid.FILL_FALLBACK)
    }

    @Test fun clockIs17x5ForEveryDigitPair() {
        for (a in '0'..'9') for (b in '0'..'9') {
            val c = IoGrid.clock("$a$b:$b$a")
            assertEquals(5, c.size); assertTrue(c.all { it.length == 17 })
        }
    }
    @Test fun clockMatchesMockupFor0941() {
        // Verbatim from the BYT-778 T2 frame, columns 1-17.
        val want = listOf("███ ███   █ █   █", "█ █ █ █ █ █ █   █", "█ █ ███   ███   █", "█ █   █ █   █   █", "███ ███     █   █")
        assertEquals(want, IoGrid.clock("09:41"))
    }
    @Test fun clockColonBlinks() {
        assertEquals(IoGrid.FILL, IoGrid.clock("09:41", blink = true)[1][8])
        assertEquals(' ', IoGrid.clock("09:41", blink = false)[1][8])
    }
    @Test fun appNameCapAt7() {
        assertEquals("WEATHER", IoGrid.appName("WEATHER"))
        try { IoGrid.appName("WEATHERS"); fail() } catch (_: IllegalArgumentException) {}
    }
    @Test fun testFramesAreValidAndDistinct() {
        assertEquals(setOf("T1", "T2"), IoGrid.testFrames.keys)
        assertTrue(IoGrid.t1().all { l -> l.all { it == IoGrid.FILL } })
        assertEquals("reads 09:41 = clock ok".padEnd(26), IoGrid.t2()[6])
        assertEquals(" ".repeat(26), IoGrid.t2()[5])
    }
}
