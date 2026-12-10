package app.dadsaga

import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.application.AppLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * The links' way in through the manifest and `MainActivity` (ADR-0113 §2, §3): which URLs another app can open DadSaga
 * with, and that one it can't read leaves the app standing. What a link opens is the JVM's `RootLinkTests` and
 * `HomeLinkTests`. Run by hand on the emulator (`./gradlew :app:connectedDebugAndroidTest`); `check` compiles it.
 */
@RunWith(AndroidJUnit4::class)
class LinkIntentDeviceTests {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val child = UUID.randomUUID()
    private val links =
        listOf(AppLink.Quest("q1", child), AppLink.Moment(UUID.randomUUID(), child), AppLink.Child(child))

    private fun opens(
        url: String,
        category: String? = null,
    ): ActivityInfo? {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).setPackage(context.packageName)
        category?.let(intent::addCategory)
        return context.packageManager.resolveActivity(intent, 0)?.activityInfo
    }

    @Test
    fun givenEachLink_whenAnotherAppOpensIt_thenMainActivityTakesItAndAWebPageCant() {
        for (link in links) {
            val activity = opens(link.url)
            assertEquals(link.url, MainActivity::class.java.name, activity?.name)
            assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, activity?.launchMode)
            assertNull(link.url, opens(link.url, Intent.CATEGORY_BROWSABLE))
        }
    }

    @Test
    fun givenAnythingElse_whenAnotherAppOpensIt_thenDadSagaDoesntTakeIt() {
        listOf("dadsaga://boss/b1?child=$child", "dadsaga:quest", "https://quest/q1?child=$child").forEach {
            assertNull(it, opens(it))
        }
    }

    @Test
    fun givenANotesLink_whenItsIntentIsMade_thenItNamesMainActivityAndCarriesOnlyTheLink() {
        val intent = MainActivity.linkIntent(context, links.first().url)

        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(links.first(), AppLink.of(checkNotNull(intent.dataString)))
        assertNull(intent.extras)
    }

    /** Sent by name, past the filter, as any app can. */
    @Test
    fun givenLinksItCantRead_whenTheyOpenTheAppOrReachItOpen_thenItStands() {
        val unreadable =
            listOf(
                "",
                "dadsaga:",
                "mailto:x",
                "dadsaga://quest/%FF?child=$child",
                "dadsaga://" + "a".repeat(LONG),
            )
        for (url in unreadable) {
            ActivityScenario.launch<MainActivity>(MainActivity.linkIntent(context, url)).use { scenario ->
                unreadable.forEach { next ->
                    scenario.onActivity { it.startActivity(MainActivity.linkIntent(it, next)) }
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                assertTrue(url.take(40), scenario.state.isAtLeast(Lifecycle.State.STARTED))
            }
        }
    }

    private companion object {
        const val LONG = 100_000
    }
}
