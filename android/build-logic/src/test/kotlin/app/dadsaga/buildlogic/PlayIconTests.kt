package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs

/** The listing's icon, committed because a person uploads it: it fails when iOS's icon changed and this one didn't. */
class PlayIconTests {
    private val file = File("../../docs/play/listing/icon.png")

    @Test
    fun `given iOS's icon, when Play's is compared with it, then it is the same drawing in Play's format`() {
        val drawn = AppIconImage.draw(AppIconReader.read(File("../../${AppIconReader.PATH}")))
        if (System.getenv("DADSAGA_RECORD_PLAY_ICON") == "1") ImageIO.write(drawn, "png", file)

        val committed = ImageIO.read(file)

        assertEquals(AppIconImage.PLAY_SIZE to AppIconImage.PLAY_SIZE, committed.width to committed.height)
        assertEquals(32, committed.colorModel.pixelSize, "Play asks for a 32-bit PNG")
        assertTrue(file.length() <= MAX_BYTES, "${file.length()} bytes")
        assertTrue(
            difference(drawn, committed) <= ROUNDING,
            "docs/play/listing/icon.png isn't iOS's icon: record it again (docs/play/listing/README.md).",
        )
    }

    /** The most any pixel's channel differs by, alpha included. */
    private fun difference(
        one: BufferedImage,
        other: BufferedImage,
    ): Int =
        (0 until one.height).maxOf { y ->
            (0 until one.width).maxOf { x ->
                val (a, b) = one.getRGB(x, y) to other.getRGB(x, y)
                listOf(0, 8, 16, 24).maxOf { abs((a shr it and 0xFF) - (b shr it and 0xFF)) }
            }
        }

    private companion object {
        const val MAX_BYTES = 1024 * 1024

        /** Another machine's JDK may round an edge's pixel the other way. */
        const val ROUNDING = 2
    }
}
