package app.dadsaga.application

import app.dadsaga.domain.Child
import app.dadsaga.domain.KeptStanding
import app.dadsaga.domain.Outfit
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.domain.StoredSaga
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** The Swift core's `GetTimelineUseCaseTests` (in `MomentUseCaseTests.swift`). */
class GetTimelineUseCaseTests {
    private val content = StubContentRepository(Stub.catalog)
    private val family = Child(name = "Λένα", birthDay = null)
    private val now = Instant.now()

    private fun saga(
        removed: List<Child> = emptyList(),
        events: List<ProgressEvent>,
    ) = StoredSaga(profile(listOf(family)).copy(removedChildren = removed), events, Outfit(), KeptStanding())

    @Test
    fun `Given stored events, when executing, then the timeline is built from them and the catalog`() =
        runTest {
            val quest = Stub.catalog.quests.first()
            val events = listOf(event(ProgressEvent.Kind.Quest(quest.id), family.id, now))
            val sut = DefaultGetTimelineUseCase(content, StoredWholeSaga(saga(events = events)))

            val timeline = sut.execute()

            assertEquals(listOf(quest.xp), timeline.entries.map { it.xp })
            assertEquals(listOf(family), timeline.children)
        }

    @Test
    fun `Given entries of a removed child and of a child with no row, when executing, then only the family's stay`() =
        runTest {
            val quest = Stub.catalog.quests.first()
            val removed = Child(name = "Ίρις", birthDay = null)
            val ours = event(ProgressEvent.Kind.Quest(quest.id), family.id, now)
            val deletedChilds =
                event(
                    ProgressEvent.Kind.Quest(quest.id),
                    UUID.randomUUID(),
                    now - Duration.ofSeconds(60),
                )
            val removedChilds = event(ProgressEvent.Kind.Quest(quest.id), removed.id, now)
            val stored = saga(removed = listOf(removed), events = listOf(deletedChilds, ours, removedChilds))

            val timeline = DefaultGetTimelineUseCase(content, StoredWholeSaga(stored)).execute()
            val none = DefaultGetTimelineUseCase(content, StoredWholeSaga(null)).execute()

            assertEquals(listOf(ours.id), timeline.entries.map { it.id })
            assertEquals(listOf(family), timeline.children)
            assertEquals(FamilyTimeline(emptyList(), emptyList()), none)
        }
}
