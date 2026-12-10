package app.dadsaga.filmkit

/**
 * When each frame is handed to the encoder: at the film's own rate from the first, and never sooner than [MIN_GAP_NS]
 * after the last (ADR-0118 §2). The input surface stamps a frame with the clock, and the encoder spends its bit rate
 * by those stamps: frames handed over faster than the film's rate come out with too few bits. A frame more than a
 * frame late moves the schedule: the ones after it keep the film's rate from there, never a burst to catch up.
 */
internal class FramePacer(
    framesPerSecond: Int,
) {
    private val period = NANOS_PER_SECOND / framesPerSecond
    private var start = 0L
    private var last = 0L

    /** How long to wait before handing frame [number] over at [now], in nanoseconds; then it counts as handed over. */
    fun wait(
        number: Int,
        now: Long,
    ): Long {
        if (number == 0) {
            start = now
            last = now
            return 0
        }
        if (now - (start + number * period) > period) start = now - number * period
        val due = maxOf(start + number * period, last + MIN_GAP_NS)
        last = maxOf(due, now)
        return maxOf(0, due - now)
    }

    /**
     * The vsync time to draw a frame at: ahead of the clock the process's windows use, and [MIN_GAP_NS] after the
     * last, so HWUI never skips it as too close to another frame (ADR-0118 §1).
     */
    fun vsync(
        now: Long,
        previous: Long,
    ): Long = maxOf(now + VSYNC_LEAD_NS, previous + MIN_GAP_NS)

    companion object {
        const val NANOS_PER_SECOND = 1_000_000_000L
        const val MIN_GAP_NS = 5_000_000L
        const val VSYNC_LEAD_NS = 10_000_000L
    }
}

/** The film's time of frame [number], in microseconds: the frame's number, never the clock's (ADR-0118 §3). */
internal fun presentationMicros(
    number: Int,
    framesPerSecond: Int,
): Long = number * MICROS_PER_SECOND / framesPerSecond

private const val MICROS_PER_SECOND = 1_000_000L
