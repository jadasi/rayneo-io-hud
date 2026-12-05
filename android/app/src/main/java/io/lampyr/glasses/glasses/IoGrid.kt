package io.lampyr.glasses.glasses

/**
 * The RayNeo iO text-grid primitives: one fill constant, a width-checked 26x7 frame, the 3x5 clock font and
 * the two on-device glyph test frames (T1, T2). Ported from the BYT-778 mockup generator (`gen.py`).
 *
 * Character set is ASCII 0x20-0x7E plus [FILL] (U+2588) only. Half/shade blocks and box drawing are unverified on
 * the glasses font, and so is U+2588 until T1 and T2 have been seen on the device.
 */
object IoGrid {
    const val COLS = 26
    const val ROWS = 7

    /** The one block fill character. If T1 or T2 fails on the glasses, change this to [FILL_FALLBACK]; layout is unchanged. */
    const val FILL = '█'
    const val FILL_FALLBACK = '#'

    /** Navigation row 7 has to fit two app names plus their arrows in [COLS] columns. */
    const val APP_NAME_MAX = 7

    private const val GLYPH_COLS = 3
    private const val GLYPH_ROWS = 5
    private const val CLOCK_COLS = 17

    /** `#` marks a filled cell; [fill] swaps it for [FILL]. Colon is one column here and rendered two wide by [clock]. */
    private val DIGITS: Map<Char, List<String>> = mapOf(
        '0' to listOf("###", "# #", "# #", "# #", "###"),
        '1' to listOf("  #", "  #", "  #", "  #", "  #"),
        '2' to listOf("###", "  #", "###", "#  ", "###"),
        '3' to listOf("###", "  #", "###", "  #", "###"),
        '4' to listOf("# #", "# #", "###", "  #", "  #"),
        '5' to listOf("###", "#  ", "###", "  #", "###"),
        '6' to listOf("###", "#  ", "###", "# #", "###"),
        '7' to listOf("###", "  #", "  #", "  #", "  #"),
        '8' to listOf("###", "# #", "###", "# #", "###"),
        '9' to listOf("###", "# #", "###", "  #", "###"),
    )
    private val COLON = listOf(" ", "#", " ", "#", " ")

    fun isAllowed(c: Char) = c in ' '..'~' || c == FILL

    private fun fill(line: String) = line.replace('#', FILL)

    /** Pads [s] with spaces to [COLS]; refuses anything wider. */
    fun pad(s: String): String {
        require(s.length <= COLS) { "too wide (${s.length}): '$s'" }
        return s + " ".repeat(COLS - s.length)
    }

    /** Left text and right text on one row, at least one space apart. */
    fun lr(left: String, right: String): String {
        val gap = COLS - left.length - right.length
        require(gap >= 1) { "no room: '$left' / '$right'" }
        return left + " ".repeat(gap) + right
    }

    /** An app name for the navigation row. */
    fun appName(name: String): String {
        require(name.length <= APP_NAME_MAX) { "app name over $APP_NAME_MAX chars: '$name'" }
        return name
    }

    /**
     * The only way a frame leaves this object: exactly [ROWS] lines of exactly [COLS] allowed characters, else it throws.
     * The glasses never see a frame that is not 26x7.
     */
    fun frame(lines: List<String>): List<String> {
        require(lines.size == ROWS) { "frame has ${lines.size} rows, want $ROWS" }
        lines.forEachIndexed { i, line ->
            require(line.length == COLS) { "row ${i + 1} has ${line.length} cols, want $COLS: '$line'" }
            line.firstOrNull { !isAllowed(it) }?.let { bad ->
                throw IllegalArgumentException("row ${i + 1} has illegal glyph U+%04X".format(bad.code))
            }
        }
        return lines
    }

    /**
     * HH:MM in [CLOCK_COLS] columns, [GLYPH_ROWS] rows. Digits at columns 1-3, 5-7, 11-13, 15-17. The colon is two columns
     * (dot at 9, blank at 10) so it keeps a clear blank column on each side. [blink] false hides the dot.
     */
    fun clock(time: String, blink: Boolean = true): List<String> {
        val out = Array(GLYPH_ROWS) { StringBuilder() }
        time.forEachIndexed { i, ch ->
            val glyph = when {
                ch == ':' -> COLON.map { if (blink) "$it " else "  ".take(it.length + 1) }
                else -> requireNotNull(DIGITS[ch]) { "no clock glyph for '$ch'" }
            }
            for (r in 0 until GLYPH_ROWS) out[r].append(glyph[r])
            if (ch != ':' && i != time.length - 1) out.forEach { it.append(' ') }
        }
        return out.map { row ->
            check(row.length == CLOCK_COLS) { "clock row is ${row.length} cols, want $CLOCK_COLS: '$row'" }
            fill(row.toString())
        }
    }

    /** A bracketed full-block track, [COLS] wide. */
    fun bar(filled: Int, total: Int = COLS - 2): String =
        "[" + FILL.toString().repeat(filled.coerceIn(0, total)) + " ".repeat(total - filled.coerceIn(0, total)) + "]"

    /** T1: solid fill, no text on purpose (any character would be a hole). Pass = solid green rectangle, no lines or gaps. */
    fun t1(): List<String> = frame(List(ROWS) { FILL.toString().repeat(COLS) })

    /** T2: the clock at size. Row 7 states its own pass condition. */
    fun t2(): List<String> = frame(clock("09:41").map { pad(it) } + pad("") + pad("reads 09:41 = clock ok"))

    val testFrames: Map<String, () -> List<String>> = mapOf("T1" to ::t1, "T2" to ::t2)
}
