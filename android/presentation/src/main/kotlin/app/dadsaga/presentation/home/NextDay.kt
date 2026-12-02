package app.dadsaga.presentation.home

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * How long from [now] until the next day has begun in [zone], plus a second (ADR-0098 §3): the wait of home's midnight
 * read. A day that starts after a DST gap starts when its first moment exists, not at 00:00.
 */
fun untilNextDay(
    now: Instant,
    zone: ZoneId,
): Duration {
    val nextDay =
        now
            .atZone(zone)
            .toLocalDate()
            .plusDays(1)
            .atStartOfDay(zone)
            .toInstant()
    return Duration.between(now, nextDay).plusSeconds(1)
}
