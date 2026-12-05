package io.lampyr.glasses.glasses

import android.view.KeyEvent
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IoKeysTest {
    @Test fun keyboardAndPadProduceTheSameTwoEvents() {
        for (code in listOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER)) assertEquals(IoKey.OK, IoKeys.fromKeyCode(code))
        for (code in listOf(KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_DEL)) assertEquals(IoKey.BACK, IoKeys.fromKeyCode(code))
        assertEquals(IoKey.OK, IoKeys.fromLetter("y")); assertEquals(IoKey.BACK, IoKeys.fromLetter("b"))
    }
    @Test fun arrowsMoveTheStrip() {
        assertEquals(IoKey.LEFT, IoKeys.fromKeyCode(KeyEvent.KEYCODE_DPAD_LEFT)); assertEquals(IoKey.RIGHT, IoKeys.fromLetter("right"))
    }
    @Test fun nothingElseMapsNoCrownNoGesture() {
        for (letter in listOf("up", "down", "x", "a", "l", "l2", "r", "r2", "minus", "plus", "star", "heart", "crown", "nod", "shake")) assertNull(letter, IoKeys.fromLetter(letter))
        for (code in listOf(KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_VOLUME_UP)) assertNull(code.toString(), IoKeys.fromKeyCode(code))
    }
    @Test fun eventsAreOnlyOkBackAndTheTwoStripMoves() = assertEquals(setOf("OK", "BACK", "LEFT", "RIGHT"), IoKey.entries.map { it.name }.toSet())
}

class IoHudTest {
    private class Data(val opened: List<String>? = null, val onOpen: () -> Unit = {}) : IoHudData {
        override fun time() = "09:41"; override fun weekday() = "THU"; override fun date() = "4 DEC"
        override fun home() = IoHomeState.Clear
        override fun card(index: Int) = IoCard("card $index")
        override fun open(index: Int): List<String>? { onOpen(); return opened }
    }
    private val frames = mutableListOf<List<String>>()
    private fun hud(data: IoHudData = Data()) = IoHud(data) { frames += it }.also { it.start() }

    @Test fun startsOnHome() { val h = hud(); assertEquals(0, h.index); assertTrue(frames.single()[5].startsWith("All clear")) }

    @Test fun rightFromHomeEntersAppsAtNodAndLeftWrapsToScript() {
        val h = hud(); h.onKey(IoKey.RIGHT); assertEquals(1, h.index)
        h.onKey(IoKey.BACK); h.onKey(IoKey.LEFT); assertEquals(6, h.index)
        assertTrue(frames.last()[0].startsWith("SCRIPT 6/6"))
    }
    @Test fun fromACardLeftAndRightAlwaysLandOnAnotherCard() {
        val h = hud(); h.onKey(IoKey.RIGHT)                       // enter the apps view on NOD
        val seen = (1..6).map { h.onKey(IoKey.RIGHT); h.index }  // the six cards cycle back to NOD
        assertEquals(listOf(2, 3, 4, 5, 6, 1), seen)
        for (i in 1 until IoApps.SIZE) for (delta in listOf(-1, 1))
            assertTrue("step($i, $delta) left the card range", IoApps.step(i, delta) in 1 until IoApps.SIZE)
    }
    @Test fun leftFromNodIsScriptAndRightFromScriptIsNod() {
        assertEquals(6, IoApps.step(1, -1)); assertEquals(1, IoApps.step(6, 1))
        val h = hud(); h.onKey(IoKey.RIGHT); h.onKey(IoKey.LEFT)
        assertEquals(6, h.index); assertTrue(frames.last()[0].startsWith("SCRIPT 6/6"))
        h.onKey(IoKey.RIGHT); assertEquals(1, h.index)
    }
    @Test fun homeIsNeverInTheCardCycleAndBackIsTheOnlyWayHome() {
        val h = hud(); h.onKey(IoKey.LEFT)                        // enter the apps view from the other side
        assertEquals(6, h.index)
        repeat(12) { h.onKey(IoKey.LEFT); assertTrue(h.index in 1 until IoApps.SIZE) }
        h.onKey(IoKey.BACK); assertEquals(0, h.index)
        h.onKey(IoKey.BACK); assertEquals(0, h.index)             // BACK on Home stays Home
    }
    @Test fun backReturnsToHomeAndOnHomeStaysThere() {
        val h = hud(); h.onKey(IoKey.RIGHT); h.onKey(IoKey.BACK); assertEquals(0, h.index); h.onKey(IoKey.BACK); assertEquals(0, h.index)
    }
    @Test fun okOnHomeDoesNothing() { val h = hud(); val n = frames.size; h.onKey(IoKey.OK); assertEquals(n, frames.size) }

    @Test fun okDrawsTheHeaderRowBeforeFetching() {
        var framesAtFetch = -1
        val h = hud(Data(onOpen = { framesAtFetch = frames.size }))
        h.onKey(IoKey.RIGHT); val before = frames.size; h.onKey(IoKey.OK)
        assertEquals("header frame must already be out when the fetch starts", before + 1, framesAtFetch)
        assertEquals(IoScreens.opening(1), frames[framesAtFetch - 1])
        assertTrue(frames[framesAtFetch - 1][0].startsWith("NOD"))
    }
    @Test fun okWithNothingToOpenFallsBackToTheCard() {
        val h = hud(); h.onKey(IoKey.RIGHT); h.onKey(IoKey.OK)
        assertEquals(IoScreens.card(1, IoCard("card 1")), frames.last()); assertEquals(false, h.opening)
    }
    @Test fun anOpenedScreenIsHeldUntilBackAndKeepsRefreshing() {
        val opened = List(7) { IoGrid.pad("opened $it") }
        val h = hud(Data(opened = opened)); h.onKey(IoKey.RIGHT); h.onKey(IoKey.OK)
        assertEquals(opened, frames.last())
        h.onKey(IoKey.RIGHT); assertEquals(1, h.index)     // strip is locked inside an app
        h.refresh(); assertEquals(opened, frames.last())
        h.onKey(IoKey.BACK); assertEquals(0, h.index)
    }
    @Test fun refreshBlinksTheColonOncePerTick() {
        val h = hud()
        val colon = { frames.last()[1][8] }
        val first = colon(); h.refresh(); val second = colon(); h.refresh(); val third = colon()
        assertEquals(IoGrid.FILL, first); assertEquals(' ', second); assertEquals(IoGrid.FILL, third)
    }
    @Test fun keysDoNotBlinkTheColon() { val h = hud(); h.onKey(IoKey.RIGHT); h.onKey(IoKey.BACK); assertEquals(IoGrid.FILL, frames.last()[1][8]) }
    @Test fun everyFrameEmittedIs26x7() {
        val h = hud(); repeat(9) { h.onKey(IoKey.RIGHT); h.onKey(IoKey.OK); h.refresh() }
        assertTrue(frames.all { it.size == 7 && it.all { r -> r.length == 26 } })
    }
    @Test fun sampleDataBuildsEveryScreen() {
        val data = SampleIoHudData(); val out = mutableListOf<List<String>>()
        val h = IoHud(data) { out += it }; h.start(); repeat(7) { h.onKey(IoKey.RIGHT) }
        assertEquals(8, out.size); assertTrue(out.all { it.size == 7 && it.all { r -> r.length == 26 } })
    }
    @Test fun sampleClockReadsTwelveHourTime() {
        fun at(hour: Int, minute: Int) = SampleIoHudData { LocalDateTime.of(2026, 12, 5, hour, minute) }.time()
        assertEquals("09:41", at(9, 41)); assertEquals("02:30", at(14, 30))
        assertEquals("12:05", at(0, 5))      // midnight hour is 12
        assertEquals("12:00", at(12, 0))     // noon
        assertEquals("11:59", at(23, 59))
    }
}
