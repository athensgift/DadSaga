package app.dadsaga.heroart

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import app.dadsaga.heroart.art.ArtLerp
import app.dadsaga.heroart.art.ArtNode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The avatars' clock and springs, as iOS's (ADR-0095 §2, §3). */
class AvatarMotionTests {
    @Test
    fun `given no frame yet, as with animations off, when posed, then the dad and a child stand at rest`() {
        val clock = IdleClock()

        assertEquals(HeroPose.REST, clock.pose(lead = 0.0))
        assertEquals(HeroPose.REST, clock.pose(lead = CHILD_LEAD_SECONDS))
    }

    @Test
    fun `given a frame at t, when posed, then the dad is at t and a child 0_7 s ahead`() {
        val clock = IdleClock().apply { tick(nanos(12.5)) }

        assertEquals(HeroPose.at(12.5), clock.pose(lead = 0.0))
        assertEquals(HeroPose.at(13.2), clock.pose(lead = CHILD_LEAD_SECONDS))
    }

    @Test
    fun `given the idle held, when it goes on, then it starts from the held pose and loses the time between`() {
        val clock = IdleClock().apply { tick(nanos(12.5)) }

        clock.hold()
        assertEquals(HeroPose.at(12.5), clock.pose(lead = 0.0))

        clock.tick(nanos(20.0))
        assertEquals(HeroPose.at(12.5), clock.pose(lead = 0.0))
        assertEquals(HeroPose.at(13.2), clock.pose(lead = CHILD_LEAD_SECONDS))
        clock.tick(nanos(20.25))
        assertEquals(12.75, clock.seconds)

        clock.hold()
        clock.tick(nanos(30.0))
        clock.tick(nanos(30.25))
        assertEquals(13.0, clock.seconds, "a second hold adds to the first")
    }

    @Test
    fun `given avatars sharing a clock, when each holds and ticks it in the same frames, then it moves as with one`() {
        val clock = IdleClock()
        repeat(2) { clock.tick(nanos(1.0)) }

        repeat(2) { clock.hold() }
        repeat(2) { clock.tick(nanos(5.0)) }
        assertEquals(1.0, clock.seconds)

        repeat(2) { clock.tick(nanos(5.5)) }
        assertEquals(1.5, clock.seconds)
    }

    @Test
    fun `given animations turned off during a hold, when posed, then the avatars stand at rest`() {
        val clock = IdleClock().apply { tick(nanos(12.5)) }

        clock.hold()
        clock.rest()

        assertEquals(HeroPose.REST, clock.pose(lead = 0.0))
    }

    @Test
    fun `given iOS's responses, when ported, then the stiffness is Apple's documented one`() {
        assertEquals(157.91f, AvatarSprings.stiffness(0.5), 0.01f)
        assertEquals(438.65f, AvatarSprings.stiffness(0.3), 0.01f)
    }

    @Test
    fun `given the cheer's spring, when it runs from 0 to 1, then it overshoots 20 percent and settles by 450 ms`() {
        val samples = sample(AvatarSprings.CHEER, upToMillis = 600)

        val peak = samples.max()
        val peakAt = samples.indexOf(peak)
        assertEquals(1.205f, peak, 0.005f)
        assertTrue(peakAt in 160..176, "peak at $peakAt ms")
        assertTrue(samples.drop(450).all { it in 0.98f..1.02f })
    }

    @Test
    fun `given the growing in's spring, when it runs from 0 to 1, then it overshoots about 9_5 percent`() {
        val peak = sample(AvatarSprings.GROW, upToMillis = 1000).max()

        assertEquals(1.095f, peak, 0.005f)
    }

    @Test
    fun `given the cheer halfway, when the dad is drawn, then his arm is halfway up with the held item upright`() {
        val pose = HeroPose.at(2.0)
        val build = { p: HeroPose, cheering: Boolean ->
            HeroFigureArt.figure(
                HeroStyle.CHEF,
                AvatarSkin.MEDIUM_LIGHT,
                HeroFeatures.STANDARD,
                HeroEquipment(HeroItem.entries.filter { it.tier == HeroItem.Tier.STANDARD }, 0),
                p,
                cheering,
            )
        }

        assertEquals(build(pose, false), avatarFrame(pose, 0f, build))
        assertEquals(build(pose, true), avatarFrame(pose, 1f, build))
        val arm = avatarFrame(pose, 0.5f, build).find("body", "arm.left")
        assertEquals((8 + pose.sway + 150) / 2, arm.rotation!!.degrees, 1e-9)
        val rest = build(pose, false)
        assertTrue(ArtLerp.differsOnlyInNumbers(rest, avatarFrame(pose, 0.5f, build)))
    }

    private fun nanos(seconds: Double): Long = (seconds * 1e9).toLong()

    private fun ArtNode.find(vararg path: String): ArtNode =
        path.fold(this) { node, part -> node.children.first { it.part == part } }

    private fun sample(
        spec: SpringSpec<Float>,
        upToMillis: Int,
    ): List<Float> {
        val spring = spec.vectorize(Float.VectorConverter)
        val from = AnimationVector1D(0f)
        val to = AnimationVector1D(1f)
        val velocity = AnimationVector1D(0f)
        return (0..upToMillis).map { ms ->
            spring.getValueFromNanos(ms * 1_000_000L, from, to, velocity).value
        }
    }
}
