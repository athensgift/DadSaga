package app.dadsaga.presentation.onboarding

import app.dadsaga.presentation.shared.CompanionStage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Onboarding before birth and without a partner (ADR-0053, ADR-0097 §13), named as iOS's suite "Screens before birth
 * and for each family" in `BeforeBirthPresentationTests.swift`; its other cases come with the screens they test.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BeforeBirthPresentationTests {
    @Test
    fun `given onboarding, when not born and no partner, then the profile has no day and no partner`() =
        runTest {
            val save = SpySaveProfile()
            val sut = onboarding(save)
            assertTrue(sut.loaded.hasPartner)
            val child = sut.loaded.children[0].id

            sut.setName(child, "Μπέμπης")
            sut.setBorn(child, born = false)
            sut.setHasPartner(false)
            assertFalse(sut.loaded.children[0].isBorn)
            assertEquals(CompanionStage.ON_THE_WAY, sut.loaded.children[0].companion)
            sut.continueToHero()
            sut.selectHero("h-cool")
            sut.finish()
            runCurrent()

            val saved = save.saved.single()
            assertNull(saved.children[0].birthDay)
            assertFalse(saved.hasPartner)
        }
}
