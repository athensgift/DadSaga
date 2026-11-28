package app.dadsaga.buildlogic

import org.w3c.dom.Document
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

private fun parseXml(xml: String): Document {
    val factory = DocumentBuilderFactory.newInstance()
    factory.isNamespaceAware = true
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    return factory.newDocumentBuilder().parse(xml.byteInputStream())
}

private fun Element.descendants(): List<Element> {
    val all = getElementsByTagName("*")
    return (0 until all.length).map { all.item(it) as Element }
}

private fun Element.androidAttribute(name: String): String? =
    getAttributeNS(ANDROID_NAMESPACE, name).takeIf { hasAttributeNS(ANDROID_NAMESPACE, name) }

/**
 * What the merged manifest of the release build may hold (ADR-0083 §7, ADR-0084 §6): only the permissions and
 * components in the allow-list, never the internet permission and never a Google service.
 */
object ManifestRules {
    const val INTERNET = "android.permission.INTERNET"

    /** Play services, Firebase, ML Kit and Play Core: no allow-list line lifts these. */
    val deniedPrefixes =
        listOf(
            "com.google.android.gms",
            "com.google.firebase",
            "com.google.mlkit",
            "com.google.android.play.core",
        )

    private val permissionTags = setOf("uses-permission", "uses-permission-sdk-23")
    private val componentTags = setOf("activity", "activity-alias", "service", "receiver", "provider")

    fun violations(
        mergedManifest: String,
        allowList: String,
    ): List<String> {
        val manifest = parseXml(mergedManifest).documentElement
        val elements = manifest.descendants()
        val denied = elements.mapNotNull(::denial).distinct()

        val allowed = allowListEntries(allowList)
        val present = elements.mapNotNull(::entry).toSet()
        val unlisted =
            (present - allowed).sorted().map {
                "\"$it\" is in the merged manifest but not in manifest-allowlist.txt. Adding it also changes " +
                    "docs/play/data-safety.md and both privacy pages (ADR-0083 §7)."
            }
        val stale =
            (allowed - present).sorted().map {
                "\"$it\" is in manifest-allowlist.txt but the merged manifest no longer has it: remove the line."
            }
        val backup =
            listOfNotNull(
                "<application> has no android:dataExtractionRules, so cloud backup is on (ADR-0084 §4)."
                    .takeIf { elements.none(::hasBackupRules) },
            )
        return denied + unlisted + stale + backup
    }

    fun allowListEntries(allowList: String): Set<String> =
        allowList
            .lineSequence()
            .map {
                it
                    .substringBefore('#')
                    .trim()
                    .split(Regex("\\s+"))
                    .joinToString(" ")
            }.filter { it.isNotEmpty() }
            .toSet()

    private fun hasBackupRules(element: Element): Boolean =
        element.tagName == "application" && element.androidAttribute("dataExtractionRules") != null

    private fun denial(element: Element): String? {
        val name = element.androidAttribute("name") ?: return null
        return when {
            element.tagName in permissionTags && name == INTERNET -> {
                "The merged manifest asks for $INTERNET. The app has no internet permission (ADR-0004, ADR-0084 §6)."
            }

            deniedPrefixes.any { name == it || name.startsWith("$it.") } -> {
                "The merged manifest has <${element.tagName}> $name. The app links no Google service (ADR-0084 §6)."
            }

            else -> {
                null
            }
        }
    }

    private fun entry(element: Element): String? {
        val name = element.androidAttribute("name") ?: return null
        return when (element.tagName) {
            in permissionTags -> "permission $name"
            in componentTags -> "${element.tagName} $name exported=${element.androidAttribute("exported") == "true"}"
            else -> null
        }
    }
}

/** `data_extraction_rules.xml`: nothing in cloud backup, and device-to-device transfer left as the system does it. */
object BackupRules {
    val domains =
        listOf(
            "root",
            "file",
            "database",
            "sharedpref",
            "external",
            "device_root",
            "device_file",
            "device_database",
            "device_sharedpref",
        )

    fun violations(dataExtractionRules: String): List<String> {
        val root = parseXml(dataExtractionRules).documentElement
        val sections = root.descendants()
        val cloud =
            sections.filter { it.tagName == "cloud-backup" }.flatMap { it.descendants() }
        val excluded =
            cloud
                .filter { it.tagName == "exclude" && it.getAttribute("path") == "." }
                .map { it.getAttribute("domain") }
                .toSet()
        return listOfNotNull(
            "The root element is <${root.tagName}>, not <data-extraction-rules>."
                .takeIf { root.tagName != "data-extraction-rules" },
            "<cloud-backup> has an <include>: nothing goes to cloud backup (ADR-0084 §4)."
                .takeIf { cloud.any { it.tagName == "include" } },
            "<device-transfer> narrows the device-to-device transfer, which is left on (ADR-0084 §4)."
                .takeIf { sections.any { it.tagName == "device-transfer" } },
        ) +
            (domains - excluded).map {
                "<cloud-backup> doesn't exclude the whole \"$it\" domain (<exclude domain=\"$it\" path=\".\"/>)."
            }
    }
}
