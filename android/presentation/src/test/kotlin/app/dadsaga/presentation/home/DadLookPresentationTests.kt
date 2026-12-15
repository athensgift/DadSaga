package app.dadsaga.presentation.home

import app.dadsaga.domain.DadAppearance
import app.dadsaga.heroart.HeroFeatures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The dad's own look on home (ADR-0044), iOS's `DadLookPresentationTests`, home's part. */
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
                    glasses = DadAppearance.Glasses.ROUND,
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
}
