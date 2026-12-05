package io.lampyr.glasses.glasses

/** What the HUD shows. Nod and the other apps supply it; [IoHud] never fetches on its own thread. */
interface IoHudData {
    fun time(): String
    fun weekday(): String
    fun date(): String
    fun home(): IoHomeState
    /** The card for strip position [index] (1..6). */
    fun card(index: Int): IoCard
    /** Fetches the opened screen for [index], or null when this app has no opened screen yet (BYT-778 section 5 is a later task). */
    fun open(index: Int): List<String>?
}

/**
 * The Home and apps-view state machine. Pure: keys in, 26x7 frames out through [sink]. Every frame goes through
 * [IoGrid.frame] (the screens build with it), so the glasses never see anything but 26x7.
 *
 * Position 0 is Home. LEFT and RIGHT from Home enter the apps view at the card on that side; from a card they
 * cycle the six cards and wrap, and BACK is the only way back to Home (BYT-787). OK on a card draws its header
 * row at once (key-down), then fetches.
 */
class IoHud(private val data: IoHudData, private val sink: (List<String>) -> Unit) {
    var index = 0; private set
    /** True while a fetch for an opened app is outstanding. */
    var opening = false; private set
    private var blink = true
    /** The opened screen currently up, if the app has one; held so a refresh redraws it instead of the card. */
    private var opened: List<String>? = null

    /** One refresh tick: the colon flips once, then the current screen is redrawn. Host calls this on its refresh timer. */
    fun refresh() { blink = !blink; draw() }

    fun start() { index = 0; opening = false; opened = null; blink = true; draw() }

    fun onKey(key: IoKey) {
        when (key) {
            IoKey.LEFT -> move(-1)
            IoKey.RIGHT -> move(1)
            IoKey.OK -> if (index != 0 && !opening && opened == null) open()
            IoKey.BACK -> { opening = false; opened = null; index = 0; draw() }
        }
    }

    private fun move(delta: Int) { if (opening || opened != null) return; index = IoApps.step(index, delta); draw() }

    private fun open() {
        val target = index
        opening = true
        sink(IoScreens.opening(target))             // header row first, before any fetch
        val fetched = data.open(target)
        if (!opening) return                         // BACK arrived while fetching
        opening = false
        opened = fetched?.let { IoGrid.frame(it) }
        draw()
    }

    private fun draw() = sink(
        opened ?: if (index == 0) IoScreens.home(data.time(), blink, data.weekday(), data.date(), data.home())
        else IoScreens.card(index, data.card(index)),
    )
}
