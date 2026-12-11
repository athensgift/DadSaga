package app.dadsaga.localization

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.icu.text.DateFormat
import android.icu.text.DateIntervalFormat
import android.icu.text.ListFormatter
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import android.os.LocaleList
import java.text.FieldPosition
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

/**
 * Text a view state carries, resolved only where it is drawn (ADR-0096 §2): a view model outlives a change of
 * language, so text it had resolved would stay in the old one. Made through the generated [Strings].
 */
sealed interface LocalizedText {
    /** A string resource; each argument is a [LocalizedText] or an [Int]. */
    data class Resource(
        val id: Int,
        val args: List<Any> = emptyList(),
    ) : LocalizedText

    /** A plurals resource, [count] choosing the form; [args] are all its arguments in order, the count included. */
    data class Plural(
        val id: Int,
        val count: Int,
        val args: List<Any>,
    ) : LocalizedText

    /** Text the dad wrote, such as a child's name, shown as it is. */
    data class Verbatim(
        val text: String,
    ) : LocalizedText

    /**
     * The content's own text, in both languages (ADR-0097 §6): a hero's title, a card's text. Shown in the language the
     * strings around it are in, Greek or else English, as iOS chooses.
     */
    data class Bilingual(
        val el: String,
        val en: String,
    ) : LocalizedText {
        /** Greek when [language], the resources' first language, is Greek; English otherwise. */
        fun inLanguage(language: String): String = if (language == GREEK) el else en

        private companion object {
            const val GREEK = "el"
        }
    }

    /**
     * [parts] resolved in the same language, then joined with [separator] (ADR-0098 §6): "Νίκος · 10 μηνών". The
     * separator is a literal, as iOS writes it.
     */
    data class Joined(
        val parts: List<LocalizedText>,
        val separator: String = DOT,
    ) : LocalizedText {
        private companion object {
            const val DOT = " · "
        }
    }

    /**
     * [parts] resolved, then listed with the language's "and" (ADR-0098 §6), iOS's `.list(type: .and)`: "Care, Play,
     * Patience, and Resilience", «Φροντίδα, Παιχνίδι, Υπομονή και Αντοχή».
     */
    data class AndList(
        val parts: List<LocalizedText>,
    ) : LocalizedText

    /** A day, a month or a time, which only the language writes: no string, so no resources. */
    sealed interface CalendarText : LocalizedText

    /**
     * A day, written in the language the strings around it are in (ADR-0098 §6), iOS's `.abbreviated` date: "Mar 5,
     * 2026", «5 Μαρ 2026». A view model chooses the day, in the phone's zone; the text is made where it is drawn.
     */
    data class Day(
        val date: LocalDate,
    ) : CalendarText

    /**
     * A day and its abbreviated month, no year ("Nov 3", «3 Νοε»), in the language shown: iOS's `Strings.day`
     * (ADR-0103 §9). The date is a calendar day, so it is written as that day wherever the phone is.
     */
    data class DayMonth(
        val date: LocalDate,
    ) : CalendarText

    /**
     * A month and its year as a heading ("November 2026", «Νοέμβριος 2026»): iOS's timeline section title
     * (ADR-0105 §6). The stand-alone month ("LLLL"), not ICU's `YEAR_MONTH` skeleton: "yMMMM" gives Greek's
     * genitive («Νοεμβρίου 2026»), which reads as part of a date, not a title.
     */
    data class MonthYear(
        val month: YearMonth,
    ) : CalendarText

    /**
     * A day with its time, iOS's `Date.FormatStyle(date: .long, time: .shortened)` (ADR-0109 §10): when a copy was
     * made, in [zone], the phone's, written in the language shown.
     */
    data class DateTime(
        val instant: Instant,
        val zone: ZoneId,
    ) : CalendarText

    /**
     * A day written out, iOS's `.long` date ("March 12, 2026", «12 Μαρτίου 2026»): a first's or a boss's day on its
     * film card (ADR-0041 §3). A calendar day, chosen in the film's zone.
     */
    data class LongDay(
        val date: LocalDate,
    ) : CalendarText

    /**
     * The months from [start] to [end] in [zone], iOS's interval of wide months and years ("March 2025 – March 2026",
     * "March – November 2026", or one month once): the span on a film's opening (ADR-0041 §3).
     */
    data class MonthSpan(
        val start: Instant,
        val end: Instant,
        val zone: ZoneId,
    ) : CalendarText

    /** A weekday's own name ("Saturday", «Σάββατο»), in the language shown (ADR-0111 §8). */
    data class WeekdayName(
        val day: DayOfWeek,
    ) : CalendarText

    /**
     * A weekday and a time ("Saturday 10:00 AM", «Σάββατο 10:00 π.μ.»), the time as the language writes it, whatever
     * the phone's 24-hour switch says (ADR-0111 §8): iOS's `WeeklyReminderText.when`.
     */
    data class WeekdayTime(
        val day: DayOfWeek,
        val time: LocalTime,
    ) : CalendarText

    /**
     * A file's size, iOS's `.byteCount(style: .file)` (ADR-0109 §10): decimal units, at most one decimal, the
     * language's separator ("412 MB", «1,2 GB»).
     */
    data class FileSize(
        val bytes: Long,
    ) : LocalizedText
}

/** The languages the catalogs have (ADR-0085): English, the default resources, and Greek. */
private val appLanguages = setOf("en", "el")

/**
 * Resources in the language the app speaks on this phone: the first of the phone's languages the app has, or English
 * (ADR-0096 §2). Android picks a text by the languages it has but a plural's form by the phone's first language, so on
 * a French phone the English "%lld quests" would read "0 quest", and on a Japanese one "1 quests"; iOS uses the
 * language it shows. Resolve through these, never `Context.resources` alone.
 */
fun Context.resourcesInAppLanguage(): Resources {
    val locales = resources.configuration.locales
    if (locales[0].language in appLanguages) return resources
    val language =
        (0 until locales.size()).map(locales::get).firstOrNull { it.language in appLanguages } ?: Locale.ENGLISH
    val configuration = Configuration(resources.configuration).apply { setLocales(LocaleList(language)) }
    return createConfigurationContext(configuration).resources
}

/**
 * The one resolver, over [Context.resourcesInAppLanguage]'s resources, its arguments resolved first. A string without
 * arguments is read with `getString(id)` alone: a format with no arguments still formats, and throws on the bare `%`
 * ADR-0085 §5 writes.
 */
fun LocalizedText.resolve(resources: Resources): String =
    when (this) {
        is LocalizedText.Verbatim -> {
            text
        }

        is LocalizedText.Resource -> {
            if (args.isEmpty()) {
                resources.getString(id)
            } else {
                resources.getString(id, *resolved(args, resources))
            }
        }

        is LocalizedText.Plural -> {
            resources.getQuantityString(id, count, *resolved(args, resources))
        }

        is LocalizedText.Bilingual -> {
            inLanguage(resources.configuration.locales[0].language)
        }

        is LocalizedText.Joined -> {
            parts.joinToString(separator) { it.resolve(resources) }
        }

        is LocalizedText.AndList -> {
            ListFormatter
                .getInstance(resources.configuration.locales[0], ListFormatter.Type.AND, ListFormatter.Width.WIDE)
                .format(parts.map { it.resolve(resources) })
        }

        is LocalizedText.CalendarText -> {
            write(resources.configuration.locales[0])
        }

        is LocalizedText.FileSize -> {
            fileSize(bytes, resources.configuration.locales[0])
        }
    }

/** The days and times, as [locale] writes them. */
private fun LocalizedText.CalendarText.write(locale: Locale): String =
    when (this) {
        is LocalizedText.Day -> {
            DateTimeFormatter
                .ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(locale)
                .format(date)
        }

        is LocalizedText.LongDay -> {
            DateTimeFormatter
                .ofLocalizedDate(FormatStyle.LONG)
                .withLocale(locale)
                .format(date)
        }

        is LocalizedText.MonthSpan -> {
            // Made per call, as the day's: ICU's formatters aren't thread-safe.
            DateIntervalFormat
                .getInstance(DateFormat.YEAR_MONTH, locale)
                .apply {
                    timeZone =
                        TimeZone.getTimeZone(
                            java.util.TimeZone
                                .getTimeZone(zone)
                                .id,
                        )
                }.format(DateInterval(start.toEpochMilli(), end.toEpochMilli()), StringBuffer(), FieldPosition(0))
                .toString()
        }

        is LocalizedText.DayMonth -> {
            // Made per call: ICU's formatters aren't thread-safe, and a day is rarely written. GMT over UTC midnight,
            // so the phone's own zone never moves the day.
            DateFormat
                .getInstanceForSkeleton(DateFormat.ABBR_MONTH_DAY, locale)
                .apply { timeZone = TimeZone.GMT_ZONE }
                .format(Date(date.toEpochDay() * MILLISECONDS_PER_DAY))
        }

        is LocalizedText.DateTime -> {
            DateTimeFormatter
                .ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
                .withLocale(locale)
                .format(instant.atZone(zone))
        }

        is LocalizedText.WeekdayName -> {
            weekday(day, locale)
        }

        is LocalizedText.WeekdayTime -> {
            val written = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(time)
            "${weekday(day, locale)} $written"
        }

        is LocalizedText.MonthYear -> {
            DateTimeFormatter
                .ofPattern("LLLL y", locale)
                .format(month)
                .replaceFirstChar { it.titlecase(locale) }
        }
    }

private fun weekday(
    day: DayOfWeek,
    locale: Locale,
): String = day.getDisplayName(TextStyle.FULL_STANDALONE, locale)

private const val MILLISECONDS_PER_DAY = 86_400_000L
private const val THOUSAND = 1000.0
private const val HALF = 0.5
private val SIZE_UNITS = listOf("kB", "MB", "GB", "TB")

/** Decimal units, as iOS's file style: below a thousand bytes in bytes, then kB, MB, GB, one decimal at most. */
internal fun fileSize(
    bytes: Long,
    locale: Locale,
): String {
    if (bytes < THOUSAND) return "$bytes B"
    var value = bytes / THOUSAND
    var unit = 0
    // A value that would round to a thousand is the next unit: 999,999 bytes is "1 MB", never "1,000 kB".
    while (value >= THOUSAND - HALF && unit < SIZE_UNITS.lastIndex) {
        value /= THOUSAND
        unit += 1
    }
    val number = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = if (value < 100) 1 else 0 }
    return "${number.format(value)} ${SIZE_UNITS[unit]}"
}

private fun resolved(
    args: List<Any>,
    resources: Resources,
): Array<Any> = args.map { if (it is LocalizedText) it.resolve(resources) else it }.toTypedArray()
