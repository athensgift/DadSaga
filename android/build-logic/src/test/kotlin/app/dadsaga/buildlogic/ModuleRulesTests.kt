package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ModuleRulesTests {
    private fun onProject(path: String) = DeclaredDependency.OnProject("implementation", path)

    private fun onLibrary(
        module: String,
        test: Boolean = false,
    ) = DeclaredDependency.OnLibrary(if (test) "testImplementation" else "implementation", test, module)

    @Test
    fun `given every module with all it may depend on, when checked, then nothing is reported`() {
        ModuleRules.modules.forEach { (path, module) ->
            assertEquals(
                emptyList<String>(),
                ModuleRules.violations(path, module.kind, module.mayDependOn.map(::onProject)),
            )
        }
    }

    @Test
    fun `given the domain depending on the application, when checked, then it is reported`() {
        val violations = ModuleRules.violations(":domain", ModuleKind.PURE, listOf(onProject(":application")))

        assertEquals(listOf(":domain may not depend on :application (implementation)."), violations)
    }

    @Test
    fun `given the presentation depending on the data, when checked, then it is reported`() {
        val violations = ModuleRules.violations(":presentation", ModuleKind.ANDROID_LIBRARY, listOf(onProject(":data")))

        assertEquals(1, violations.size)
    }

    @Test
    fun `given a pure module with the standard library and coroutines, when checked, then nothing is reported`() {
        val declared = ModuleRules.pureMainLibraries.map { onLibrary(it) }

        assertEquals(emptyList<String>(), ModuleRules.violations(":domain", ModuleKind.PURE, declared))
    }

    @Test
    fun `given a pure module with another library, when checked, then it is reported`() {
        val violations =
            ModuleRules.violations(":application", ModuleKind.PURE, listOf(onLibrary("androidx.room:room-runtime")))

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("androidx.room:room-runtime"))
    }

    @Test
    fun `given a pure module with a test library in its main code, when checked, then it is reported`() {
        val junit = "org.junit.jupiter:junit-jupiter"

        assertEquals(1, ModuleRules.violations(":domain", ModuleKind.PURE, listOf(onLibrary(junit))).size)
        assertEquals(
            emptyList<String>(),
            ModuleRules.violations(":domain", ModuleKind.PURE, listOf(onLibrary(junit, test = true))),
        )
    }

    @Test
    fun `given a pure module depending on files, when checked, then it is reported`() {
        val violations =
            ModuleRules.violations(":domain", ModuleKind.PURE, listOf(DeclaredDependency.OnFiles("implementation")))

        assertEquals(1, violations.size)
    }

    @Test
    fun `given an Android module with any library, when checked, then nothing is reported`() {
        val declared = listOf(onLibrary("androidx.room:room-runtime"), DeclaredDependency.OnFiles("implementation"))

        assertEquals(emptyList<String>(), ModuleRules.violations(":data", ModuleKind.ANDROID_LIBRARY, declared))
    }

    @Test
    fun `given the domain applying an Android plugin, when checked, then it is reported`() {
        assertEquals(1, ModuleRules.violations(":domain", ModuleKind.ANDROID_LIBRARY, emptyList()).size)
    }

    @Test
    fun `given a module that applies no Kotlin or Android plugin, when checked, then it is reported`() {
        assertEquals(1, ModuleRules.violations(":domain", ModuleKind.NONE, emptyList()).size)
    }

    @Test
    fun `given a module the table lacks, when checked, then it is reported`() {
        assertEquals(1, ModuleRules.violations(":sync", ModuleKind.ANDROID_LIBRARY, emptyList()).size)
    }

    @Test
    fun `given the settings and the table listing different modules, when compared, then each is reported`() {
        val included = ModuleRules.modules.keys - ":widget" + ":sync"

        assertEquals(emptyList<String>(), ModuleRules.moduleListViolations(ModuleRules.modules.keys))
        assertEquals(2, ModuleRules.moduleListViolations(included).size)
    }

    @Test
    fun `given a module whose tests may use the contract's harness, when its tests use it, then nothing is reported`() {
        val declared =
            listOf("testImplementation", "testDebugImplementation", "androidTestImplementation")
                .map { DeclaredDependency.OnProject(it, ModuleRules.CONTRACT_REPLAY) }

        assertEquals(emptyList<String>(), ModuleRules.violations(":heroart", ModuleKind.ANDROID_LIBRARY, declared))
        assertEquals(emptyList<String>(), ModuleRules.violations(":data", ModuleKind.ANDROID_LIBRARY, declared))
    }

    @Test
    fun `given a module whose tests may use the contract's harness, when its main code uses it, then it is reported`() {
        val declared =
            listOf("implementation", "api", "debugImplementation")
                .map { DeclaredDependency.OnProject(it, ModuleRules.CONTRACT_REPLAY) }

        assertEquals(3, ModuleRules.violations(":heroart", ModuleKind.ANDROID_LIBRARY, declared).size)
    }

    @Test
    fun `given a module not allowed the contract's harness, when its tests use it, then it is reported`() {
        val declared = listOf(DeclaredDependency.OnProject("testImplementation", ModuleRules.CONTRACT_REPLAY))

        assertEquals(1, ModuleRules.violations(":presentation", ModuleKind.ANDROID_LIBRARY, declared).size)
    }

    @Test
    fun `given the contract's harness, when its main code uses JUnit and JSON, then nothing is reported`() {
        val declared =
            listOf(
                "org.junit:junit-bom",
                "org.junit.jupiter:junit-jupiter",
                "org.jetbrains.kotlinx:kotlinx-serialization-json",
            ).map { onLibrary(it) }

        assertEquals(
            emptyList<String>(),
            ModuleRules.violations(ModuleRules.CONTRACT_REPLAY, ModuleKind.PURE, declared),
        )
        assertEquals(1, ModuleRules.violations(":domain", ModuleKind.PURE, listOf(declared.last())).size)
    }

    @Test
    fun `given the contract's harness, when its main code uses another library, then it is reported`() {
        val violations =
            ModuleRules.violations(
                ModuleRules.CONTRACT_REPLAY,
                ModuleKind.PURE,
                listOf(onLibrary("androidx.room:room-runtime")),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `given each kind of declared dependency, when encoded and decoded, then it is the same`() {
        val declared =
            listOf(onProject(":domain"), onLibrary("a:b", test = true), DeclaredDependency.OnFiles("compileOnly"))

        assertEquals(declared, declared.map { DeclaredDependency.decode(it.encoded()) })
    }
}
