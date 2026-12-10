package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.awt.geom.PathIterator
import java.io.File
import kotlin.math.hypot

class AppIconTests {
    @TempDir
    lateinit var directory: File

    private val ios = File("../../${AppIconReader.PATH}")

    private fun icon(
        json: String = json(),
        back: String = """<circle cx="10" cy="20" r="5" fill="#FFFFFF"/>""",
        front: String = """<circle cx="30" cy="40" r="5" fill="#FFFFFF"/>""",
    ): File {
        directory.resolve("Assets").mkdirs()
        directory.resolve("icon.json").writeText(json)
        mapOf("back.svg" to back, "front.svg" to front).forEach { (name, drawing) ->
            directory.resolve("Assets/$name").writeText(
                """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024">$drawing</svg>""",
            )
        }
        return directory
    }

    private fun json(
        fill: String = """"linear-gradient": ["srgb:1,0.5,0,1.0", "srgb:0,0,0.2,1.0"]""",
        layer: String = "",
    ) = """
        {"fill": {$fill}, "groups": [{"layers": [{"image-name": "front.svg"$layer}, {"image-name": "back.svg"}]}]}
        """.trimIndent()

    private fun refusal(icon: File): String =
        assertThrows<IllegalArgumentException> { AppIconReader.read(icon) }.message.orEmpty()

    @Test
    fun `given iOS's icon, when it is read, then the dad is behind the child on the blue ground`() {
        val icon = AppIconReader.read(ios)

        assertEquals("#5470E8", AppIconResources.color(icon.top))
        assertEquals("#3047B8", AppIconResources.color(icon.bottom))
        val heads = icon.parts.map { it.shape }.filterIsInstance<IconShape.Circle>()
        assertEquals(listOf(IconShape.Circle(396.0, 323.0, 92.0), IconShape.Circle(672.0, 493.0, 64.0)), heads)
        assertEquals(11, icon.parts.size)
        assertEquals(setOf(0xFFFFFF), icon.parts.map { it.rgb }.toSet())
    }

    @Test
    fun `given iOS's icon, when a launcher cuts any shape, then the drawing is inside the circle that always shows`() {
        val center = AppIcon.SIZE / 2.0
        // The safe zone is 66 dp across, and iOS's square is drawn at 72.
        val safe = center * 66 / 72

        val farthest =
            AppIconReader.read(ios).parts.maxOf { part ->
                val points = AppIconImage.outline(part.shape).getPathIterator(null, 0.1)
                val point = DoubleArray(6)
                var distance = 0.0
                while (!points.isDone) {
                    if (points.currentSegment(point) != PathIterator.SEG_CLOSE) {
                        distance = maxOf(distance, hypot(point[0] - center, point[1] - center))
                    }
                    points.next()
                }
                distance
            }

        assertTrue(farthest < safe, "$farthest of $safe")
    }

    @Test
    fun `given two layers, when the icon is read, then the first is drawn last and groups move and paint them`() {
        val line =
            """<g transform="translate(-4 6)" stroke="#00FF00" stroke-linecap="round" fill="none">""" +
                """<g transform="translate(1 1)"><path d="M10 10 Q20 20 30 10" stroke-width="5"/></g></g>"""

        val icon = AppIconReader.read(icon(back = line))

        assertEquals(0xFF8000, icon.top)
        assertEquals(0x000033, icon.bottom)
        assertEquals(
            listOf(
                IconPart(IconShape.Line(7.0 to 17.0, 17.0 to 27.0, 27.0 to 17.0, 5.0), 0x00FF00),
                IconPart(IconShape.Circle(30.0, 40.0, 5.0), 0xFFFFFF),
            ),
            icon.parts,
        )
    }

    @Test
    fun `given something Android's icon doesn't draw, when the icon is read, then it is refused by name`() {
        val refusals =
            mapOf(
                "a layer has opacity" to icon(json(layer = """, "opacity": 0.5""")).let(::refusal),
                "fill has solid" to icon(json(fill = """"solid": "srgb:1,1,1,1.0"""")).let(::refusal),
                "isn't an opaque srgb: colour" to
                    icon(json(fill = """"linear-gradient": ["srgb:1,1,1,0.5", "srgb:1,1,1,1.0"]""")).let(::refusal),
                "<ellipse> isn't a shape" to icon(back = """<ellipse rx="1" ry="2"/>""").let(::refusal),
                "<circle> has opacity" to
                    icon(back = """<circle cx="1" cy="1" r="1" fill="#FFFFFF" opacity="0.5"/>""").let(::refusal),
                "must have a #RRGGBB fill and no stroke" to
                    icon(back = """<circle cx="1" cy="1" r="1"/>""").let(::refusal),
                "back.svg: a <rect>'s rx must be at most half" to
                    icon(back = """<rect x="0" y="0" width="72" height="99" rx="38" fill="#FFFFFF"/>""").let(::refusal),
                "back.svg: <rect> has no number for rx" to
                    icon(back = """<rect x="0" y="0" width="72" height="99" fill="#FFFFFF"/>""").let(::refusal),
                "isn't translate(x y)" to icon(back = """<g transform="scale(2)"/>""").let(::refusal),
                "isn't one M and one Q" to
                    icon(back = """<path d="M0 0 L1 1" fill="none" stroke="#FFFFFF"/>""").let(::refusal),
            )

        refusals.forEach { (expected, message) -> assertTrue(message.contains(expected), "$expected: $message") }
    }

    @Test
    fun `given the icon, when its resources are written, then iOS's square is the middle 72 of 108`() {
        val files = AppIconResources.write(AppIcon(0x010203, 0xFFFFFF, listOf(IconPart(CIRCLE, 0xABCDEF))))

        val background = files.getValue(AppIconResources.BACKGROUND)
        assertTrue(background.contains("android:viewportWidth=\"1536\""), background)
        assertTrue(background.contains("android:startY=\"256\""), background)
        assertTrue(background.contains("android:endY=\"1280\""), background)
        assertTrue(background.contains("android:startColor=\"#010203\""), background)
        val foreground = files.getValue(AppIconResources.FOREGROUND)
        assertTrue(foreground.contains("android:translateX=\"256\""), foreground)
        assertTrue(
            foreground.contains(
                "android:pathData=\"M5,20a5,5 0,1 1,10 0a5,5 0,1 1,-10 0z\" android:fillColor=\"#ABCDEF\"",
            ),
            foreground,
        )
        assertTrue(files.getValue(AppIconResources.ICON).contains("<monochrome"), files.toString())
    }

    @Test
    fun `given a rectangle and a line, when they are written, then the corners and the line's ends are round`() {
        val rectangle = IconPart(IconShape.RoundedRectangle(10.0, 20.0, 30.0, 40.0, 5.0), 0xFFFFFF)
        val line = IconPart(IconShape.Line(1.5 to 2.0, 3.0 to 4.0, 5.0 to 6.0, 7.0), 0xFFFFFF)

        val foreground =
            AppIconResources.write(AppIcon(0, 0, listOf(rectangle, line))).getValue(AppIconResources.FOREGROUND)

        assertEquals(
            listOf(
                "<path android:pathData=\"M15,20h20a5,5 0,0 1,5 5v30a5,5 0,0 1,-5 5h-20a5,5 0,0 1,-5 -5v-30" +
                    "a5,5 0,0 1,5 -5z\" android:fillColor=\"#FFFFFF\" />",
                "<path android:pathData=\"M1.5,2Q3,4 5,6\" android:strokeColor=\"#FFFFFF\" " +
                    "android:strokeWidth=\"7\" android:strokeLineCap=\"round\" />",
            ),
            foreground.lines().map(String::trim).filter { it.startsWith("<path") },
        )
    }

    private companion object {
        val CIRCLE = IconShape.Circle(10.0, 20.0, 5.0)
    }
}
