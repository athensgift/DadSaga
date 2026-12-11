package app.dadsaga

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.resolve
import app.dadsaga.localization.resourcesInAppLanguage
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TimeZone

/**
 * Every name in `names.json` read back through its generated `Strings` member and the app's merged resources, and
 * compared with its catalog value as Swift formats it (ADR-0085 Deferred, ADR-0096 §10). Run by hand on the emulator;
 * `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class StringsReadBackTests {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val assets = instrumentation.context.assets

    private fun json(name: String): JsonElement =
        Json.parseToJsonElement(assets.open(name).bufferedReader().use { it.readText() })

    /** One name, with its key and its catalog's localizations of it. */
    private class Named(
        val name: String,
        val key: String,
        val localizations: JsonObject,
    )

    private val named: List<Named> by lazy {
        val catalogs = mutableMapOf<String, JsonObject>()
        json("names.json").jsonArray.map { element ->
            val entry = element.jsonObject
            val catalog = entry.getValue("catalog").jsonPrimitive.content
            val key = entry.getValue("key").jsonPrimitive.content
            val strings =
                catalogs.getOrPut(
                    catalog,
                ) { json("$catalog.xcstrings").jsonObject.getValue("strings").jsonObject }
            Named(
                name = entry.getValue("name").jsonPrimitive.content,
                key = key,
                localizations =
                    strings
                        .getValue(key)
                        .jsonObject
                        .getValue("localizations")
                        .jsonObject,
            )
        }
    }

    /** The app's resources on a phone whose languages are [languages], in order. */

    private fun resources(languages: String): Resources {
        val target = instrumentation.targetContext
        val configuration =
            Configuration(target.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(languages)) }
        return target.createConfigurationContext(configuration).resourcesInAppLanguage()
    }

    @Test
    fun givenEveryName_whenReadBackInEnglish_thenEachIsTheCatalogs() = readBack("en", "en")

    @Test
    fun givenEveryName_whenReadBackInGreek_thenEachIsTheCatalogs() = readBack("el", "el")

    @Test
    fun givenEveryName_whenReadBackInALanguageTheAppHasNot_thenEachIsTheEnglish() = readBack("fr", "en")

    @Test
    fun givenEveryName_whenReadBackOnAPhoneWhoseLanguageHasOnePluralForm_thenEachIsTheEnglish() = readBack("ja", "en")

    @Test
    fun givenEveryName_whenReadBackOnAPhoneWithGreekSecond_thenEachIsTheGreek() = readBack("fr,el", "el")

    @Test
    fun givenPhonesLanguages_whenResolved_thenTheFirstTheAppHasWithItsRegion() {
        assertEquals("Try again", Strings.tryAgain.resolve(resources("de,en-GB,el")))
        assertEquals("Δοκίμασε ξανά", Strings.tryAgain.resolve(resources("el-CY")))
        assertEquals("GB", resources("de,en-GB,el").configuration.locales[0].country)
    }

    @Test
    fun givenATextInsideAnArgument_whenResolved_thenItIsResolvedInTheSameLanguage() {
        val nested = Strings.bringBackNamed(Strings.tryAgain)

        assertEquals("Bring back Try again", nested.resolve(resources("en")))
        assertEquals(
            Strings.bringBackNamed(LocalizedText.Verbatim("Δοκίμασε ξανά")).resolve(resources("el")),
            nested.resolve(resources("el")),
        )
    }

    @Test
    fun givenTheContentsOwnText_whenResolved_thenItFollowsTheLanguageTheStringsAreIn() {
        val title = LocalizedText.Bilingual(el = "Σούπερ Μπαμπάς", en = "Super Dad")
        val named = Strings.bringBackNamed(title)

        for (languages in listOf("el", "fr,el")) {
            assertEquals(languages, "Σούπερ Μπαμπάς", title.resolve(resources(languages)))
            assertEquals(
                languages,
                Strings.bringBackNamed(LocalizedText.Verbatim("Σούπερ Μπαμπάς")).resolve(resources(languages)),
                named.resolve(resources(languages)),
            )
        }
        for (languages in listOf("en", "fr", "ja")) {
            assertEquals(languages, "Super Dad", title.resolve(resources(languages)))
            assertEquals(languages, "Bring back Super Dad", named.resolve(resources(languages)))
        }
    }

    @Test
    fun givenJoinedParts_whenResolved_thenEachIsInTheLanguageShownAndTheSeparatorAsGiven() {
        val name = LocalizedText.Verbatim("Νίκος")
        val title = LocalizedText.Bilingual(el = "Σίγουρα χέρια", en = "Steady hands")

        for (languages in listOf("en", "fr")) {
            assertEquals(
                languages,
                "Νίκος · 10 months old",
                joined(name, Strings.monthsOld(10)).resolve(resources(languages)),
            )
            assertEquals(
                languages,
                "Level 4, Steady hands",
                joined(Strings.level(4), title, ", ").resolve(resources(languages)),
            )
        }
        for (languages in listOf("el", "fr,el")) {
            assertEquals(
                languages,
                "Νίκος · 10 μηνών",
                joined(name, Strings.monthsOld(10)).resolve(resources(languages)),
            )
            assertEquals(
                languages,
                "Επίπεδο 4, Σίγουρα χέρια",
                joined(Strings.level(4), title, ", ").resolve(resources(languages)),
            )
        }
    }

    @Test
    fun givenFourSkills_whenListed_thenWithTheLanguagesAnd() {
        val skills =
            LocalizedText.AndList(
                listOf(
                    Strings.care,
                    Strings.play,
                    Strings.patience,
                    LocalizedText.Bilingual(el = "Αντοχή", en = "Resilience"),
                ),
            )
        val spoken = LocalizedText.Joined(listOf(Strings.yourSkills, skills), ", ")

        for (languages in listOf("en", "fr")) {
            assertEquals(languages, "Care, Play, Patience, and Resilience", skills.resolve(resources(languages)))
            assertEquals(
                languages,
                "Your skills, Care, Play, Patience, and Resilience",
                spoken.resolve(resources(languages)),
            )
        }
        for (languages in listOf("el", "fr,el")) {
            assertEquals(languages, "Φροντίδα, Παιχνίδι, Υπομονή και Αντοχή", skills.resolve(resources(languages)))
        }
    }

    @Test
    fun givenADay_whenResolved_thenItIsWrittenInTheLanguageShown() {
        val day = LocalizedText.Day(LocalDate.of(2026, 3, 5))
        val subtitle = LocalizedText.Joined(listOf(day, LocalizedText.Verbatim("στο σαλόνι")))

        for (languages in listOf("en", "fr")) {
            assertEquals(languages, "Mar 5, 2026", day.resolve(resources(languages)))
            assertEquals(languages, "Mar 5, 2026 · στο σαλόνι", subtitle.resolve(resources(languages)))
        }
        for (languages in listOf("el", "fr,el")) {
            assertEquals(languages, "5 Μαρ 2026", day.resolve(resources(languages)))
        }
    }

    /** A first's or a boss's day on its film card (ADR-0041 §3): iOS's `.long` date, in the language shown. */
    @Test
    fun givenAFilmCardsDay_whenResolved_thenItIsWrittenOutInTheLanguageShown() {
        val day = LocalizedText.LongDay(LocalDate.of(2026, 3, 12))

        assertEquals("March 12, 2026", day.resolve(resources("en")))
        assertEquals("12 Μαρτίου 2026", day.resolve(resources("el")))
    }

    /** The opening's span (ADR-0041 §3): one month, months of one year, or of two; in the film's zone, not UTC. */
    @Test
    fun givenTheOpeningsSpan_whenResolved_thenItsMonthsInTheLanguageShownAndTheFilmsZone() {
        val athens = ZoneId.of("Europe/Athens")
        // 23:30 UTC on the last of February is already March in Athens, by its name or by its offset.
        val edge = Instant.parse("2026-02-28T23:30:00Z")
        val november = Instant.parse("2026-11-20T10:00:00Z")
        val lastYear = Instant.parse("2025-03-10T10:00:00Z")

        val english = { start: Instant, end: Instant, zone: ZoneId ->
            spaced(LocalizedText.MonthSpan(start, end, zone).resolve(resources("en")))
        }
        assertEquals("March 2026", english(edge, edge, athens))
        assertEquals("March 2026", english(edge, edge, ZoneOffset.ofHours(2)))
        assertEquals("February 2026", english(edge, edge, ZoneOffset.UTC))
        assertEquals("March – November 2026", english(edge, november, athens))
        assertEquals("March 2025 – March 2026", english(lastYear, edge, athens))

        val greek = spaced(LocalizedText.MonthSpan(lastYear, november, athens).resolve(resources("el")))
        assertTrue(greek, greek.startsWith("Μάρτιος 2025") && greek.endsWith("Νοέμβριος 2026"))
    }

    /** ICU's thin and no-break spaces around the dash, as plain ones: the test reads words, not typesetting. */
    private fun spaced(text: String): String = text.replace('\u2009', ' ').replace('\u202F', ' ').replace('\u00A0', ' ')

    /** A copy's day and time (ADR-0109 §10): long date, short time, in the language shown and the zone given. */
    @Test
    fun givenADayWithItsTime_whenResolved_thenTheLongDateAndTheTimeInTheLanguageShown() {
        val made = LocalizedText.DateTime(Instant.parse("2027-03-12T08:15:00Z"), ZoneId.of("Europe/Athens"))

        val english = made.resolve(resources("en"))
        assertTrue(english, english.contains("March 12, 2027") && english.contains("10:15"))
        val greek = made.resolve(resources("el"))
        assertTrue(greek, greek.contains("12 Μαρτίου 2027") && greek.contains("10:15"))
    }

    /** The reminder's day and time (ADR-0111 §8): the day's own name, the time as the language writes it. */
    @Test
    fun givenAWeekdayAndATime_whenResolved_thenTheyAreWrittenInTheLanguageShown() {
        val day = LocalizedText.WeekdayName(DayOfWeek.SATURDAY)
        val whole = LocalizedText.WeekdayTime(DayOfWeek.SATURDAY, LocalTime.of(10, 0))

        assertEquals("Saturday", day.resolve(resources("en")))
        assertEquals("Σάββατο", day.resolve(resources("el")))
        val english = whole.resolve(resources("en"))
        assertTrue(english, english.startsWith("Saturday 10:00") && english.endsWith("AM"))
        val greek = whole.resolve(resources("el"))
        assertTrue(greek, greek.startsWith("Σάββατο 10:00"))
        val offer = Strings.reminderExplainer(whole).resolve(resources("en"))
        assertTrue(offer, offer.startsWith("Once a week ($english), this week's quest."))
    }

    /** A copy's size (ADR-0109 §10): decimal units, the language's separator. */
    @Test
    fun givenASize_whenResolved_thenDecimalUnitsWithTheLanguagesSeparator() {
        val size = LocalizedText.FileSize(1_240_000_000)

        assertEquals("1.2 GB", size.resolve(resources("en")))
        assertEquals("1,2 GB", size.resolve(resources("el")))
    }

    @Test
    fun givenADayAndMonth_whenResolved_thenNoYearInTheLanguageShown() {
        val november = LocalizedText.DayMonth(LocalDate.of(2026, 11, 3))
        val march = LocalizedText.DayMonth(LocalDate.of(2026, 3, 5))
        for (languages in listOf("en", "fr")) {
            assertEquals(languages, "Nov 3", november.resolve(resources(languages)))
            assertEquals(languages, "Mar 5", march.resolve(resources(languages)))
            assertEquals(
                languages,
                "Last time (Nov 3) you wrote:",
                Strings.lastTimeYouWrote(november).resolve(resources(languages)),
            )
        }
        for (languages in listOf("el", "fr,el")) {
            assertEquals(languages, "3 Νοε", november.resolve(resources(languages)))
            assertEquals(languages, "5 Μαρ", march.resolve(resources(languages)))
            assertEquals(
                languages,
                "Την προηγούμενη φορά (3 Νοε) έγραψες:",
                Strings.lastTimeYouWrote(november).resolve(resources(languages)),
            )
        }
        // A calendar day, not an instant: a phone a day ahead of UTC still reads the day as written.
        val zone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))
            assertEquals("Dec 31", LocalizedText.DayMonth(LocalDate.of(2025, 12, 31)).resolve(resources("en")))
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun givenAMonth_whenResolved_thenItsStandAloneNameAndYear() {
        val november = LocalizedText.MonthYear(YearMonth.of(2026, 11))
        for (languages in listOf("en", "fr")) {
            assertEquals(languages, "November 2026", november.resolve(resources(languages)))
        }
        for (languages in listOf("el", "fr,el")) {
            assertEquals(languages, "Νοέμβριος 2026", november.resolve(resources(languages)))
        }
    }

    private fun joined(
        first: LocalizedText,
        second: LocalizedText,
        separator: String = " · ",
    ) = LocalizedText.Joined(listOf(first, second), separator)

    private fun readBack(
        language: String,
        catalogLanguage: String,
    ) {
        val resources = resources(language)
        val mismatches =
            named.flatMap { named ->
                val localization = named.localizations.getValue(catalogLanguage).jsonObject
                val signature = signature(named.key)
                val plural = localization["variations"]?.jsonObject?.getValue("plural")?.jsonObject
                val counts = if (plural == null) listOf(null) else PLURAL_COUNTS
                counts.mapNotNull { count ->
                    val value =
                        if (plural == null) {
                            unit(localization)
                        } else {
                            unit(plural.getValue(if (count == 1) "one" else "other").jsonObject)
                        }
                    val expected = swiftFormatted(value, count)
                    val actual = accessor(named.name, signature, count).resolve(resources)
                    "${named.name} ($language${count?.let { ", $it" }.orEmpty()}): \"$actual\", not \"$expected\""
                        .takeIf { actual != expected }
                }
            }
        assertEquals(emptyList<String>(), mismatches)
    }

    private fun unit(localization: JsonObject): String =
        localization
            .getValue("stringUnit")
            .jsonObject
            .getValue("value")
            .jsonPrimitive.content

    /** The generated member for [name], called with the fixed arguments, through Java's reflection. */
    private fun accessor(
        name: String,
        signature: List<Char>,
        count: Int?,
    ): LocalizedText {
        val parts = name.split('_').filter { it.isNotEmpty() }
        val camel = parts.first() + parts.drop(1).joinToString("") { it.capitalized() }
        val methods = Strings::class.java.methods
        return if (signature.isEmpty()) {
            val getters = setOf("get${camel.capitalized()}", camel)
            methods.first { it.parameterCount == 0 && it.name in getters }.invoke(Strings) as LocalizedText
        } else {
            val arguments =
                signature.mapIndexed { index, type ->
                    when {
                        type == TEXT -> LocalizedText.Verbatim(text(index + 1))
                        count != null -> count
                        else -> number(index + 1)
                    }
                }
            methods.first { it.name == camel }.invoke(Strings, *arguments.toTypedArray()) as LocalizedText
        }
    }

    /** [value] as Swift's `String(format:)` writes it with the fixed arguments: `%%` is `%`. */
    private fun swiftFormatted(
        value: String,
        count: Int?,
    ): String {
        var sequential = 0
        return specifier.replace(value) { match ->
            if (match.value == "%%") {
                "%"
            } else {
                val position = match.groupValues[1].toIntOrNull() ?: ++sequential
                when {
                    match.groupValues[2] == "@" -> text(position)
                    count != null -> count.toString()
                    else -> number(position).toString()
                }
            }
        }
    }

    /** The key's arguments by position: [TEXT] or [NUMBER]. */
    private fun signature(key: String): List<Char> {
        var sequential = 0
        val positioned =
            specifier
                .findAll(key)
                .filter { it.value != "%%" }
                .associate { match ->
                    val position = match.groupValues[1].toIntOrNull() ?: ++sequential
                    position to if (match.groupValues[2] == "@") TEXT else NUMBER
                }
        return (1..(positioned.keys.maxOrNull() ?: 0)).map { positioned.getValue(it) }
    }

    private fun String.capitalized() = replaceFirstChar { it.uppercaseChar() }

    private fun text(position: Int) = "Νίκος$position"

    private fun number(position: Int) = 40 + position

    private companion object {
        const val TEXT = 'T'
        const val NUMBER = 'N'

        /** Zero, one and many: el and en take `one` for 1 alone (CLDR). */
        val PLURAL_COUNTS = listOf(0, 1, 2, 5)
        val specifier = Regex("""%(?:(\d+)\$)?(@|lld)|%%""")
    }
}
