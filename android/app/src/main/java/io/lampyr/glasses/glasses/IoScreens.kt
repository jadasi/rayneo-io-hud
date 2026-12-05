package io.lampyr.glasses.glasses

/** Cuts and cleans text for the 26x7 grid. */
object IoText {
    /** ASCII 0x20-0x7E only; anything else becomes `?` (the glasses font has nothing else we trust). */
    fun clean(s: String) = s.map { if (it in ' '..'~') it else '?' }.joinToString("")

    /** Cut to [max] columns on a word boundary, no ellipsis; a first word longer than [max] is cut mid-word. */
    fun cut(s: String, max: Int): String {
        val t = clean(s).trim()
        if (t.length <= max) return t
        val space = t.lastIndexOf(' ', max)
        return if (space > 0) t.substring(0, space).trimEnd() else t.take(max)
    }

    fun right(s: String, width: Int) = s.takeLast(width).padStart(width)
}

/** The seven positions of the strip. Index 0 is Home; the six cards follow. Names obey [IoGrid.APP_NAME_MAX]. */
object IoApps {
    val NAMES: List<String> = listOf("HOME", "NOD", "CHATS", "TODOS", "CAPTION", "WEATHER", "SCRIPT").onEach { IoGrid.appName(it) }
    val SIZE get() = NAMES.size
    const val OPEN_LABEL = "OK=OPEN"

    /**
     * Home (0) is an entry point, not a card in the cycle (BYT-787): LEFT and RIGHT from Home enter the apps
     * view at the card on that side, and from a card they move to another card, wrapping around the six cards,
     * so NOD's left neighbour is SCRIPT and Home is never reached by a direction. BACK is the only way back
     * to Home.
     */
    fun step(index: Int, delta: Int): Int = when {
        delta == 0 -> index
        index == 0 -> if (delta > 0) 1 else SIZE - 1
        else -> ((index - 1 + delta) % (SIZE - 1) + (SIZE - 1)) % (SIZE - 1) + 1
    }
}

sealed interface IoHomeState {
    /** Nearest-deadline urgent item. [deadline] is e.g. "12m"; [extraUrgent] is how many more urgent items wait behind it. */
    data class Urgent(val title: String, val deadline: String, val urgent: Int, val queued: Int, val extraUrgent: Int = 0) : IoHomeState
    data object Clear : IoHomeState
    /** Phone-to-Nod failure: counts dropped, last-good time shown. */
    data class NoData(val lastOk: String, val retrySeconds: Int) : IoHomeState
}

/** One apps-view card's preview: the count line, then at most two lines. A preview is never wholly blank (A7). */
data class IoCard(val count: String, val line1: String = "", val line2: String = "")

object IoScreens {
    /** Home: rows 1-5 clock (cols 1-17) beside the meta stack (cols 19-26), row 6 the one item, row 7 its deadline and `OK=OPEN`. */
    fun home(time: String, blink: Boolean, weekday: String, date: String, state: IoHomeState): List<String> {
        val clock = IoGrid.clock(time, blink)
        val meta = when (state) {
            is IoHomeState.Urgent -> listOf(weekday, date, "", "${state.urgent} URGENT", "${state.queued} QUEUED")
            IoHomeState.Clear -> listOf(weekday, date, "", "", "")
            is IoHomeState.NoData -> listOf(weekday, date, "", "NO DATA", "at ${state.lastOk}")
        }
        val top = clock.indices.map { r -> IoGrid.pad(clock[r] + " " + IoText.right(IoText.clean(meta[r]), 8)) }
        val rows = when (state) {
            is IoHomeState.Urgent -> {
                val left = if (state.extraUrgent > 0) "${state.deadline}  +${state.extraUrgent} urgent" else "due in ${state.deadline}"
                listOf(IoText.cut(state.title, IoGrid.COLS), IoGrid.lr(left, IoApps.OPEN_LABEL))
            }
            IoHomeState.Clear -> listOf("All clear", IoGrid.lr("< APPS", "APPS >"))
            is IoHomeState.NoData -> listOf("Nod is unreachable", "retry ${state.retrySeconds}s  last ok ${state.lastOk}")
        }
        return IoGrid.frame(top + rows.map { IoGrid.pad(it) })
    }

    /** An apps-strip card at [index] 1..6. */
    fun card(index: Int, card: IoCard): List<String> {
        require(index in 1 until IoApps.SIZE) { "card index $index" }
        val left = IoApps.NAMES[IoApps.step(index, -1)]
        val right = IoApps.NAMES[IoApps.step(index, 1)]
        return IoGrid.frame(listOf(
            IoGrid.lr("${IoApps.NAMES[index]} $index/${IoApps.SIZE - 1}", IoApps.OPEN_LABEL), "",
            card.count, card.line1, card.line2, "",
            IoGrid.lr("<$left", "$right>"),
        ).map { IoGrid.pad(it) })
    }

    /** What the wearer sees the instant OK goes down, before anything is fetched (sub-400 ms feedback): the target's header row. */
    fun opening(index: Int): List<String> =
        IoGrid.frame(listOf(IoGrid.lr(IoApps.NAMES[index], OPENING)) .plus(List(IoGrid.ROWS - 1) { "" }).map { IoGrid.pad(it) })
    const val OPENING = "OPENING"

    /** CHATS line: sender in columns 1-6, message in 7-26 cut on a word boundary. */
    fun chat(sender: String, text: String) = IoText.clean(sender).take(5).padEnd(6) + IoText.cut(text, 20)
    /** TODOS line: urgency marker in column 1, text in columns 3-26. */
    fun todo(urgent: Boolean, text: String) = (if (urgent) "! " else "  ") + IoText.cut(text, 24)
    /** WEATHER rows: hour labels (2 columns + a space each) and a full-block bar under every hour it rains. */
    fun weather(hours: List<Int>, rainHours: Set<Int>): Pair<String, String> {
        require(hours.size <= 7) { "seven hours fit in 20 columns" }
        val labels = hours.joinToString(" ") { "%02d".format(it) }
        val bars = hours.joinToString(" ") { if (it in rainHours) "${IoGrid.FILL}${IoGrid.FILL}" else "  " }.trimEnd()
        return labels to bars
    }
}
