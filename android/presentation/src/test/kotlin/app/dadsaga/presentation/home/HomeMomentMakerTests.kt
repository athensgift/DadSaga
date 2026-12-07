package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.ProgressEvent
import app.dadsaga.localization.LocalizedText
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.ZoneOffset
import java.util.UUID

/** The grid and a recorded first opened from home (ADR-0104 §1, §2), iOS's `MomentsFormatter.capture`. */
class HomeMomentMakerTests {
    private val catalog =
        HomeStub.catalogWith(firsts = HomeStub.catalog.firsts + listOf(HomeStub.picture, HomeStub.retired))
    private val zone = ZoneOffset.UTC
    private val now = HomeStub.today
    private val niko = HomeStub.niko
    private val steps = HomeStub.catalog.firsts.first { it.id == "f1" }

    private suspend fun overview(
        profile: PlayerProfile = HomeStub.profile,
        events: List<ProgressEvent> = emptyList(),
    ): HomeOverview = checkNotNull(HomeStores(profile, catalog, events).overview().execute(null, null, now))

    private fun choice(capture: MomentCapture): List<String> = (capture.step as MomentStep.Choice).firsts.map { it.id }

    @Test
    fun `given a captured first and a retired one, when the grid opens, then neither is offered`() =
        runTest {
            val overview = overview(events = listOf(HomeStub.entry(ProgressEvent.Kind.First("f1"))))

            val capture = HomeMomentMaker.capture(overview)

            assertEquals(listOf("f2", HomeStub.picture.id), choice(capture))
            assertEquals(niko.id, capture.childID)
            assertEquals(LocalizedText.Verbatim(niko.name), capture.title)
        }

    @Test
    fun `given a child not born yet, when the grid opens, then only firsts before birth are offered`() =
        runTest {
            val coming = Child(name = "Μικρό", birthDay = null)
            val overview = overview(PlayerProfile(id = testDad, children = listOf(coming), heroClassID = "h-cool"))

            assertEquals(listOf(HomeStub.picture.id), choice(HomeMomentMaker.capture(overview)))
        }

    @Test
    fun `given a moment of the child shown, when edited, its page is the root, another's isn't found`() =
        runTest {
            val entry = HomeStub.entry(ProgressEvent.Kind.First("f1"))
            val overview = overview(events = listOf(entry))

            val capture = checkNotNull(HomeMomentMaker.edit(overview, entry.id, now, zone))

            assertTrue(capture.step is MomentStep.Details)
            assertNull(HomeMomentMaker.edit(overview, UUID.randomUUID(), now, zone))
        }
}
