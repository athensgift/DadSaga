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
 * What the merged manifest of the release build may hold (ADR-0083 §7, ADR-0084 §6, ADR-0092 §2): only the
 * permissions, components, links, package queries, start-up initializers and system libraries (`<uses-library>`,
 * `<uses-native-library>`) in the allow-list, never the internet permission and never a Google service. Its backup is
 * the app's own rules file and nothing else (ADR-0084 §4).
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

    private const val NO_BACKUP_RULES =
        "<application> must have android:dataExtractionRules=\"${BackupRules.RESOURCE}\", " +
            "the file that keeps everything out of cloud backup (ADR-0084 §4)."
    private const val BACKUP_AGENT =
        "<application> has android:backupAgent: an agent backs up what the rules file can't see (ADR-0084 §4)."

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
        val present = (elements.mapNotNull(::entry) + elements.flatMap(::links)).toSet()
        val unlisted =
            (present - allowed - "permission $INTERNET").sorted().map {
                "\"$it\" is in the merged manifest but not in manifest-allowlist.txt. Adding it also changes " +
                    "docs/play/data-safety.md, and both privacy pages when something they say stops being true or " +
                    "complete (ADR-0083 §7, ADR-0115)."
            }
        val stale =
            (allowed - present).sorted().map {
                "\"$it\" is in manifest-allowlist.txt but the merged manifest no longer has it: remove the line."
            }
        val application = elements.filter { it.tagName == "application" }
        val backup =
            listOfNotNull(
                NO_BACKUP_RULES.takeIf { application.none(::hasBackupRules) },
                BACKUP_AGENT.takeIf { application.any { it.androidAttribute("backupAgent") != null } },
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

    private fun hasBackupRules(application: Element): Boolean =
        application.androidAttribute("dataExtractionRules") == BackupRules.RESOURCE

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
            in permissionTags -> {
                "permission $name"
            }

            in componentTags -> {
                "${element.tagName} $name exported=${element.androidAttribute("exported") == "true"}"
            }

            "permission" -> {
                "defines-permission $name"
            }

            "package", "action" -> {
                "queries $name".takeIf { element.isInside("queries") }
            }

            "meta-data" -> {
                "initializer $name".takeIf { element.isStartupInitializer() }
            }

            "uses-library", "uses-native-library" -> {
                "${element.tagName} $name required=${element.androidAttribute("required") != "false"}"
            }

            else -> {
                null
            }
        }
    }

    /**
     * The URLs an `<intent-filter>` takes (ADR-0113 §2): Android matches any of its schemes with any of its hosts,
     * whichever `<data>` each is in; and the types of file it opens. With BROWSABLE a browser can send them too.
     */
    private fun links(element: Element): List<String> {
        if (element.tagName != "intent-filter") return emptyList()
        val inside = element.descendants()
        val data = inside.filter { it.tagName == "data" }
        val hosts = data.mapNotNull { it.androidAttribute("host") }.ifEmpty { listOf("*") }
        val isBrowsable = inside.any { it.tagName == "category" && it.androidAttribute("name") == BROWSABLE }
        val urls = data.mapNotNull { it.androidAttribute("scheme") }.flatMap { scheme -> hosts.map { "$scheme://$it" } }
        val types = data.mapNotNull { it.androidAttribute("mimeType") }
        return urls.map { "link $it browsable=$isBrowsable" } + types.map { "opens $it browsable=$isBrowsable" }
    }

    private const val BROWSABLE = "android.intent.category.BROWSABLE"

    /** Code a library runs at start-up: a `<meta-data>` valued `androidx.startup` inside its provider (ADR-0092 §2). */
    private fun Element.isStartupInitializer(): Boolean {
        val provider = parentNode as? Element ?: return false
        return androidAttribute("value") == STARTUP && provider.tagName == "provider" &&
            provider.androidAttribute("name") == STARTUP_PROVIDER
    }

    private const val STARTUP = "androidx.startup"
    private const val STARTUP_PROVIDER = "androidx.startup.InitializationProvider"

    private fun Element.isInside(tag: String): Boolean =
        generateSequence(parentNode) { it.parentNode }.any { it.nodeName == tag }
}

/** `data_extraction_rules.xml`: nothing in cloud backup, and device-to-device transfer left as the system does it. */
object BackupRules {
    const val FILE_NAME = "data_extraction_rules"
    const val RESOURCE = "@xml/$FILE_NAME"

    /** The one file, from the Gradle root. */
    const val CHECKED_FILE = "app/src/main/res/xml/$FILE_NAME.xml"

    private val rulesFile = Regex("""(^|/)res/xml[^/]*/$FILE_NAME\.xml$""")

    /**
     * [sourceFiles] are paths from the Gradle root. A file of that name in a build type, in a qualified folder such
     * as `xml-v33`, or in a library module replaces the checked one in the app that ships. A third-party AAR could
     * still bring one: the allow-list review of each new library is what catches that.
     */
    fun copyViolations(sourceFiles: List<String>): List<String> =
        sourceFiles
            .map { it.replace('\\', '/') }
            .filter { rulesFile.containsMatchIn(it) && it != CHECKED_FILE }
            .map { "$it replaces the backup rules in the app that ships: keep the one file, $CHECKED_FILE." }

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
