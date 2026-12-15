package app.dadsaga.presentation.home

import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.heroart.ChildFeatures
import app.dadsaga.heroart.HeroFeatures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The looks on home, the dad's and the children's (ADR-0044, ADR-0131 §2): iOS's `DadLookPresentationTests`. */
@OptIn(ExperimentalCoroutinesApi::class)
class DadLookPresentationTests {
    @Test
    fun `given a dad with long red hair, no beard and round glasses, when home loads, then it draws him that way`() =
        runTest {
            val look =
                DadAppearance(
                    hair = DadAppearance.Hair.LONG,
                    hairColor = DadAppearance.HairColor.RED,
                    beard = DadAppearance.Beard.NONE,
                    glasses = DadAppearance.Glasses.ROUND_UNDER_HEROS,
                )
            val profile = HomeStub.profile.copy(dadAppearance = look)

            val features = home(HomeStores(profile).overview()).loaded.hero.features

            assertEquals(
                HeroFeatures(
                    hair = HeroFeatures.Hair.LONG,
                    hairColor = HeroFeatures.HairColor.RED,
                    beard = HeroFeatures.Beard.NONE,
                    glasses = HeroFeatures.Glasses.ROUND_UNDER_HEROS,
                ),
                features,
            )
        }

    @Test
    fun `given a child with a look, when home loads, then it draws the child with it, one without as standard`() =
        runTest {
            val look =
                ChildLook(
                    ChildLook.Hair.BRAIDS,
                    ChildLook.HairColor.DARK_BLOND,
                    ChildLook.Accessory.OFF,
                    ChildLook.Glasses.SQUARE,
                )
            val first = HomeStub.profile.children.first()
            val sibling = Child(name = "Ίρις", birthDay = first.birthDay)
            val profile = HomeStub.profile.copy(children = listOf(first.copy(look = look), sibling))

            val companions = home(HomeStores(profile).overview()).loaded.companions

            assertEquals(
                listOf(
                    ChildFeatures(
                        ChildFeatures.Hair.BRAIDS,
                        ChildFeatures.HairColor.DARK_BLOND,
                        ChildFeatures.Accessory.OFF,
                        ChildFeatures.Glasses.SQUARE,
                    ),
                    ChildFeatures.STANDARD,
                ),
                companions.map { it.features },
            )
        }
}
