package app.dadsaga.data.persistence

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dadsaga.domain.ChildEdit
import app.dadsaga.domain.ChildField
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.FamilyEdit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/**
 * The store Android 1.0 wrote, migrated by the phone's own build of the bundled SQLite (ADR-0131 §4);
 * `StoreV1FixtureTests` checks every row of it on the JVM. Run by hand on the emulator before a pull request that
 * changes the schema: `./gradlew :data:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class StoreV1DeviceTests {
    private val folder =
        File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "store-v1-${UUID.randomUUID()}")

    @After
    fun tearDown() {
        folder.deleteRecursively()
    }

    @Test
    fun theStoreOf10OpensWholeAndKeepsALookChosenInIt() {
        val file = File(folder, "DadSaga.db")
        folder.mkdirs()
        checkNotNull(javaClass.classLoader?.getResourceAsStream("store/v1/DadSaga.db")).use { fixture ->
            file.outputStream().use { fixture.copyTo(it) }
        }
        runBlocking {
            val connection = StoreConnection(file)
            val saga = checkNotNull(LocalStore(connection).wholeSaga.readAll())
            val family = saga.profile.children + saga.profile.removedChildren
            assertEquals(listOf("Ελένη 🌟", "Μπέμπης", "Ίρις"), family.map { it.name })
            assertTrue(family.all { it.look == ChildLook() })
            assertEquals(DadAppearance.Glasses.ROUND_UNDER_HEROS, saga.profile.dadAppearance.glasses)
            assertEquals(4, saga.events.size)
            assertEquals(3, saga.photoIDs.size)

            val styled = family.first().copy(look = ChildLook(hair = ChildLook.Hair.BRAIDS))
            val edit = FamilyEdit(changed = listOf(ChildEdit(styled, setOf(ChildField.HAIR))))
            LocalStore(connection).profiles.save(edit)
            connection.database().close()

            val reopened = StoreConnection(file)
            assertEquals(
                styled,
                LocalStore(reopened)
                    .profiles
                    .fetchProfile()
                    ?.children
                    ?.first(),
            )
            reopened.database().close()
        }
    }
}
