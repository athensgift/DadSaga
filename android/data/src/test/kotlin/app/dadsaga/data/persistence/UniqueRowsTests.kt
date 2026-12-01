package app.dadsaga.data.persistence

import app.dadsaga.application.PickedFile
import app.dadsaga.data.sagacopy.CopyBench
import app.dadsaga.data.sagacopy.Phone
import app.dadsaga.data.sagacopy.SagaCopyPeople
import app.dadsaga.domain.CalendarDay
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.FamilyEdit
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.OutfitChoice
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.Skill
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.UUID

/**
 * The Swift core's `UniqueRowsTests`: `replaceAll`, which deletes every row and inserts the copy's in one write, often
 * with the same ids (ADR-0065 §5, ADR-0091 §6). Rows are counted through a connection of their own, so a duplicate
 * can't hide behind a read.
 */
class UniqueRowsTests {
    @TempDir
    lateinit var root: Path

    private val bench by lazy { CopyBench(root) }

    /** Reads through every repository first, as Swift's contexts hold the rows the restore replaces. */
    private suspend fun warm(phone: Phone) {
        phone.store.profiles.fetchProfile()
        phone.store.progress.fetchEvents()
        phone.store.outfit.fetchOutfit()
        phone.store.standing.fetchKept()
        phone.store.wholeSaga.readAll()
    }

    private fun Phone.rows(table: String): Int = raw(test.file) { it.long("SELECT COUNT(*) FROM $table") }.toInt()

    /** Every repository reads [saga] (photo ids aside: each restore makes new ones), its rows stored once. */
    private suspend fun expectStored(
        saga: StoredSaga,
        phone: Phone,
    ) {
        val read = checkNotNull(phone.store.wholeSaga.readAll())
        assertEquals(saga.profile, read.profile)
        assertEquals(saga.events.map { it.id }, read.events.map { it.id })
        assertEquals(
            saga.events.map { it.copy(photoIDs = emptyList()) },
            read.events.map { it.copy(photoIDs = emptyList()) },
        )
        assertEquals(saga.events.map { it.photoIDs.size }, read.events.map { it.photoIDs.size })
        assertEquals(saga.outfit, read.outfit)
        assertEquals(saga.kept, read.kept)
        assertEquals(saga.profile, phone.store.profiles.fetchProfile())
        assertEquals(read.events, phone.store.progress.fetchEvents())
        assertEquals(saga.outfit, phone.store.outfit.fetchOutfit())
        assertEquals(saga.kept, phone.store.standing.fetchKept())
        assertEquals(1, phone.rows("profile"))
        assertEquals(saga.profile.children.size + saga.profile.removedChildren.size, phone.rows("child"))
        assertEquals(saga.events.size, phone.rows("event"))
        assertEquals(saga.photoIDs.size, phone.rows("event_photo"))
        assertEquals(saga.outfit.choices.size, phone.rows("outfit"))
    }

    /** The saga [bench] fills, and its copy. */
    private suspend fun original(): Pair<StoredSaga, PickedFile> {
        val old = bench.phone("old")
        bench.fill(old)
        return checkNotNull(old.store.wholeSaga.readAll()) to bench.copy(old)
    }

    @Test
    fun `given a saga restored from a copy, when the same copy is restored again, then each row is the copy's, once`() =
        runTest {
            val (original, file) = original()
            val new = bench.phone("new")
            bench.restoreCopy(file, new)
            warm(new)

            bench.restoreCopy(file, new)

            expectStored(original, new)
        }

    @Test
    fun `given a saga sharing the copy's ids that changed since, nulls included, when restored, then the copy's`() =
        runTest {
            val (original, file) = original()
            val new = bench.phone("new")
            bench.restoreCopy(file, new)
            // The copy's title kept and seen, a note, a birth day and a slot: each later set to null, or the other way.
            val restored = checkNotNull(new.store.wholeSaga.readAll())
            val children = restored.profile.children
            val changed =
                StoredSaga(
                    profile =
                        restored.profile.copy(
                            heroClassID = "h-coach",
                            children =
                                listOf(
                                    children[0].copy(name = "Άλλο όνομα", birthDay = null),
                                    children[1].copy(birthDay = CalendarDay.of(2026, 1, 1)),
                                    Child(name = "Νέο", birthDay = null),
                                ),
                        ),
                    events =
                        restored.events.map { event ->
                            event.copy(
                                authorID = UUID.randomUUID(),
                                date = event.date.plusSeconds(1),
                                note = if (event.note == null) "νέα" else null,
                                photoIDs = emptyList(),
                            )
                        } +
                            ProgressEvent(
                                authorID = SagaCopyPeople.dadID,
                                kind = ProgressEvent.Kind.Quest("q-w2-car-seat"),
                                childID = bench.lena.id,
                                date = bench.madeAt,
                            ),
                    outfit =
                        Outfit(
                            mapOf(Skill.CARE to OutfitChoice.Hidden, Skill.PATIENCE to OutfitChoice.Item("g-x")),
                        ),
                    kept = KeptStanding(),
                )
            new.store.wholeSaga.replaceAll(changed)
            warm(new)

            bench.restoreCopy(file, new)

            expectStored(original, new)
        }

    @Test
    fun `given a restored saga, when the dad keeps playing, then every repository writes once per id`() =
        runTest {
            val (_, file) = original()
            val new = bench.phone("new")
            bench.restoreCopy(file, new)
            warm(new)
            bench.restoreCopy(file, new)

            val profile = checkNotNull(new.store.profiles.fetchProfile())
            val renamed = profile.children[0].copy(name = "Λενιώ")
            new.store.profiles.save(FamilyEdit(changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME)))))
            new.store.outfit.setChoice(OutfitChoice.Hidden, Skill.CARE)
            new.store.progress.add(
                ProgressEvent(
                    authorID = profile.id,
                    kind = ProgressEvent.Kind.Quest("q-w2-car-seat"),
                    childID = bench.lena.id,
                    date = bench.madeAt,
                ),
            )

            val saga = checkNotNull(new.store.wholeSaga.readAll())
            assertEquals("Λενιώ", saga.profile.children[0].name)
            assertEquals(SagaCopyPeople.dadID, saga.profile.id)
            assertEquals(listOf(bench.removed), saga.profile.removedChildren)
            assertEquals(OutfitChoice.Hidden, saga.outfit.choice(Skill.CARE))
            assertEquals(3, new.rows("child"))
            assertEquals(saga.outfit.choices.size, new.rows("outfit"))
            assertEquals(saga.events.size, new.rows("event"))
            assertTrue(saga.events.size > 6)
        }
}
