package app.dadsaga.application

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.Child
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/**
 * The Swift core's `EntryDatingTests` (ADR-0147): a quest or a boss is dated by the rule of a first's: never after
 * today, and from the birth day unless its card is of a world before the birth. Refused before anything is stored.
 */
class EntryDatingTests {
    /** 12 January 1970, 13:46 UTC. */
    private val now = Instant.ofEpochSecond(1_000_000)
    private val text = Stub.text
    private val birth = day(1969, 10, 1).start(ZoneOffset.UTC)
    private val lena = Child(name = "Λένα", birthDay = day(1969, 10, 1))
    private val child = lena.id
    private val content =
        StubContentRepository(
            ContentCatalog(
                worlds =
                    listOf(
                        World("w0", 0, text, text, WorldSpan.BeforeBirth),
                        World("w1", 1, text, text, WorldSpan.Months(min = 0, max = 8)),
                    ),
                quests =
                    listOf(
                        Quest("q-before", "w0", text, text, Skill.CARE, xp = 20, minAgeMonths = 0),
                        Quest("q-after", "w1", text, text, Skill.CARE, xp = 20, minAgeMonths = 0),
                    ),
                bosses =
                    listOf(
                        BossFight("b-before", "w0", text, text, emptyList(), text, Skill.CARE, 100, 0),
                        BossFight("b-after", "w1", text, text, emptyList(), text, Skill.CARE, 100, 0),
                    ),
                firsts = emptyList(),
            ),
        )
    private val dad = TheDad(listOf(lena))
    private val repository = SpyProgressRepository()
    private val photos = SpyPhotoStore()
    private val quest = DefaultCompleteQuestUseCase(content, repository, dad, photos) { ZoneOffset.UTC }
    private val boss = DefaultDefeatBossUseCase(content, repository, dad, photos) { ZoneOffset.UTC }
    private val journal = DefaultUpdateJournalUseCase(content, dad, repository, photos) { ZoneOffset.UTC }
    private val withPhoto = JournalInput(note = "x", photos = listOf(bytes(1)))

    private suspend fun refusal(action: suspend () -> Unit): ProgressError =
        assertThrows<ProgressException> { action() }.error

    private fun assertNothingKept() {
        assertTrue(photos.stored.isEmpty())
        assertEquals(0, photos.saveCount)
    }

    @Test
    fun `given a day after today, when recording a quest or a boss, then it is refused and nothing is stored`() =
        runTest {
            val tomorrow = now + Duration.ofDays(1)

            assertEquals(
                ProgressError.DateInFuture,
                refusal { quest.execute("q-after", child, tomorrow, withPhoto, now) },
            )
            assertEquals(
                ProgressError.DateInFuture,
                refusal { boss.execute("b-after", child, tomorrow, withPhoto, now) },
            )

            assertTrue(repository.fetchEvents().isEmpty())
            assertNothingKept()
        }

    @Test
    fun `given a later hour of today, when recording a quest, then it is stored`() =
        runTest {
            quest.execute("q-after", child, now + Duration.ofHours(5), JournalInput.EMPTY, now)

            assertEquals(1, repository.fetchEvents().size)
        }

    @Test
    fun `given a day before the birth, when recording a card of after the birth, then it is refused`() =
        runTest {
            val before = birth - Duration.ofDays(1)

            assertEquals(
                ProgressError.DateBeforeBirth,
                refusal { quest.execute("q-after", child, before, withPhoto, now) },
            )
            assertEquals(
                ProgressError.DateBeforeBirth,
                refusal { boss.execute("b-after", child, before, withPhoto, now) },
            )
            quest.execute("q-after", child, birth, JournalInput.EMPTY, now)

            assertEquals(1, repository.fetchEvents().size)
            assertNothingKept()
        }

    @Test
    fun `given a card of a world before the birth, when recording it before the birth, then any day is fine`() =
        runTest {
            val long = birth - Duration.ofDays(200)

            quest.execute("q-before", child, long, JournalInput.EMPTY, now)
            boss.execute("b-before", child, long, JournalInput.EMPTY, now)

            assertEquals(listOf(long, long), repository.fetchEvents().map { it.date })
        }

    @Test
    fun `given a child not in the family, when recording on a day before any birth, then only the future is asked`() =
        runTest {
            quest.execute("q-after", UUID.randomUUID(), birth - Duration.ofDays(400), JournalInput.EMPTY, now)

            assertEquals(1, repository.fetchEvents().size)
            assertEquals(
                ProgressError.DateInFuture,
                refusal {
                    quest.execute(
                        "q-after",
                        UUID.randomUUID(),
                        now + Duration.ofDays(2),
                        JournalInput.EMPTY,
                        now,
                    )
                },
            )
        }

    private suspend fun recordedQuest(
        id: String = "q-after",
        note: String = "x",
    ): ProgressEvent {
        quest.execute(id, child, now, JournalInput(note, listOf(bytes(1))), now)
        return repository.fetchEvents().first()
    }

    @Test
    fun `given a recorded quest, when moving its date, then only the date changes`() =
        runTest {
            val event = recordedQuest()
            val earlier = event.date - Duration.ofDays(20)

            journal.execute(event.id, earlier, event.note, event.photoIDs.map { EntryPhoto.Kept(it) }, now)

            val moved = repository.fetchEvents().single()
            assertEquals(event.copy(date = earlier), moved)
        }

    @Test
    fun `given a recorded boss, when moving its date, then the date changes and the badge stays`() =
        runTest {
            val change = boss.execute("b-after", child, now, JournalInput.EMPTY, now)
            val event = repository.fetchEvents().single()

            journal.execute(event.id, event.date - Duration.ofDays(3), null, emptyList(), now)
            val again = boss.execute("b-after", child, now - Duration.ofDays(1), JournalInput.EMPTY, now)

            val moved = repository.fetchEvents().single()
            assertEquals(ProgressEvent.Kind.Boss("b-after"), moved.kind)
            assertEquals(event.id, moved.id)
            assertEquals(event.date - Duration.ofDays(3), moved.date)
            // Still counted once: the second recording stores nothing and the XP is the same.
            assertEquals(null, again.eventID)
            assertEquals(change.after.totalXP, again.after.totalXP)
        }

    @Test
    fun `given a recorded quest, when moving it past today or before birth, then it is refused and nothing written`() =
        runTest {
            val event = recordedQuest()

            val future =
                refusal {
                    journal.execute(
                        event.id,
                        now + Duration.ofDays(1),
                        "y",
                        listOf(EntryPhoto.Added(bytes(9))),
                        now,
                    )
                }
            val early =
                refusal {
                    journal.execute(
                        event.id,
                        birth - Duration.ofDays(1),
                        "y",
                        listOf(EntryPhoto.Added(bytes(9))),
                        now,
                    )
                }

            assertEquals(ProgressError.DateInFuture, future)
            assertEquals(ProgressError.DateBeforeBirth, early)
            assertEquals(event, repository.fetchEvents().single())
            assertEquals(1, photos.saveCount)
        }

    @Test
    fun `given an entry older than the birth rule, when correcting its note, then its date is not asked`() =
        runTest {
            val old = birth - Duration.ofDays(30)
            repository.add(
                ProgressEvent(
                    authorID = dad.profile.id,
                    kind = ProgressEvent.Kind.Quest("q-after"),
                    childID = child,
                    date = old,
                ),
            )
            val event = repository.fetchEvents().single()

            journal.execute(event.id, old, "corrected", emptyList(), now)
            journal.execute(event.id, old + Duration.ofDays(2), "corrected", emptyList(), now)

            assertEquals(old + Duration.ofDays(2), repository.fetchEvents().single().date)
            assertEquals(
                ProgressError.DateBeforeBirth,
                refusal { journal.execute(event.id, old - Duration.ofDays(1), "again", emptyList(), now) },
            )
        }

    @Test
    fun `given a quest of a world before the birth, when moving its date before the birth, then it is stored`() =
        runTest {
            val event = recordedQuest("q-before")
            val long = birth - Duration.ofDays(300)

            journal.execute(event.id, long, event.note, event.photoIDs.map { EntryPhoto.Kept(it) }, now)

            assertEquals(long, repository.fetchEvents().single().date)
        }
}
