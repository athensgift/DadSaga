package app.dadsaga.application

import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.Quest
import app.dadsaga.domain.Skill
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

/**
 * The Swift core's `UndoSequencesTests`: an Undo leaves the dad's title, its gear and what the store keeps exactly as
 * if the card had never been recorded, in every order of steps home's screens allow (ADR-0055 §3). Each sequence runs
 * twice through the real use cases: as it happened, and again with the undone cards never recorded.
 */
class UndoSequencesTests {
    enum class Step {
        /** A quest or boss: its Undo takes the bar. */
        CARD,

        /** A first, in its sheet, which holds its Undo. */
        CARD_IN_SHEET,
        UNDO_BAR,
        UNDO_SHEET,
        CLOSE_SHEET,
        BAR_EXPIRES,
        CLOSE_TITLE_CARD,

        /** A deletion, from the timeline or the moment editor. */
        DELETE_OLDEST,
    }

    /**
     * What the screens hold while the steps run: whose Undo is on the bar and in the sheet, and the entries, oldest
     * first, each named by the step that recorded it.
     */
    data class Screens(
        val bar: Int? = null,
        val sheet: Int? = null,
        val entries: List<Int> = emptyList(),
        val undone: Set<Int> = emptySet(),
    ) {
        /** Whether the screens allow the step. The sheet is modal: under it, only the bar's time runs. */
        fun allows(step: Step): Boolean =
            when (step) {
                Step.CARD, Step.CARD_IN_SHEET, Step.CLOSE_TITLE_CARD -> sheet == null
                Step.UNDO_BAR -> bar != null && sheet == null
                Step.UNDO_SHEET, Step.CLOSE_SHEET -> sheet != null
                Step.BAR_EXPIRES -> bar != null
                Step.DELETE_OLDEST -> sheet == null && entries.isNotEmpty()
            }

        /** The screens after a step, or `null` when they don't allow it. */
        fun after(
            step: Step,
            index: Int,
        ): Screens? {
            if (!allows(step)) return null
            return when (step) {
                Step.CARD -> copy(bar = index, entries = entries + index)

                Step.CARD_IN_SHEET -> copy(sheet = index, entries = entries + index)

                Step.UNDO_BAR -> taking(bar).copy(bar = null)

                Step.UNDO_SHEET -> taking(sheet).copy(sheet = null)

                Step.CLOSE_SHEET -> copy(sheet = null)

                Step.BAR_EXPIRES -> copy(bar = null)

                Step.CLOSE_TITLE_CARD -> this

                // A deletion ends the bar's Undo: on the timeline home has left the screen, and the moment editor ends
                // it itself.
                Step.DELETE_OLDEST -> copy(entries = entries.drop(1), bar = null)
            }
        }

        private fun taking(entry: Int?): Screens =
            if (entry == null) this else copy(entries = entries - entry, undone = undone + entry)
    }

    data class Outcome(
        val titleID: String?,
        val keptTitleID: String?,
        val entries: Int,
    )

    /** One saga in memory, through the real use cases. */
    class Saga {
        private val content = StubContentRepository(catalog)
        private val progress = SpyProgressRepository()
        private val standing = InMemoryStanding()
        private val photos = SpyPhotoStore()

        suspend fun record(questID: String): UUID? =
            DefaultCompleteQuestUseCase(content, progress, TheDad(), photos)
                .execute(questID, UUID.randomUUID(), day, JournalInput.EMPTY)
                .eventID

        suspend fun delete(eventID: UUID) {
            DefaultDeleteEventUseCase(content, TheDad(), progress, standing, photos).execute(eventID)
        }

        /** Undoes the entry, and checks the two rules of the closed card on the way. */
        suspend fun undo(
            eventID: UUID,
            steps: List<Step>,
        ) {
            val had = stand()
            val held = DefaultUndoRecordUseCase(content, TheDad(), progress, standing, photos).execute(eventID)
            val has = stand()
            // The Undo says what he still holds.
            assertEquals(has.title, held, "$steps")
            // A card he closed never comes back for a title he still holds.
            assertTrue(had.news != null || has.news == null, "$steps")
            // And the card of a title the Undo took is no longer closed, so it comes again with the title.
            val seen = standing.kept.seenTitleID?.let(catalog::title)
            assertTrue((seen?.order ?: 0) <= (has.title?.order ?: 0), "$steps")
        }

        suspend fun closeTitleCard() {
            stand().news?.let { standing.markSeen(it.title.id) }
        }

        private suspend fun stand(): DadStanding =
            DadStanding.of(testDadsProgress(progress.fetchEvents(), catalog), catalog, standing.kept)

        suspend fun outcome(): Outcome = Outcome(stand().title?.id, standing.kept.titleID, progress.fetchEvents().size)
    }

    /**
     * Runs the steps through the real use cases.
     * @param neverRecorded the cards left out, with their Undos: the same history had he never tapped them.
     */
    private suspend fun run(
        steps: List<Step>,
        neverRecorded: Set<Int>? = null,
    ): Outcome {
        val saga = Saga()
        var screens = Screens()
        val events = mutableMapOf<Int, UUID?>()
        steps.forEachIndexed { index, step ->
            val before = screens
            screens = checkNotNull(before.after(step, index)) { "$steps" }
            when (step) {
                Step.CARD, Step.CARD_IN_SHEET -> {
                    if (neverRecorded?.contains(index) != true) {
                        events[index] = saga.record(if (step == Step.CARD) "q20" else "q40")
                    }
                }

                Step.UNDO_BAR, Step.UNDO_SHEET -> {
                    if (neverRecorded == null) {
                        val entry = checkNotNull(if (step == Step.UNDO_BAR) before.bar else before.sheet)
                        saga.undo(checkNotNull(events[entry]), steps)
                    }
                }

                Step.CLOSE_TITLE_CARD -> {
                    saga.closeTitleCard()
                }

                Step.DELETE_OLDEST -> {
                    saga.delete(checkNotNull(events[before.entries.first()]))
                }

                Step.CLOSE_SHEET, Step.BAR_EXPIRES -> {
                    Unit
                }
            }
        }
        return saga.outcome()
    }

    // About 17,000 runs through the use cases: longer than `runTest`'s default minute on a slow CI machine.
    @Test
    fun `given any steps the screens allow, when cards are undone, then the title is as if they were never recorded`() =
        runTest(timeout = 5.minutes) {
            val all = sequences(upTo = 7)
            assertTrue(all.size > 15_000)
            // Swift's step rules give exactly this many: the same machine, not only a large one.
            assertEquals(15_602, all.size)
            for (steps in all) {
                val screens =
                    steps.foldIndexed(Screens()) { index, screens, step -> checkNotNull(screens.after(step, index)) }
                if (screens.undone.isEmpty()) continue

                val happened = run(steps)
                val neverTapped = run(steps, neverRecorded = screens.undone)

                assertEquals(neverTapped, happened, "$steps")
            }
        }

    companion object {
        private val text = Stub.text
        private val day = Instant.ofEpochSecond(1_000_000)

        /** Titles close together, so a few cards of 20 or 40 XP cross several. */
        val catalog =
            ContentCatalog(
                worlds = Stub.catalog.worlds,
                quests =
                    listOf("q20" to 20, "q40" to 40).map { (id, xp) ->
                        Quest(id, "w1", text, text, Skill.CARE, xp = xp, minAgeMonths = 0)
                    },
                bosses = emptyList(),
                firsts = emptyList(),
                titles =
                    listOf(0 to 0, 1 to 20, 2 to 60, 3 to 100, 5 to 140).mapIndexed { order, (cards, xp) ->
                        DadTitle(id = "t$order", order = order, minCards = cards, minXP = xp, name = text)
                    },
            )

        /** Every sequence of up to [upTo] steps the screens allow, the empty one included. */
        fun sequences(
            upTo: Int,
            from: Screens = Screens(),
            steps: List<Step> = emptyList(),
        ): List<List<Step>> {
            if (steps.size >= upTo) return listOf(steps)
            return listOf(steps) +
                Step.entries.flatMap { step ->
                    val next = from.after(step, steps.size) ?: return@flatMap emptyList()
                    sequences(upTo, next, steps + step)
                }
        }
    }
}
