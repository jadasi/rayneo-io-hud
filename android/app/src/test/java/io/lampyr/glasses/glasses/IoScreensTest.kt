package io.lampyr.glasses.glasses

import io.lampyr.glasses.glasses.IoScreens.chat
import io.lampyr.glasses.glasses.IoScreens.todo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every Home and apps-view screen against the verbatim BYT-778 grids (test resource `io/byt-778-grids.txt`). */
class IoScreensTest {
    private val goldens: Map<String, List<String>> = run {
        val text = requireNotNull(javaClass.getResourceAsStream("/io/byt-778-grids.txt")) { "missing golden resource" }.bufferedReader().readText()
        text.split("\n## ").drop(1).associate { block ->
            val lines = block.lines()
            lines[0].trim() to lines.drop(1).filter { it.startsWith("|") }.map { it.substring(1, it.length - 1) }
        }
    }

    private fun golden(id: String) = requireNotNull(goldens[id]) { "no golden $id" }
    private fun home(state: IoHomeState) = IoScreens.home("09:41", true, "THU", "4 DEC", state)
    private val h1 = IoHomeState.Urgent("Merge PR #248?", "12m", urgent = 1, queued = 3)

    @Test fun goldensAreTwentyScreensAt26x7() {
        assertEquals(20, goldens.size)
        assertTrue(goldens.values.all { it.size == 7 && it.all { r -> r.length == 26 } })
    }

    @Test fun h1() = assertEquals(golden("H1"), home(h1))
    @Test fun h2() = assertEquals(golden("H2"), home(IoHomeState.Clear))
    @Test fun h3() = assertEquals(golden("H3"), home(IoHomeState.Urgent("Approve spend 4,200 GBP", "4m", urgent = 2, queued = 7, extraUrgent = 1)))
    @Test fun h4() = assertEquals(golden("H4"), home(IoHomeState.NoData("09:39", 10)))
    /** H5 is H1 with the fallback fill; the layout must not change (the one-constant promise). */
    @Test fun h5IsH1WithFallbackFill() = assertEquals(golden("H5"), home(h1).map { it.replace(IoGrid.FILL, IoGrid.FILL_FALLBACK) })

    @Test fun a1() = assertEquals(golden("A1"), IoScreens.card(1, IoCard("1 URGENT   3 WAITING", "Merge PR #248?", "12m  from Reviewer")))
    @Test fun a2() = assertEquals(golden("A2"), IoScreens.card(2, IoCard("4 NEW  2 CHATS", chat("Anna", "on my way, 10 min"), chat("Mum", "call me when free"))))
    @Test fun a3() = assertEquals(golden("A3"), IoScreens.card(3, IoCard("3 TODAY  1 OVERDUE", todo(true, "Call the bank"), todo(false, "Ship the iO mockups"))))
    @Test fun a4() = assertEquals(golden("A4"), IoScreens.card(4, IoCard("LIVE  12s ago", "...so we ship Thursday", "and I will tell Anna.")))
    @Test fun a5() {
        val (labels, bars) = IoScreens.weather(listOf(10, 11, 12, 13, 14, 15, 16), setOf(10, 11, 12, 13))
        assertEquals(golden("A5"), IoScreens.card(5, IoCard("4C RAIN   H 7C  L 1C", labels, bars)))
    }
    @Test fun a6() = assertEquals(golden("A6"), IoScreens.card(6, IoCard("Board update  12 lines", "ready at line 1", "inside, L/R seeks lines")))
    @Test fun a7() = assertEquals(golden("A7"), IoScreens.card(2, IoCard("0 NEW", "", "nothing since 08:10")))
    @Test fun a8() = assertEquals(golden("A8"), IoScreens.card(1, IoCard("NO DATA  last 09:39", "Merge PR #248?", "may have been answered")))

    @Test fun t1AndT2MatchTheirGoldens() {
        assertEquals(golden("T1"), IoGrid.t1())
        assertEquals(golden("T2"), IoGrid.t2())
    }

    @Test fun colonBlinksBetweenRefreshes() {
        assertEquals(IoGrid.FILL, home(h1)[1][8])
        assertEquals(' ', IoScreens.home("09:41", false, "THU", "4 DEC", h1)[1][8])
    }

    @Test fun cutIsOnAWordBoundaryWithNoEllipsis() {
        assertEquals("Merge the settings page and", IoText.cut("Merge the settings page and then ship it", 28))
        assertEquals("Approve spend 4,200 GBP", IoText.cut("Approve spend 4,200 GBP", 26))
        assertEquals("a".repeat(26), IoText.cut("a".repeat(40), 26))
        assertEquals("caf? ok", IoText.cut("café ok", 26))
    }

    @Test fun longHomeTitleIsCutOnAWordBoundary() {
        val frame = home(IoHomeState.Urgent("Reconsider the whole psalter hub ordering today", "3m", 1, 1))
        assertEquals("Reconsider the whole".padEnd(26), frame[5])
    }

    @Test fun everyCardRowSevenNamesBothNeighboursAndFits() {
        for (i in 1 until IoApps.SIZE) {
            val row7 = IoScreens.card(i, IoCard("0 NEW"))[6]
            assertTrue(row7.startsWith("<${IoApps.NAMES[IoApps.step(i, -1)]}"))
            assertTrue(row7.trimEnd().endsWith("${IoApps.NAMES[IoApps.step(i, 1)]}>"))
        }
    }

    @Test fun noScreenStringNamesADevice() {
        val device = Regex("(?i)\\b(pad|8bitdo|keyboard|controller|button [ab]|enter|esc|crown|nod|shake)\\b(?!\\s*(unreachable|$))")
        val all = goldens.keys.filter { it.startsWith("H") || it.startsWith("A") }
        for (id in all) for (row in golden(id)) {
            val hit = device.find(row)
            // `NOD` is an app name and `Nod is unreachable` is the failure message; neither is a device.
            if (hit != null && !hit.value.equals("nod", true)) throw AssertionError("$id names a device: '$row'")
        }
    }
}
