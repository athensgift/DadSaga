package app.dadsaga.data.reminder

import android.content.res.Resources
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.Weekday
import java.time.ZoneId
import android.icu.util.Calendar as IcuCalendar

/**
 * The one place that reads the phone's calendar (ADR-0110 §5): its time zone, and its first weekday from the system's
 * first language, never the app's, which a per-app language changes (ADR-0084 §3). Read at each use: both change while
 * the process lives.
 */
object SystemUserCalendar {
    fun current(): UserCalendar {
        val locale = Resources.getSystem().configuration.locales[0]
        return of(ZoneId.systemDefault(), IcuCalendar.getInstance(locale).firstDayOfWeek)
    }

    /** [icuFirstDayOfWeek] numbered as ICU numbers it, 1 = Sunday, the Swift core's numbers. */
    internal fun of(
        zone: ZoneId,
        icuFirstDayOfWeek: Int,
    ): UserCalendar = UserCalendar(zone, Weekday.dayOfWeek(icuFirstDayOfWeek))
}
