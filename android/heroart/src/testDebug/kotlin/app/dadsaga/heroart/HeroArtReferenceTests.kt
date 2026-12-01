package app.dadsaga.heroart

import app.dadsaga.contractreplay.Contract
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** The showcase's reference list names iOS's 20 PNGs, in iOS's order (ADR-0094 §5). */
class HeroArtReferenceTests {
    @Test
    fun `given the reference list, when its files are named, then they are the folder's PNGs in order`() {
        val folder = Contract.directory.resolve("hero-art/reference")
        // iOS numbers them in its order: the dads, then the children.
        val pngs =
            folder
                .toFile()
                .listFiles()
                .orEmpty()
                .map { it.name }
                .filter { it.endsWith(".png") }
                .sortedBy { it.split('-')[1].toInt() }

        assertEquals(20, pngs.size)
        assertEquals(pngs, HeroArtReference.figures.map { it.file })
    }
}
