package app.dadsaga.buildlogic

import org.gradle.api.GradleException

/**
 * Where `androidx.sqlite:sqlite-bundled-jvm` keeps SQLite's library for the machine the tests run on (ADR-0088 §8):
 * `natives/<folder>/<fileName>`, as its own JVM loader names them. The unit tests load that file through the Android
 * driver's two path properties, so they run the SQLite the phone runs.
 */
object HostSqlite {
    /** The Android driver's properties: when both are set it `System.load`s that file instead of `loadLibrary`. */
    const val PATH_PROPERTY = "androidx.sqlite.driver.bundled.path"
    const val NAME_PROPERTY = "androidx.sqlite.driver.bundled.name"

    /**
     * The library's path in the jar for the machine Gradle runs on, which also runs the tests' JVM (the toolchain's
     * JDK is the host's).
     */
    fun pathInJar(
        osName: String = System.getProperty("os.name"),
        osArch: String = System.getProperty("os.arch"),
    ): String = "natives/${folder(osName, osArch)}/${fileName(osName)}"

    /** `linux_x64`, `linux_arm64` or `osx_arm64`: the hosts CI and the Mac run on, and the jar has. */
    fun folder(
        osName: String,
        osArch: String,
    ): String {
        val os = os(osName)
        val arch =
            when (osArch.lowercase()) {
                "amd64", "x86_64" -> "x64"
                "aarch64", "arm64" -> "arm64"
                else -> throw unsupported(osName, osArch)
            }
        if (os == "osx" && arch == "x64") throw unsupported(osName, osArch)
        return "${os}_$arch"
    }

    fun fileName(osName: String = System.getProperty("os.name")): String =
        when (os(osName)) {
            "osx" -> "libsqliteJni.dylib"
            else -> "libsqliteJni.so"
        }

    private fun os(osName: String): String {
        val name = osName.lowercase()
        return when {
            name.startsWith("linux") -> "linux"
            name.startsWith("mac") -> "osx"
            else -> throw unsupported(osName, null)
        }
    }

    private fun unsupported(
        osName: String,
        osArch: String?,
    ) = GradleException(
        "The tests' SQLite has no build for ${listOfNotNull(osName, osArch).joinToString(" ")}: " +
            "sqlite-bundled-jvm carries Linux x64 and arm64, and macOS arm64 (ADR-0088 §8).",
    )
}
