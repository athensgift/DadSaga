package app.dadsaga.data.reminder

import android.app.LocaleManager
import android.content.Context
import app.dadsaga.domain.UserCalendar
import app.dadsaga.domain.Weekday
import java.time.ZoneId
import android.icu.util.Calendar as IcuCalendar

/**
 * The one place that reads the phone's calendar (ADR-0111 §5): its time zone, and its first weekday from the phone's
 * first language, never the app's, which a per-app language changes (ADR-0084 §3). `LocaleManager.systemLocales`, not
 * `Resources.getSystem()`: from API 33 the per-app language is applied to the system's resources too. Read at each use:
 * both change while the process lives.
 */
class SystemUserCalendar(
    context: Context,
) {
    private val locales = context.applicationContext.getSystemService(LocaleManager::class.java)

    fun current(): UserCalendar =
        of(ZoneId.systemDefault(), IcuCalendar.getInstance(locales.systemLocales[0]).firstDayOfWeek)

    internal companion object {
        /** [icuFirstDayOfWeek] numbered as ICU numbers it, 1 = Sunday, the Swift core's numbers. */
        fun of(
            zone: ZoneId,
            icuFirstDayOfWeek: Int,
        ): UserCalendar = UserCalendar(zone, Weekday.dayOfWeek(icuFirstDayOfWeek))
    }
}
