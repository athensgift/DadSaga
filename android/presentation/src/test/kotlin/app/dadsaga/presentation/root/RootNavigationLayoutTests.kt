package app.dadsaga.presentation.root

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The bar or the rail, either side of 600 dp in width and 480 dp in height (ADR-0096 §5). */
class RootNavigationLayoutTests {
    @Test
    fun `given a width either side of 600 dp, when choosing, then below is the bar and from it the rail`() {
        assertEquals(RootNavigationLayout.BAR, RootNavigationLayout.of(599.9f, 800f))
        assertEquals(RootNavigationLayout.RAIL, RootNavigationLayout.of(600f, 800f))
    }

    @Test
    fun `given a height either side of 480 dp, when choosing, then below is the bar and from it the rail`() {
        assertEquals(RootNavigationLayout.BAR, RootNavigationLayout.of(1280f, 479.9f))
        assertEquals(RootNavigationLayout.RAIL, RootNavigationLayout.of(1280f, 480f))
    }

    @Test
    fun `given a phone upright, on its side and a tablet, when choosing, then the phone has the bar both ways`() {
        assertEquals(RootNavigationLayout.BAR, RootNavigationLayout.of(411f, 891f))
        assertEquals(RootNavigationLayout.BAR, RootNavigationLayout.of(891f, 411f))
        assertEquals(RootNavigationLayout.RAIL, RootNavigationLayout.of(1280f, 800f))
    }
}
