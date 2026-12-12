package app.dadsaga.buildlogic

import groovy.json.JsonException
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * `android/contract-pending.json` (ADR-0083 §6): the goldens a rule change recorded again before its Kotlin port, each
 * as `{"golden": "contract/<path>", "pullRequest": <number>}`, the path from the repository's root. The Kotlin replay
 * reads the same list when the contract arrives.
 */
object ContractPending {
    /** The branches an Android build ships from (`docs/RELEASE.md`). */
    private val RELEASE_BRANCHES = listOf("release/android/", "hotfix/android/")
    private const val ENTRY_FORMAT = "{\"golden\": \"contract/<path>\", \"pullRequest\": <number>}"

    /**
     * [ref] is `GITHUB_REF` and [headRef] is `GITHUB_HEAD_REF`: true on a push to an Android release or hotfix branch,
     * and on its pull request into `develop`.
     */
    fun isAndroidRelease(
        ref: String?,
        headRef: String?,
    ): Boolean =
        RELEASE_BRANCHES.any { ref.orEmpty().startsWith("refs/heads/$it") || headRef.orEmpty().startsWith(it) }

    /** The list's problems; when [releasing], a list that isn't empty is one. */
    fun violations(
        json: String,
        releasing: Boolean,
    ): List<String> {
        val entries = parsedList(json) ?: return listOf("contract-pending.json must be a JSON array.")

        val malformed =
            entries.withIndex().filterNot { isEntry(it.value) }.map {
                "contract-pending.json entry ${it.index} must be $ENTRY_FORMAT."
            }
        val goldens = entries.filter(::isEntry).map { (it as Map<*, *>)["golden"] as String }
        val repeated =
            goldens.groupingBy { it }.eachCount().filterValues { it > 1 }.keys.map {
                "contract-pending.json lists $it more than once."
            }
        val gate =
            listOfNotNull(
                "An Android release can't ship while contract-pending.json lists goldens: ${goldens.joinToString()}."
                    .takeIf { releasing && entries.isNotEmpty() },
            )
        return malformed + repeated + gate
    }

    private fun parsedList(json: String): List<*>? =
        try {
            json.takeIf { it.isNotBlank() }?.let { JsonSlurper().parseText(it) as? List<*> }
        } catch (_: JsonException) {
            null
        }

    private fun isEntry(value: Any?): Boolean {
        val entry = value as? Map<*, *> ?: return false
        val golden = entry["golden"]
        val pullRequest = entry["pullRequest"]
        return entry.keys == setOf("golden", "pullRequest") &&
            golden is String &&
            golden.startsWith("contract/") &&
            pullRequest is Int &&
            pullRequest > 0
    }
}

/**
 * Checks the list; when [releasing] is true, a list that isn't empty fails it. The root's `check` sets it on an Android
 * release or hotfix branch; the app's release bundle sets it whenever the bundle is signed for Play or built on one.
 */
abstract class CheckContractPending : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val pendingList: RegularFileProperty

    @get:Input
    abstract val releasing: Property<Boolean>

    @TaskAction
    fun check() {
        val violations = ContractPending.violations(pendingList.get().asFile.readText(), releasing.get())
        if (violations.isNotEmpty()) {
            throw GradleException(
                (listOf("The contract's pending list (ADR-0083 §6):") + violations).joinToString("\n  "),
            )
        }
    }
}
