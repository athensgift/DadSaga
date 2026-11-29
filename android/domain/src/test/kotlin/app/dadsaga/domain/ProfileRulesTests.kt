package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** The Swift core's `ProfileRulesTests`, and the trimming Foundation does, character by character. */
class ProfileRulesTests {
    private val today = day(2026, 11, 21)
    private val heroes = listOf(HeroClass("h1", order = 1, title = text, tagline = text, look = "hero"))

    private fun child(
        name: String = "Νίκος",
        bornDaysAgo: Int = 30,
    ): Child =
        Child(name = name, birthDay = today.addingDays(-bornDaysAgo), gender = Gender.GIRL, skinTone = SkinTone.DARK)

    private fun profile(
        children: List<Child> = listOf(child()),
        hero: String = "h1",
    ): PlayerProfile =
        PlayerProfile(id = testDad, children = children, heroClassID = hero, dadSkinTone = SkinTone.MEDIUM)

    private fun refused(block: () -> Unit): ProfileValidationError =
        assertThrows<ProfileValidationException>(block).error

    @Test
    fun `given names with surrounding spaces, when validating, then every name is trimmed and the rest is kept`() {
        val first = child("  Νίκος \n")
        val second = child(" Άννα", bornDaysAgo = 900)

        val valid = ProfileRules.validated(profile(listOf(first, second)), today, heroes)

        assertEquals(listOf("Νίκος", "Άννα"), valid.children.map { it.name })
        assertEquals(listOf(first.id, second.id), valid.children.map { it.id })
        assertEquals(Gender.GIRL, valid.children.first().gender)
        assertEquals(SkinTone.DARK, valid.children.first().skinTone)
        assertEquals(SkinTone.MEDIUM, valid.dadSkinTone)
        assertEquals("h1", valid.heroClassID)
    }

    @Test
    fun `given no children, when validating, then NoChildren is thrown`() {
        assertEquals(
            ProfileValidationError.NoChildren,
            refused { ProfileRules.validated(profile(emptyList()), today, heroes) },
        )
    }

    @Test
    fun `given onboarding with five children, when validating, then TooManyChildren is thrown`() {
        val five = List(5) { child() }
        assertEquals(
            ProfileValidationError.TooManyChildren,
            refused { ProfileRules.validated(profile(five), today, heroes) },
        )
    }

    @Test
    fun `given a family of four, when an edit adds a fifth, then TooManyChildren is thrown`() {
        val four = List(4) { child() }
        assertEquals(
            ProfileValidationError.TooManyChildren,
            refused { ProfileRules.validated(FamilyEdit(added = listOf(child())), four, today) },
        )
    }

    @Test
    fun `given a family of five (two parents added at once), when an edit adds none, then it passes`() {
        val five = List(5) { child() }
        val renamed = five[0].copy(name = "Ίρις")
        val rename = FamilyEdit(changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME))), hasPartner = false)
        assertEquals(5, ProfileRules.validated(rename, five, today).appliedTo(five).size)
        val removeOne = FamilyEdit(removedIDs = setOf(five[4].id))
        assertEquals(4, ProfileRules.validated(removeOne, five, today).appliedTo(five).size)
    }

    @Test
    fun `given a family of five, when an edit removes two and adds one, then it passes at four`() {
        val five = List(5) { child() }
        val edit = FamilyEdit(added = listOf(child("Νέα")), removedIDs = setOf(five[0].id, five[1].id))
        assertEquals(4, ProfileRules.validated(edit, five, today).appliedTo(five).size)
    }

    @Test
    fun `given an edit that removes every child, when validating, then NoChildren is thrown`() {
        val family = listOf(child(), child())
        assertEquals(
            ProfileValidationError.NoChildren,
            refused { ProfileRules.validated(FamilyEdit(removedIDs = family.map { it.id }.toSet()), family, today) },
        )
    }

    @Test
    fun `given an added or a renamed child with a blank name, when validating, then EmptyChildName is thrown`() {
        val family = listOf(child())
        val blank = family[0].copy(name = "  ")
        assertEquals(
            ProfileValidationError.EmptyChildName,
            refused { ProfileRules.validated(FamilyEdit(added = listOf(child(" "))), family, today) },
        )
        assertEquals(
            ProfileValidationError.EmptyChildName,
            refused {
                ProfileRules.validated(
                    FamilyEdit(changed = listOf(ChildEdit(blank, setOf(ChildField.NAME)))),
                    family,
                    today,
                )
            },
        )
    }

    @Test
    fun `given a renamed child, when validating the edit, then the new name is trimmed`() {
        val family = listOf(child())
        val renamed = family[0].copy(name = " Ίρις ")
        val valid =
            ProfileRules.validated(
                FamilyEdit(changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME)))),
                family,
                today,
            )
        assertEquals(listOf("Ίρις"), valid.appliedTo(family).map { it.name })
    }

    @Test
    fun `given a changed birth day after today, when validating, then it is refused, and a stored one is not`() {
        // Stored in a time zone further east: a day after today here (ADR-0053).
        val family = listOf(child(bornDaysAgo = -1))
        val moved = family[0].copy(birthDay = today.addingDays(2))
        assertEquals(
            ProfileValidationError.BirthDateInFuture,
            refused {
                ProfileRules.validated(
                    FamilyEdit(changed = listOf(ChildEdit(moved, setOf(ChildField.BIRTH_DAY)))),
                    family,
                    today,
                )
            },
        )
        val renamed = family[0].copy(name = "Ίρις")
        val rename = FamilyEdit(changed = listOf(ChildEdit(renamed, setOf(ChildField.NAME))))
        assertEquals(rename, ProfileRules.validated(rename, family, today))
    }

    @Test
    fun `given a hero edit, when it names an unknown hero, then it is refused, and naming none is never checked`() {
        assertEquals(
            ProfileValidationError.UnknownHeroClass("nope"),
            refused { ProfileRules.validated(HeroEdit(heroClassID = "nope"), heroes) },
        )
        assertEquals(
            HeroEdit(beard = DadAppearance.Beard.FULL),
            ProfileRules.validated(HeroEdit(beard = DadAppearance.Beard.FULL), emptyList()),
        )
    }

    @Test
    fun `given one blank name among several, when validating, then EmptyChildName is thrown`() {
        assertEquals(
            ProfileValidationError.EmptyChildName,
            refused { ProfileRules.validated(profile(listOf(child(), child("   "))), today, heroes) },
        )
    }

    @Test
    fun `given a birth day after today, when validating, then BirthDateInFuture is thrown, and today itself is fine`() {
        assertEquals(
            ProfileValidationError.BirthDateInFuture,
            refused { ProfileRules.validated(profile(listOf(child(bornDaysAgo = -1))), today, heroes) },
        )
        val born = ProfileRules.validated(profile(listOf(child(bornDaysAgo = 0))), today, heroes)
        assertEquals(today, born.children.first().birthDay)
    }

    @Test
    fun `given a hero class that is not in the content, when validating, then UnknownHeroClass is thrown`() {
        assertEquals(
            ProfileValidationError.UnknownHeroClass("nope"),
            refused { ProfileRules.validated(profile(hero = "nope"), today, heroes) },
        )
    }

    @Test
    fun `given a write that adds a child, when the family after it is four, five or six, then only four passes`() {
        ProfileRules.checkSize(4, 1)
        ProfileRules.checkSize(4, 4)
        assertEquals(ProfileValidationError.TooManyChildren, refused { ProfileRules.checkSize(5, 1) })
        assertEquals(ProfileValidationError.TooManyChildren, refused { ProfileRules.checkSize(6, 2) })
    }

    @Test
    fun `given a write that adds no child, when the family holds five or six, then it still passes`() {
        ProfileRules.checkSize(5, 0)
        ProfileRules.checkSize(6, 0)
    }

    @Test
    fun `given a removed child, when the picker asks for them, then it gets the family's first child`() {
        val lena = Child(name = "Λένα", birthDay = null)
        val iris = Child(name = "Ίρις", birthDay = null)
        val profile =
            PlayerProfile(id = testDad, children = listOf(lena), heroClassID = "h1", removedChildren = listOf(iris))

        assertEquals(lena, profile.child(iris.id))
    }

    @Test
    fun `given every character, when trimming a name, then exactly the ones Foundation trims are dropped`() {
        val trimmed = (Char.MIN_VALUE..Char.MAX_VALUE).filter { "a$it".trimmingWhitespacesAndNewlines() == "a" }

        assertEquals(foundationWhitespace, trimmed.map { it.code })
        foundationWhitespace.forEach {
            assertEquals(
                "a",
                "${it.toChar()}a${it.toChar()}".trimmingWhitespacesAndNewlines(),
            )
        }
    }

    @Test
    fun `given a name Kotlin's trim would cut otherwise, when validating, then Foundation's answer is kept`() {
        val names = listOf("\u0085Ίρις", "\u001FΊρις", "\u200BΊρις", "Ίρις\uFEFF")

        val valid = ProfileRules.validated(profile(names.map { child(it) }), today, heroes)

        assertEquals(listOf("Ίρις", "\u001FΊρις", "Ίρις", "Ίρις\uFEFF"), valid.children.map { it.name })
    }

    private companion object {
        /** What `trimmingCharacters(in: .whitespacesAndNewlines)` drops, swept over every scalar on macOS. */
        val foundationWhitespace =
            listOf(0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x20, 0x85, 0xA0, 0x1680) + (0x2000..0x200B) +
                listOf(0x2028, 0x2029, 0x202F, 0x205F, 0x3000)
    }
}
