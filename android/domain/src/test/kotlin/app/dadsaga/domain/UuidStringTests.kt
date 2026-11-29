package app.dadsaga.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * Kotlin only: [uuidOrNull] reads an id as Swift's `UUID(uuidString:)` does, where `UUID.fromString` takes short groups
 * (JDK-8216407) and a sign.
 */
class UuidStringTests {
    private val id = "C1000000-0000-4000-8000-000000000001"

    @Test
    fun `given forms Java takes and Swift refuses, when reading them, then none is an id`() {
        listOf(
            "1-1-1-1-1",
            "+0000000-0000-0000-0000-000000000000",
            "C1000000000040008000000000000001",
            "C100000-00000-4000-8000-000000000001",
            "${id}0",
            "$id\u0000",
            "\uFF23" + id.drop(1),
            "",
        ).forEach { assertNull(uuidOrNull(it), it) }
    }

    @Test
    fun `given an id in lowercase or mixed case, when reading it, then it is the uppercase id`() {
        assertEquals(UUID.fromString(id), uuidOrNull(id.lowercase()))
        assertEquals(id, uuidOrNull("c1000000-0000-4000-8000-00000000000" + "1")?.uuidString)
    }
}
