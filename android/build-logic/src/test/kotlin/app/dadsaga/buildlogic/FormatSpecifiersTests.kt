package app.dadsaga.buildlogic

import app.dadsaga.buildlogic.FormatArgument.NUMBER
import app.dadsaga.buildlogic.FormatArgument.TEXT
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

class FormatSpecifiersTests {
    private fun converted(
        value: String,
        key: String = value,
    ): String = FormatSpecifiers.androidForm(value, FormatSpecifiers.signature(key).getOrThrow()).getOrThrow().text

    private fun fails(
        value: String,
        key: String = value,
    ): String =
        FormatSpecifiers
            .signature(key)
            .mapCatching { FormatSpecifiers.androidForm(value, it).getOrThrow() }
            .exceptionOrNull()
            ?.message
            .orEmpty()

    /** How Swift's `String(format:)` fills `%@` and `%lld`, sequential or positional: the reference. */
    private fun swiftFormatted(
        value: String,
        arguments: List<Any>,
    ): String {
        var sequential = 0
        return Regex("""%(?:%|(?:([1-9][0-9]*)\$)?(@|lld))""").replace(value) { match ->
            if (match.value == "%%") return@replace "%"
            val position = match.groupValues[1].toIntOrNull() ?: ++sequential
            arguments[position - 1].toString()
        }
    }

    @Test
    fun `given the catalogs' specifiers, when converted, then each is positional`() {
        assertEquals("Bring back %1\$s", converted("Bring back %@"))
        assertEquals("Year %1\$d", converted("Year %lld"))
        assertEquals("%1\$s–%2\$s years", converted("%@–%@ years"))
        assertEquals("Photo %1\$d of %2\$d", converted("Photo %lld of %lld"))
    }

    @Test
    fun `given a Greek value with positions, when converted, then they are kept and checked against the key`() {
        assertEquals("Φτιάχτηκε σε %1\$s · %2\$s", converted("Φτιάχτηκε σε %1\$@ · %2\$@", key = "Made on %@ · %@"))
        assertEquals("%2\$s: %1\$d", converted("%2\$@: %1\$lld", key = "%lld %@"))
    }

    @Test
    fun `given a value whose types differ from the key's, when converted, then it fails`() {
        assertTrue(fails("%1\$lld", key = "%@").contains("argument 1"))
        assertTrue(fails("%2\$@", key = "%@").contains("argument 2"))
    }

    @Test
    fun `given a value that leaves an argument out, when converted, then it passes`() {
        assertEquals("Done once", converted("Done once", key = "Done %lld times"))
    }

    @Test
    fun `given sequential and positional arguments mixed, when converted, then it fails`() {
        assertTrue(fails("%@ %2\$@", key = "%@ %@").contains("mixed"))
    }

    @Test
    fun `given a specifier the catalogs don't use, when converted, then it fails`() {
        listOf("%d", "%s", "%.1f", "%n", "%#@x@", "100%", "%ld").forEach { value ->
            assertTrue(fails(value).contains("%@ and %lld only"), value)
        }
    }

    @Test
    fun `given a percent sign, when converted, then it is a literal with arguments and plain without`() {
        val withArguments = FormatSpecifiers.androidForm("%lld%%", listOf(NUMBER)).getOrThrow()
        val without = FormatSpecifiers.androidForm("100%%", emptyList()).getOrThrow()

        assertEquals(ConvertedFormat("%1\$d%%", true), withArguments)
        assertEquals(ConvertedFormat("100%", true), without)
    }

    @Test
    fun `given a key, when its signature is read, then each position has its type`() {
        assertEquals(listOf(NUMBER, TEXT), FormatSpecifiers.signature("%lld of %@").getOrThrow())
        assertEquals(emptyList<FormatArgument>(), FormatSpecifiers.signature("Save").getOrThrow())
        assertTrue(FormatSpecifiers.signature("%2\$@").isFailure)
    }

    @Test
    fun `given every rule, when Java's Formatter fills the result, then it reads as Swift's String(format) does`() {
        val cases =
            listOf(
                Triple("Bring back %@", "Bring back %@", listOf<Any>("Ava")),
                Triple("Photo %lld of %lld", "Photo %lld of %lld", listOf<Any>(2L, 5L)),
                Triple("Φτιάχτηκε σε %1\$@ · %2\$@", "Made on %@ · %@", listOf<Any>("iPhone", "12/3")),
                Triple("%2\$@: %1\$lld", "%lld %@", listOf<Any>(7L, "quests")),
                Triple("%lld%% done", "%lld%% done", listOf<Any>(40L)),
                Triple("%lldος χρόνος", "Year %lld", listOf<Any>(3L)),
            )
        cases.forEach { (value, key, arguments) ->
            val android = converted(value, key)

            assertEquals(
                swiftFormatted(value, arguments),
                String.format(Locale.ROOT, android, *arguments.toTypedArray()),
                value,
            )
        }
    }
}
