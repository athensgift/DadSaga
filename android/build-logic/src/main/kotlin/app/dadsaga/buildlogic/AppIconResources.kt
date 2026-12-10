package app.dadsaga.buildlogic

import java.math.BigDecimal

/**
 * Android's launcher icon from iOS's (ADR-0025): an adaptive icon, whose launcher cuts its own shape out of the two
 * layers. Of a layer's 108 dp a launcher shows the middle 72, so iOS's square is drawn at those 72 and the ground goes
 * on to the edges. The figures keep iOS's proportions: about 40 dp of the 66 that every launcher shows, under the 48
 * Android's guide suggests. The themed icon is the same drawing, which the launcher paints in one colour.
 */
object AppIconResources {
    const val ICON = "mipmap-anydpi/ic_launcher.xml"
    const val BACKGROUND = "drawable/ic_launcher_background.xml"
    const val FOREGROUND = "drawable/ic_launcher_foreground.xml"

    /** A layer's side in the icon's units, 108 / 72 of what shows, and what lies outside on each side. */
    const val LAYER = AppIcon.SIZE * 3 / 2
    const val MARGIN = (LAYER - AppIcon.SIZE) / 2

    private const val HEADER = "<?xml version=\"1.0\" encoding=\"utf-8\"?>"
    private const val ANDROID = "xmlns:android=\"http://schemas.android.com/apk/res/android\""

    fun write(icon: AppIcon): Map<String, String> =
        mapOf(ICON to adaptiveIcon, BACKGROUND to background(icon), FOREGROUND to foreground(icon))

    fun color(rgb: Int): String = "#%06X".format(rgb)

    private val adaptiveIcon =
        """
        $HEADER
        <adaptive-icon $ANDROID>
            <background android:drawable="@drawable/ic_launcher_background" />
            <foreground android:drawable="@drawable/ic_launcher_foreground" />
            <monochrome android:drawable="@drawable/ic_launcher_foreground" />
        </adaptive-icon>

        """.trimIndent()

    private fun background(icon: AppIcon) =
        """
        $HEADER
        <vector $ANDROID
            xmlns:aapt="http://schemas.android.com/aapt"
            android:width="108dp"
            android:height="108dp"
            android:viewportWidth="$LAYER"
            android:viewportHeight="$LAYER">
            <path android:pathData="M0,0h${LAYER}v${LAYER}h-${LAYER}z">
                <aapt:attr name="android:fillColor">
                    <gradient
                        android:endColor="${color(icon.bottom)}"
                        android:endX="0"
                        android:endY="${MARGIN + AppIcon.SIZE}"
                        android:startColor="${color(icon.top)}"
                        android:startX="0"
                        android:startY="$MARGIN"
                        android:type="linear" />
                </aapt:attr>
            </path>
        </vector>

        """.trimIndent()

    private fun foreground(icon: AppIcon) =
        buildString {
            appendLine(HEADER)
            appendLine("<vector $ANDROID")
            appendLine("    android:width=\"108dp\"")
            appendLine("    android:height=\"108dp\"")
            appendLine("    android:viewportWidth=\"$LAYER\"")
            appendLine("    android:viewportHeight=\"$LAYER\">")
            appendLine("    <group")
            appendLine("        android:translateX=\"$MARGIN\"")
            appendLine("        android:translateY=\"$MARGIN\">")
            icon.parts.forEach { appendLine("        ${path(it)}") }
            appendLine("    </group>")
            appendLine("</vector>")
        }

    private fun path(part: IconPart): String {
        val color = color(part.rgb)
        val data = "android:pathData=\"${pathData(part.shape)}\""
        return when (val shape = part.shape) {
            is IconShape.Line -> {
                "<path $data android:strokeColor=\"$color\" android:strokeWidth=\"${number(shape.width)}\" " +
                    "android:strokeLineCap=\"round\" />"
            }

            else -> {
                "<path $data android:fillColor=\"$color\" />"
            }
        }
    }

    private fun pathData(shape: IconShape): String =
        when (shape) {
            is IconShape.Circle -> {
                val r = number(shape.radius)
                val across = number(2 * shape.radius)
                "M${number(shape.x - shape.radius)},${number(shape.y)}a$r,$r 0,1 1,$across 0a$r,$r 0,1 1,-$across 0z"
            }

            is IconShape.RoundedRectangle -> {
                val r = number(shape.radius)
                val across = number(shape.width - 2 * shape.radius)
                val down = number(shape.height - 2 * shape.radius)
                "M${number(shape.x + shape.radius)},${number(shape.y)}h${across}a$r,$r 0,0 1,$r ${r}v$down" +
                    "a$r,$r 0,0 1,-$r ${r}h-${across}a$r,$r 0,0 1,-$r -${r}v-${down}a$r,$r 0,0 1,$r -${r}z"
            }

            is IconShape.Line -> {
                "M${point(shape.from)}Q${point(shape.control)} ${point(shape.to)}"
            }
        }

    private fun point(point: Pair<Double, Double>) = "${number(point.first)},${number(point.second)}"

    private fun number(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}
