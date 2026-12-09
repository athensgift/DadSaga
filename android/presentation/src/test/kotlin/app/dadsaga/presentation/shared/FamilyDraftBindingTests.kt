package app.dadsaga.presentation.shared

import app.dadsaga.application.day
import app.dadsaga.application.testDad
import app.dadsaga.domain.Child
import app.dadsaga.domain.Gender
import app.dadsaga.domain.PlayerProfile
import app.dadsaga.domain.SkinTone
import app.dadsaga.presentation.onboarding.loaded
import app.dadsaga.presentation.onboarding.onboarding
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * A child's card reads and writes its child by id (ADR-0097 §4): the last card still draws while it leaves, after its
 * child is removed, and must not reach a child that is gone. Named as iOS's suite "A child card's binding" in
 * `FamilyDraftBindingTests.swift`.
 */
class FamilyDraftBindingTests {
    private val family =
        FamilyDraft(
            children =
                listOf(
                    ChildDraft(id = UUID.randomUUID(), name = "Λένα", birthDay = day(2024, 1, 1)),
                    ChildDraft(id = UUID.randomUUID(), name = "Νίκος", birthDay = day(2025, 1, 1)),
                ),
        )

    @Test
    fun `given the last child's card, when that child is removed, then a write from the card is dropped`() {
        val last = family.children[1]

        val removed = family.removingChild(last.id)
        val written = removed.updating(last.id) { copy(name = "Άλλος") }

        assertEquals(listOf("Λένα"), written.children.map { it.name })
        assertEquals(removed, written)
    }

    @Test
    fun `given a child's card, when a child before them is removed, then the card edits that child, now first`() =
        runTest {
            val sut = onboarding()
            sut.addChild()
            val first = sut.loaded.children[0].id
            val second = sut.loaded.children[1].id

            sut.removeChild(first)
            sut.setName(second, "Νικόλας")

            assertEquals(listOf("Νικόλας"), sut.loaded.children.map { it.name })
            assertEquals(1, sut.loaded.children[0].number)

            // A write by the removed id reaches no one.
            sut.setName(first, "Λένα")
            assertEquals(listOf("Νικόλας"), sut.loaded.children.map { it.name })
        }

    @Test
    fun `given a stored family, when it is drafted to edit, then a stored day is chosen and comes back as it was`() {
        val lena = Child(name = "Λένα", birthDay = day(2024, 3, 1), gender = Gender.GIRL, skinTone = SkinTone.DARK)
        val coming = Child(name = "Μωρό", birthDay = null)
        val stored =
            PlayerProfile(
                id = testDad,
                children = listOf(lena, coming),
                heroClassID = "h1",
                dadSkinTone = SkinTone.MEDIUM,
                hasPartner = false,
            )
        val today = day(2025, 6, 10)

        val draft = FamilyDraft.of(stored, today)

        assertTrue(draft.children[0].isDayChosen && draft.children[0].isBorn)
        assertEquals(day(2024, 3, 1), draft.children[0].birthDay)
        assertFalse(draft.children[1].isDayChosen || draft.children[1].isBorn)
        assertEquals(today, draft.children[1].birthDay)
        assertEquals(SkinTone.MEDIUM, draft.dadSkinTone)
        assertFalse(draft.hasPartner)
        assertEquals(stored.children, draft.children.map { it.child() })
    }
}
