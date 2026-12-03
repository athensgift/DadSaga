package app.dadsaga.data.incoming

import app.dadsaga.application.PhotoTakenTime

/** A taken time as EXIF and TIFF write it (Swift's `ImageIOPhotoTakenTimeReader.components`, ADR-0101 §4). */
internal object PhotoTakenTimeText {
    private val WIDTHS = listOf(4, 2, 2, 2, 2, 2)
    private const val DATE_FIELDS = 3

    /**
     * `yyyy:MM:dd HH:mm:ss`, exactly, with spaces or tabs around it; anything else, blanks and zeros included, is no
     * time. The numbers aren't checked here beyond a year, month and day above zero: the use case's rule does that.
     */
    fun parse(text: String): PhotoTakenTime? {
        val numbers = fields(text)?.map(String::toInt) ?: return null
        val (year, month, day) = numbers
        val (hour, minute, second) = numbers.drop(DATE_FIELDS)
        return if (year > 0 && month > 0 && day > 0) PhotoTakenTime(year, month, day, hour, minute, second) else null
    }

    /** The six fields of the exact form, each of its width in ASCII digits; `null` for any other text. */
    private fun fields(text: String): List<String>? {
        // Swift's `.whitespaces`: the space separators and the tab, not line breaks.
        val parts =
            text.trim { Character.getType(it) == Character.SPACE_SEPARATOR.toInt() || it == '\t' }.split(' ').filter {
                it.isNotEmpty()
            }
        val fields = parts.takeIf { it.size == 2 }?.flatMap { it.split(':') }
        return fields?.takeIf {
            it.size == WIDTHS.size &&
                it.zip(WIDTHS).all { (field, width) -> field.length == width && field.all { c -> c in '0'..'9' } }
        }
    }
}
