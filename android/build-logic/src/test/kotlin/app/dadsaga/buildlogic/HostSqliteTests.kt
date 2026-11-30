package app.dadsaga.buildlogic

import org.gradle.api.GradleException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Where the tests' SQLite is found in `sqlite-bundled-jvm`, for the hosts CI and the Mac run on (ADR-0088 §8). */
class HostSqliteTests {
    @Test
    fun `given CI's Linux, when finding the tests' SQLite, then it is the x64 shared library`() {
        assertEquals("linux_x64", HostSqlite.folder("Linux", "amd64"))
        assertEquals("libsqliteJni.so", HostSqlite.fileName("Linux"))
    }

    @Test
    fun `given Linux on arm, when finding the tests' SQLite, then it is the arm64 shared library`() {
        assertEquals("linux_arm64", HostSqlite.folder("Linux", "aarch64"))
    }

    @Test
    fun `given the Mac, when finding the tests' SQLite, then it is the arm64 dylib`() {
        assertEquals("osx_arm64", HostSqlite.folder("Mac OS X", "aarch64"))
        assertEquals("libsqliteJni.dylib", HostSqlite.fileName("Mac OS X"))
    }

    @Test
    fun `given a host, when finding the tests' SQLite in the jar, then the path is its folder and file`() {
        assertEquals("natives/linux_x64/libsqliteJni.so", HostSqlite.pathInJar("Linux", "amd64"))
        assertEquals("natives/osx_arm64/libsqliteJni.dylib", HostSqlite.pathInJar("Mac OS X", "aarch64"))
    }

    @Test
    fun `given androidx sqlite resolved at another version than the catalog's, when checking, then those are named`() {
        val resolved = setOf("sqlite:2.8.0", "sqlite-bundled:2.8.0", "sqlite-framework:2.7.1")

        assertEquals(listOf("sqlite-bundled:2.8.0", "sqlite:2.8.0"), SqliteVersions.mismatches("2.7.1", resolved))
        assertEquals(emptyList<String>(), SqliteVersions.mismatches("2.8.0", setOf("sqlite:2.8.0")))
    }

    @Test
    fun `given an Intel Mac or another system, when finding the tests' SQLite, then it is refused with a message`() {
        assertThrows<GradleException> { HostSqlite.folder("Mac OS X", "x86_64") }
        assertThrows<GradleException> { HostSqlite.folder("Windows 11", "amd64") }
        assertThrows<GradleException> { HostSqlite.fileName("FreeBSD") }
    }
}
