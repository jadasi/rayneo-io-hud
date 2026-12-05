package io.lampyr.glasses.glasses

import io.lampyr.glasses.input.InputEngine
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * PROVISIONAL (BYT-781): placeholder content for Home and the apps strip, taken from the BYT-778 mockups, with the real
 * clock. Nod and the other apps replace this behind [IoHudData]; nothing here is a designed or final data source.
 */
class SampleIoHudData(private val now: () -> LocalDateTime = { LocalDateTime.now() }) : IoHudData {
    override fun time() = "%02d:%02d".format(((now().hour + 11) % 12) + 1, now().minute)
    override fun weekday() = now().dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase()
    override fun date() = "${now().dayOfMonth} ${now().month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase()}"
    override fun home(): IoHomeState = IoHomeState.Urgent("Merge PR #248?", "12m", urgent = 1, queued = 3)
    override fun card(index: Int): IoCard = when (IoApps.NAMES[index]) {
        "NOD" -> IoCard("1 URGENT   3 WAITING", "Merge PR #248?", "12m  from Reviewer")
        "CHATS" -> IoCard("4 NEW  2 CHATS", IoScreens.chat("Anna", "on my way, 10 min"), IoScreens.chat("Mum", "call me when free"))
        "TODOS" -> IoCard("3 TODAY  1 OVERDUE", IoScreens.todo(true, "Call the bank"), IoScreens.todo(false, "Ship the iO mockups"))
        "CAPTION" -> IoCard("LIVE  12s ago", "...so we ship Thursday", "and I will tell Anna.")
        "WEATHER" -> IoScreens.weather(listOf(10, 11, 12, 13, 14, 15, 16), setOf(10, 11, 12, 13)).let { (l, b) -> IoCard("4C RAIN   H 7C  L 1C", l, b) }
        else -> IoCard("Board update  12 lines", "ready at line 1", "inside, L/R seeks lines")
    }
    override fun open(index: Int): List<String>? = null
}

/**
 * Runs [IoHud] on the glasses: frames go out through [show], keys arrive through [InputEngine.ioKeys], and a ticker
 * refreshes the screen (and the colon) every [REFRESH_MS]. Started and stopped from Display Lab (provisional UI).
 */
class IoHudSession(
    private val engine: InputEngine?,
    private val show: (List<String>) -> Unit,
    data: IoHudData = SampleIoHudData(),
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default),
) {
    private val hud = IoHud(data) { frame -> synchronized(this) { show(frame) } }
    private var ticker: Job? = null

    val running get() = ticker?.isActive == true

    fun start() {
        if (running) return
        engine?.ioKeys = { key -> synchronized(this) { hud.onKey(key) } }
        synchronized(this) { hud.start() }
        ticker = scope.launch { while (isActive) { delay(REFRESH_MS); synchronized(this@IoHudSession) { hud.refresh() } } }
    }

    fun stop() {
        ticker?.cancel(); ticker = null
        engine?.ioKeys = null
    }

    companion object { const val REFRESH_MS = 1000L }
}
