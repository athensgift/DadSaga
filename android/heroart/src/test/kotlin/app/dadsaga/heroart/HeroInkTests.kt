package app.dadsaga.heroart

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.requireString
import app.dadsaga.heroart.HeroArtContract.swiftName
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

/** `HeroInk`'s names and pairs are `design-tokens.json`'s `heroInk`, as iOS's `HeroInkTests` checks (ADR-0093 §3). */
class HeroInkTests {
    @Test
    fun `given the token file's hero inks, when read, then they are HeroInk's names and pairs`() {
        val tokens = Contract.json("design-tokens.json").getValue("heroInk").jsonObject

        fun text(rgb: Int) = String.format(Locale.ROOT, "#%06X", rgb)
        assertEquals(
            tokens.mapValues { (_, pair) ->
                pair.jsonObject.let { it.requireString("light") to it.requireString("dark") }
            },
            HeroInk.entries.associate { swiftName(it) to (text(it.pair.light) to text(it.pair.dark)) },
        )
    }
}
