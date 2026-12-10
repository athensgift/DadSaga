package app.dadsaga.buildlogic

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ManifestRulesTests {
    private fun manifest(
        permissions: String = "",
        application: String = "",
        backup: String = """android:dataExtractionRules="@xml/data_extraction_rules"""",
    ) = """
        <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.dadsaga">
            $permissions
            <application android:label="DadSaga" $backup>
                $application
            </application>
        </manifest>
        """.trimIndent()

    private val notifications = """<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>"""
    private val internet = """<uses-permission android:name="android.permission.INTERNET"/>"""

    @Test
    fun `given a manifest with no permission or component and an empty list, when checked, then nothing is reported`() {
        assertEquals(emptyList<String>(), ManifestRules.violations(manifest(), "# nothing yet\n"))
    }

    @Test
    fun `given a listed permission and a listed component, when checked, then nothing is reported`() {
        val merged =
            manifest(
                permissions = notifications,
                application = """<activity android:name="app.dadsaga.MainActivity" android:exported="true"/>""",
            )
        val allowList =
            """
            permission android.permission.POST_NOTIFICATIONS   # the weekly note
            activity  app.dadsaga.MainActivity exported=true   # the launcher
            """.trimIndent()

        assertEquals(emptyList<String>(), ManifestRules.violations(merged, allowList))
    }

    private fun linkFilter(category: String) =
        manifest(
            application =
                """
                <activity android:name="app.dadsaga.MainActivity" android:exported="true">
                    <intent-filter>
                        <action android:name="android.intent.action.VIEW"/>
                        <category android:name="android.intent.category.$category"/>
                        <data android:scheme="dadsaga"/>
                        <data android:host="quest"/>
                        <data android:host="child"/>
                    </intent-filter>
                </activity>
                """.trimIndent(),
        )

    private val twoLinks =
        """
        activity app.dadsaga.MainActivity exported=true
        link dadsaga://quest browsable=false
        link dadsaga://child browsable=false
        """.trimIndent()

    @Test
    fun `given links, when each is listed, then nothing is reported, and an unlisted or a stale one is`() {
        assertEquals(emptyList<String>(), ManifestRules.violations(linkFilter("DEFAULT"), twoLinks))

        val other = twoLinks.replace("//child", "//boss")
        val violations = ManifestRules.violations(linkFilter("DEFAULT"), other)
        assertEquals(2, violations.size)
        assertTrue(violations.any { it.contains("link dadsaga://child") && it.contains("not in manifest-allowlist") })
        assertTrue(violations.any { it.contains("link dadsaga://boss") && it.contains("remove the line") })
    }

    @Test
    fun `given a filter for a type of file, when it isn't listed, then it is reported`() {
        val filter = """<intent-filter><data android:mimeType="application/zip"/></intent-filter>"""
        val activity = """<activity android:name="app.dadsaga.A" android:exported="true">$filter</activity>"""

        val violations =
            ManifestRules.violations(
                manifest(application = activity),
                "activity app.dadsaga.A exported=true",
            )

        assertTrue(violations.single().contains("opens application/zip browsable=false"))
    }

    @Test
    fun `given links a web page can send, when listed as not browsable, then they are reported`() {
        val violations = ManifestRules.violations(linkFilter("BROWSABLE"), twoLinks)

        assertTrue(violations.any { it.contains("link dadsaga://quest browsable=true") })
    }

    @Test
    fun `given the internet permission, when checked, then it is refused`() {
        val violations = ManifestRules.violations(manifest(permissions = internet), "")

        assertTrue(violations.any { it.contains("no internet permission") })
    }

    @Test
    fun `given the internet permission in the allow-list, when checked, then it is still refused`() {
        val violations =
            ManifestRules.violations(manifest(permissions = internet), "permission android.permission.INTERNET")

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("no internet permission"))
    }

    @Test
    fun `given the internet permission asked for from API 23, when checked, then it is refused`() {
        val merged = manifest(permissions = """<uses-permission-sdk-23 android:name="android.permission.INTERNET"/>""")

        assertTrue(ManifestRules.violations(merged, "").any { it.contains("no internet permission") })
    }

    @Test
    fun `given a Play services component in the allow-list, when checked, then it is still refused`() {
        val name = "com.google.android.gms.common.api.GoogleApiActivity"
        val merged = manifest(application = """<activity android:name="$name" android:exported="false"/>""")

        val violations = ManifestRules.violations(merged, "activity $name exported=false")

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("no Google service"))
    }

    @Test
    fun `given Play services meta-data, when checked, then it is refused`() {
        val merged =
            manifest(application = """<meta-data android:name="com.google.android.gms.version" android:value="1"/>""")

        assertEquals(1, ManifestRules.violations(merged, "").size)
    }

    @Test
    fun `given a Firebase, ML Kit or Play Core component, when checked, then each is refused`() {
        listOf(
            "com.google.firebase.provider.FirebaseInitProvider",
            "com.google.mlkit.common.internal.MlKitInitProvider",
            "com.google.android.play.core.common.PlayCoreDialogWrapperActivity",
        ).forEach { name ->
            val merged = manifest(application = """<provider android:name="$name" android:exported="false"/>""")

            assertTrue(ManifestRules.violations(merged, "").any { it.contains("no Google service") }, name)
        }
    }

    @Test
    fun `given a name that only starts like a denied one, when checked, then it is not refused`() {
        val merged = manifest(application = """<meta-data android:name="com.google.android.gmsx" android:value="1"/>""")

        assertEquals(emptyList<String>(), ManifestRules.violations(merged, ""))
    }

    @Test
    fun `given a receiver a library merged in, when checked, then it is reported as unlisted`() {
        val receiver = """<receiver android:name="androidx.work.impl.Receiver" android:exported="false"/>"""
        val merged = manifest(application = receiver)

        val violations = ManifestRules.violations(merged, "")

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("receiver androidx.work.impl.Receiver exported=false"))
        assertTrue(violations.single().contains("data-safety.md"))
    }

    @Test
    fun `given a component listed as not exported that is exported, when checked, then both are reported`() {
        val merged = manifest(application = """<service android:name="app.dadsaga.S" android:exported="true"/>""")

        assertEquals(2, ManifestRules.violations(merged, "service app.dadsaga.S exported=false").size)
    }

    @Test
    fun `given a component with no exported attribute, when checked, then it counts as not exported`() {
        val merged = manifest(application = """<service android:name="app.dadsaga.S"/>""")

        assertEquals(emptyList<String>(), ManifestRules.violations(merged, "service app.dadsaga.S exported=false"))
    }

    @Test
    fun `given a line the manifest no longer has, when checked, then it is reported as stale`() {
        val violations = ManifestRules.violations(manifest(), "permission android.permission.POST_NOTIFICATIONS")

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("remove the line"))
    }

    @Test
    fun `given the internet permission off the allow-list, when checked, then it is refused once`() {
        assertEquals(1, ManifestRules.violations(manifest(permissions = internet), "").size)
    }

    @Test
    fun `given a permission the app declares and a package it may see, when checked, then each needs its line`() {
        val merged =
            manifest(
                permissions =
                    """
                    <permission android:name="app.dadsaga.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"/>
                    <queries>
                        <package android:name="com.whatsapp"/>
                        <intent><action android:name="android.intent.action.SEND"/></intent>
                    </queries>
                    """.trimIndent(),
                application =
                    """
                    <activity android:name="app.dadsaga.A" android:exported="true">
                        <intent-filter><action android:name="android.intent.action.MAIN"/></intent-filter>
                    </activity>
                    """.trimIndent(),
            )
        val allowList =
            """
            defines-permission app.dadsaga.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
            queries com.whatsapp
            queries android.intent.action.SEND
            activity app.dadsaga.A exported=true
            """.trimIndent()

        assertEquals(3, ManifestRules.violations(merged, "activity app.dadsaga.A exported=true").size)
        assertEquals(emptyList<String>(), ManifestRules.violations(merged, allowList))
    }

    private val startup =
        """
        <provider android:name="androidx.startup.InitializationProvider" android:exported="false"
            android:authorities="app.dadsaga.androidx-startup">
            <meta-data android:name="androidx.lifecycle.ProcessLifecycleInitializer" android:value="androidx.startup"/>
        </provider>
        <uses-library android:name="androidx.window.extensions" android:required="false"/>
        <uses-library android:name="androidx.window.sidecar"/>
        <uses-native-library android:name="libOpenCL.so" android:required="false"/>
        """

    @Test
    fun `given start-up initializers and system libraries, when checked, then each needs its line (ADR-0092)`() {
        val violations = ManifestRules.violations(manifest(application = startup), "")

        assertEquals(
            listOf(
                "initializer androidx.lifecycle.ProcessLifecycleInitializer",
                "provider androidx.startup.InitializationProvider exported=false",
                "uses-library androidx.window.extensions required=false",
                "uses-library androidx.window.sidecar required=true",
                "uses-native-library libOpenCL.so required=false",
            ),
            violations.map { it.substringAfter('"').substringBefore('"') },
        )
    }

    @Test
    fun `given listed initializers and system libraries, when checked, then nothing is reported`() {
        val allowList =
            """
            provider androidx.startup.InitializationProvider exported=false
            initializer androidx.lifecycle.ProcessLifecycleInitializer
            uses-library androidx.window.extensions required=false
            uses-library androidx.window.sidecar required=true
            uses-native-library libOpenCL.so required=false
            """.trimIndent()

        assertEquals(emptyList<String>(), ManifestRules.violations(manifest(application = startup), allowList))
    }

    @Test
    fun `given an initializer removed from the manifest, when its line stays, then it is reported as stale`() {
        val allowList = "initializer androidx.emoji2.text.EmojiCompatInitializer"

        val violations = ManifestRules.violations(manifest(), allowList)

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("no longer has it"))
    }

    @Test
    fun `given meta-data that is not a start-up initializer, when checked, then it needs no line`() {
        val merged =
            manifest(
                application =
                    """
                    <activity android:name="app.dadsaga.MainActivity" android:exported="false">
                        <meta-data android:name="some.Key" android:value="androidx.startup"/>
                    </activity>
                    <meta-data android:name="other.Key" android:value="x"/>
                    """,
            )

        assertEquals(
            emptyList<String>(),
            ManifestRules.violations(merged, "activity app.dadsaga.MainActivity exported=false"),
        )
    }

    @Test
    fun `given another file as the data extraction rules, when checked, then it is reported`() {
        val violations =
            ManifestRules.violations(manifest(backup = """android:dataExtractionRules="@xml/other_rules""""), "")

        assertEquals(1, violations.size)
    }

    @Test
    fun `given a backup agent, when checked, then it is reported`() {
        val backup =
            """android:dataExtractionRules="@xml/data_extraction_rules" android:backupAgent="app.dadsaga.Agent""""

        val violations = ManifestRules.violations(manifest(backup = backup), "")

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("backupAgent"))
    }

    @Test
    fun `given an application without data extraction rules, when checked, then it is reported`() {
        val violations = ManifestRules.violations(manifest(backup = ""), "")

        assertEquals(1, violations.size)
        assertTrue(violations.single().contains("dataExtractionRules"))
    }
}
