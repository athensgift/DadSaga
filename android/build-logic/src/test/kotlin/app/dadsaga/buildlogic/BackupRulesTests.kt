package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class BackupRulesTests {
    private fun rules(
        domains: List<String> = BackupRules.domains,
        extra: String = "",
        after: String = "",
    ) = """
        <data-extraction-rules>
            <cloud-backup>
                ${domains.joinToString("\n") { """<exclude domain="$it" path="."/>""" }}
                $extra
            </cloud-backup>
            $after
        </data-extraction-rules>
        """.trimIndent()

    @Test
    fun `given every domain excluded from cloud backup, when checked, then nothing is reported`() {
        assertEquals(emptyList<String>(), BackupRules.violations(rules()))
    }

    @Test
    fun `given the app's own rules, when checked, then nothing is reported`() {
        val file = File("../app/src/main/res/xml/data_extraction_rules.xml")

        assertEquals(emptyList<String>(), BackupRules.violations(file.readText()))
    }

    @Test
    fun `given a domain left in cloud backup, when checked, then it is reported`() {
        val violations = BackupRules.violations(rules(domains = BackupRules.domains - "database"))

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("\"database\""))
    }

    @Test
    fun `given a domain with only one file excluded, when checked, then it is reported`() {
        val violations =
            BackupRules.violations(
                rules(
                    domains = BackupRules.domains - "file",
                    extra = """<exclude domain="file" path="MomentPhotos"/>""",
                ),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `given an include in cloud backup, when checked, then it is reported`() {
        val violations = BackupRules.violations(rules(extra = """<include domain="sharedpref" path="."/>"""))

        assertEquals(1, violations.size)
    }

    @Test
    fun `given no cloud backup section, when checked, then every domain is reported`() {
        assertEquals(BackupRules.domains.size, BackupRules.violations("<data-extraction-rules/>").size)
    }

    @Test
    fun `given only the app's own rules file among the sources, when checked, then nothing is reported`() {
        val sources =
            listOf(
                BackupRules.CHECKED_FILE,
                "app/src/main/res/xml/shortcuts.xml",
                "app/src/main/assets/data_extraction_rules.xml",
            )

        assertEquals(emptyList<String>(), BackupRules.copyViolations(sources))
    }

    @Test
    fun `given a copy in a build type, a qualified folder or a library, when checked, then each is reported`() {
        val copies =
            listOf(
                "app/src/release/res/xml/data_extraction_rules.xml",
                "app/src/main/res/xml-v33/data_extraction_rules.xml",
                "data/src/main/res/xml/data_extraction_rules.xml",
                "data/src/main/res/xml-v33/data_extraction_rules.xml",
                "widget\\src\\main\\res\\xml\\data_extraction_rules.xml",
            )

        assertEquals(copies.size, BackupRules.copyViolations(copies + BackupRules.CHECKED_FILE).size)
    }

    @Test
    fun `given a device transfer section, when checked, then it is reported`() {
        val violations =
            BackupRules.violations(
                rules(after = """<device-transfer><exclude domain="file" path="."/></device-transfer>"""),
            )

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("device-transfer"))
    }
}
