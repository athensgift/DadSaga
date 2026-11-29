package app.dadsaga.application

import app.dadsaga.domain.uuidString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.UUID

/** The Swift core's `AppLinkTests`. */
class AppLinkTests {
    private val child = UUID.randomUUID()

    @Test
    fun `given each kind of link, when turned into a URL and back, then it is the same link`() {
        val links =
            listOf(
                AppLink.Quest("q-w0-first-aid", child),
                AppLink.Moment(UUID.randomUUID(), child),
                AppLink.Child(child),
            )
        links.forEach { link ->
            assertEquals(link, AppLink.of(link.url))
            assertEquals(child, link.childID)
        }
    }

    @Test
    fun `given malformed URLs, when parsing, then none of them is a link`() {
        val id = child.uuidString
        listOf(
            "https://quest/q1?child=$id",
            "dadsaga://quest/q1",
            "dadsaga://quest/q1?child=not-a-uuid",
            "dadsaga://moment/not-a-uuid?child=$id",
            "dadsaga://child/123",
            "dadsaga://boss/b1?child=$id",
            "dadsaga://quest/a/b?child=$id",
            "dadsaga://child/$id%00x",
            "dadsaga://quest/q1?child=$id%00",
            "dadsaga://quest/q1/%CC%81?child=$id",
            "dadsaga://quest/a/%CC%81b?child=$id",
        ).forEach { assertNull(AppLink.of(it), it) }
    }

    /** Kotlin only: a URL someone else built may hold raw characters; one outside the BMP is read whole. */
    @Test
    fun `given a raw character outside the BMP in a quest id, when parsing, then the id keeps it`() {
        val rocket = String(Character.toChars(0x1F680))
        assertEquals(
            AppLink.Quest("q-$rocket", child),
            AppLink.of("dadsaga://quest/q-$rocket?child=${child.uuidString}"),
        )
    }
}
