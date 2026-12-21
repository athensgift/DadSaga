package app.dadsaga

import android.content.res.AssetManager
import app.dadsaga.application.CaptureMomentRequest
import app.dadsaga.application.JournalInput
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.Gender
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SkinTone
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/**
 * The demo saga of `docs/demo/` (ADR-0070), saved on Android for the Play listing's screenshots
 * (`docs/play/listing/README.md`): iOS's `demo-en.dadsaga` and `demo-el.dadsaga` can't be imported here, since the two
 * copies share nothing (ADR-0090). The same family, entries, notes and photos (`docs/demo/photos/`, the debug build's
 * assets), in the language asked for. Firsts keep their days; quests and the boss are dated a few days back, as iOS's
 * are dated the day the saga was made. Its texts are literals and never ship.
 */
internal object DemoFamily {
    suspend fun save(
        container: AppContainer,
        assets: AssetManager,
        greek: Boolean,
        now: Instant,
    ) {
        val text = if (greek) GREEK else ENGLISH
        val lena = Child(name = text.lena, birthDay = day("2026-07-12"), gender = Gender.GIRL)
        val alex =
            Child(
                name = text.alex,
                birthDay = day(if (greek) "2025-07-24" else "2025-07-23"),
                gender = Gender.BOY,
                skinTone = SkinTone.MEDIUM,
            )
        val dad =
            PlayerProfile(
                id = UUID.randomUUID(),
                children = listOf(lena, alex),
                heroClassID = "h-super",
                dadAppearance = DadAppearance(),
                hasPartner = true,
            )
        container.saveProfile.execute(dad, now)

        fun photo(name: String) = assets.open(name).use { it.readBytes() }

        fun moment(
            firstID: String,
            child: Child,
            at: LocalDateTime,
            journal: JournalInput,
        ) = CaptureMomentRequest(firstID, child.id, at.atZone(ZoneId.systemDefault()).toInstant(), journal)
        container.captureMoment.execute(
            moment(
                "f-steps",
                alex,
                LocalDateTime.parse("2026-08-14T18:00"),
                JournalInput(text.steps, listOf(photo(STEPS))),
            ),
            now,
        )
        container.captureMoment.execute(
            moment(
                "f-smile",
                lena,
                LocalDateTime.parse("2026-09-07T09:30"),
                JournalInput(text.smile, listOf(photo(WALK))),
            ),
            now,
        )
        container.captureMoment.execute(
            moment("f-laugh", lena, LocalDateTime.parse("2026-10-22T19:00"), JournalInput(text.laugh)),
            now,
        )
        recordCards(container, assets, text, lena, alex, now)
    }

    private suspend fun recordCards(
        container: AppContainer,
        assets: AssetManager,
        text: Texts,
        lena: Child,
        alex: Child,
        now: Instant,
    ) {
        fun photo(name: String) = assets.open(name).use { it.readBytes() }

        container.completeQuest.execute(
            "q-w1-lullaby",
            lena.id,
            now.minus(Duration.ofDays(LULLABY_DAYS_AGO)),
            JournalInput(text.lullaby, listOf(photo(NAP))),
            now,
        )
        container.defeatBoss.execute(
            "b-w1-sleep-regression",
            lena.id,
            now.minus(Duration.ofDays(BOSS_DAYS_AGO)),
            JournalInput(text.sleep),
            now,
        )
        container.completeQuest.execute(
            "q-w2-park-scout",
            alex.id,
            now.minus(Duration.ofDays(PARK_DAYS_AGO)),
            JournalInput(text.park, listOf(photo(PARK))),
            now,
        )
    }

    private fun day(iso: String) =
        LocalDate.parse(iso).let { checkNotNull(CalendarDay.of(it.year, it.monthValue, it.dayOfMonth)) }

    private class Texts(
        val lena: String,
        val alex: String,
        val steps: String,
        val smile: String,
        val laugh: String,
        val lullaby: String,
        val sleep: String,
        val park: String,
    )

    private val ENGLISH =
        Texts(
            lena = "Lena",
            alex = "Alex",
            steps = "Three steps across the living room, straight into my arms.",
            smile = "She looked straight at me and smiled.",
            laugh = "Peekaboo, twenty times in a row.",
            lullaby = "She fell asleep by the second verse.",
            sleep = "Three rough weeks. We took turns, and it passed.",
            park = "He chose the ducks. Then the ducks again.",
        )

    private val GREEK =
        Texts(
            lena = "Λένα",
            alex = "Άλεξ",
            steps = "Τρία βήματα στο σαλόνι, κατευθείαν στην αγκαλιά μου.",
            smile = "Με κοίταξε στα μάτια και χαμογέλασε.",
            laugh = "Γέλασε με το κρυφτό, είκοσι φορές στη σειρά.",
            lullaby = "Αποκοιμήθηκε στη δεύτερη στροφή.",
            sleep = "Τρεις δύσκολες εβδομάδες. Κάναμε βάρδιες και πέρασε.",
            park = "Διάλεξε τις πάπιες. Και μετά ξανά τις πάπιες.",
        )

    private const val LULLABY_DAYS_AGO = 3L
    private const val BOSS_DAYS_AGO = 2L
    private const val PARK_DAYS_AGO = 1L
    private const val PARK = "1-park.jpg"
    private const val NAP = "2-nap.jpg"
    private const val STEPS = "3-first-steps.jpg"
    private const val WALK = "4-walk.jpg"
}
