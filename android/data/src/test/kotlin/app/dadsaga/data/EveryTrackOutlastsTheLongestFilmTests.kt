package app.dadsaga.data

import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.SagaCast
import app.dadsaga.domain.SagaPeriod
import app.dadsaga.domain.SagaScene
import app.dadsaga.domain.SagaStoryboard
import app.dadsaga.domain.TimelineEntry
import app.dadsaga.domain.WorldSpan
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.io.path.readBytes

/**
 * No film is longer than its music (ADR-0052 §2), on Kotlin's own storyboard and the files the app bundles
 * (ADR-0121 §4): the Swift core's `everyTrackOutlastsTheLongestFilm`, with each track's length read from its boxes
 * ([Mp4Duration]).
 */
class EveryTrackOutlastsTheLongestFilmTests {
    @Test
    fun `given the bundled content and music, when making the longest film it allows, then every track outlasts it`() =
        runTest {
            val film = longestFilm(BundledContentLoader.load())
            val soundtracks = SagaMusicFolder.repository().fetchSoundtracks()

            assertEquals(5, soundtracks.size)
            for (track in soundtracks) {
                val file = SagaMusicFolder.file(track.audio).readBytes()
                val seconds = Mp4Duration.seconds(file)

                assertEquals(1, Mp4Duration.soundTracks(file), "${track.id} has one sound track")
                assertTrue(
                    seconds != null && seconds >= film.seconds,
                    "${track.id} lasts $seconds s, a film ${film.seconds} s",
                )
            }
        }

    /**
     * The longest film the bundled content allows (ADR-0036 §2, ADR-0052): every first, each with all its photos,
     * spread across the worlds so each can have its chapter card, under far more quests and bosses than fit. The
     * film's own rules then drop everything but the firsts and shorten those, so it is as long as the content can make
     * it. It holds no count of firsts.
     */
    private fun longestFilm(catalog: ContentCatalog): SagaStoryboard {
        val birth = checkNotNull(CalendarDay.of(2020, 1, 15))
        val child = Child(name = "Test", birthDay = birth)
        val heroClassID = catalog.heroClasses.first().id
        val hero = PlayerProfile(id = UUID.randomUUID(), children = listOf(child), heroClassID = heroClassID)
        val worlds = catalog.worlds
        val spans = worlds.associate { it.id to it.span }
        val photos = (1..ProgressEvent.PHOTO_LIMIT).map { "p$it" }

        // A moment in the world: from its first month, or a month before the birth for the world before birth, so
        // that world gets its chapter too (ADR-0053 §2).
        fun inWorld(
            worldID: String,
            minute: Int,
        ): Instant {
            val start =
                when (val span = checkNotNull(spans[worldID]) { "$worldID is a world" }) {
                    WorldSpan.BeforeBirth -> birth.addingDays(-BEFORE_BIRTH_DAYS)
                    is WorldSpan.Months -> checkNotNull(child.day(span.min))
                }
            return start.start(ZoneOffset.UTC).plusSeconds(SECONDS_IN_MINUTE * minute)
        }

        fun event(
            kind: ProgressEvent.Kind,
            worldID: String,
            minute: Int,
        ) = ProgressEvent(
            authorID = hero.id,
            kind = kind,
            childID = child.id,
            date = inWorld(worldID, minute),
            photoIDs = photos,
        )
        val firsts =
            catalog.firsts.mapIndexed { index, first ->
                event(ProgressEvent.Kind.First(first.id), worlds[index % worlds.size].id, index)
            }
        val quests =
            catalog.quests.mapIndexed { index, quest ->
                event(ProgressEvent.Kind.Quest(quest.id), quest.worldID, index)
            }
        val bosses =
            catalog.bosses.mapIndexed { index, boss -> event(ProgressEvent.Kind.Boss(boss.id), boss.worldID, index) }
        val lastMonths = worlds.maxOf { (it.span as? WorldSpan.Months)?.min ?: 0 }
        val film =
            checkNotNull(
                SagaStoryboard.make(
                    events = firsts + quests + bosses,
                    cast = SagaCast(hero = hero, child = child),
                    period = SagaPeriod.Everything,
                    catalog = catalog,
                    now = birth.addingMonths(lastMonths + MONTHS_AFTER).start(ZoneOffset.UTC),
                    zone = ZoneOffset.UTC,
                ),
            )

        val keptFirsts =
            film.scenes.count { ((it.kind as? SagaScene.Kind.Entry)?.entry?.kind) is TimelineEntry.Kind.First }
        assertEquals(catalog.firsts.size, keptFirsts, "a film keeps every first")
        val chapters = film.scenes.count { it.kind is SagaScene.Kind.Chapter }
        assertEquals(worlds.size, chapters, "every world has its chapter card, or the worst case is undercounted")
        return film
    }

    private companion object {
        const val BEFORE_BIRTH_DAYS = 30
        const val SECONDS_IN_MINUTE = 60L
        const val MONTHS_AFTER = 12
    }
}
