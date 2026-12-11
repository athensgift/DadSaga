package app.dadsaga.application

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The family, cards and music of Swift's `SagaFilmUseCaseTests`, which its photos' suite and the film's renderer
 * also film.
 */
class SagaFilmFixture {
    val anna = Child(name = "Άννα", birthDay = day(2024, 1, 15))
    val niko = Child(name = "Νίκος", birthDay = day(2024, 1, 15))
    val profiles = SpyProfileRepository()
    val progress = SpyProgressRepository()
    val choices = InMemorySagaFilmChoices()

    private val birth: LocalDate = LocalDate.of(2024, 1, 15)

    /** Άννα's birth, [months] and then [days] later, at midnight in UTC. */
    fun date(
        months: Long,
        days: Long = 0,
    ): Instant =
        birth
            .plusMonths(months)
            .plusDays(days)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()

    fun sut(
        soundtracks: List<Soundtrack> = listOf(music, lullaby),
        standing: StandingRepository = InMemoryStanding(),
        timeZone: () -> ZoneId = { ZoneOffset.UTC },
    ) = DefaultGetSagaFilmUseCase(
        contentRepository = StubContentRepository(catalog),
        profileRepository = profiles,
        progressRepository = progress,
        outfitRepository = SpyOutfitRepository(),
        standingRepository = standing,
        soundtrackRepository = { soundtracks },
        choicesRepository = choices,
        timeZone = timeZone,
    )

    fun family() = profiles.seed(profile(listOf(anna, niko)))

    suspend fun record(
        kind: ProgressEvent.Kind,
        months: Long,
        child: Child = anna,
    ) = progress.add(event(kind, child.id, date(months)))

    companion object {
        private val text = Stub.text

        val catalog =
            ContentCatalog(
                worlds =
                    listOf(
                        World("w1", 1, text, text, WorldSpan.Months(min = 0, max = 8)),
                        World("w2", 2, text, text, WorldSpan.Months(min = 9, max = 23)),
                        World("w3", 3, text, text, WorldSpan.Months(min = 24, max = 41)),
                    ),
                quests = listOf(Quest("q1", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0)),
                bosses =
                    listOf(
                        BossFight(
                            "b1",
                            "w2",
                            text,
                            text,
                            emptyList(),
                            text,
                            Skill.CARE,
                            xp = 100,
                            minAgeMonths = 9,
                        ),
                    ),
                firsts =
                    listOf(
                        FirstMoment("f-walk", order = 1, emoji = "👣", title = text, xp = 30, companionTrait = "walk"),
                    ),
                gear =
                    listOf(
                        GearItem("g-cloth", Skill.CARE, "burpCloth", text),
                        GearItem("g-hat", Skill.CARE, "hat", text),
                    ),
                titles =
                    listOf(
                        DadTitle("t0", order = 0, minCards = 0, minXP = 0, name = text),
                        DadTitle("t1", order = 1, minCards = 1, minXP = 20, gearIDs = listOf("g-cloth"), name = text),
                        DadTitle("t2", order = 2, minCards = 2, minXP = 100, gearIDs = listOf("g-hat"), name = text),
                    ),
            )

        val music = track("theme", LocalizedText(el = "Θέμα", en = "Theme"), LocalizedText(el = "Απαλό", en = "Gentle"))
        val lullaby =
            track("lullaby", LocalizedText(el = "Νανούρισμα", en = "Lullaby"), LocalizedText(el = "Αργό", en = "Slow"))

        private fun track(
            id: String,
            title: LocalizedText,
            mood: LocalizedText,
        ) = Soundtrack(id, title, mood, artist = "Dad", licence = SoundtrackLicence.ORIGINAL, audio = "$id.m4a")
    }
}
