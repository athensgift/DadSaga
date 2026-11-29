package app.dadsaga.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Assumptions
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.isRegularFile
import kotlin.io.path.name
import kotlin.io.path.readText

/** `contract/`, found through the system properties the `dadsaga.contract-replay` convention sets on the tests. */
internal object Contract {
    val directory: Path = Path.of(property("dadsaga.contract.directory"))

    /** `android/contract-pending.json`. */
    val pendingList: Path = Path.of(property("dadsaga.contract.pending"))

    fun file(path: String): Path = directory.resolve(path)

    fun text(path: String): String = file(path).readText(Charsets.UTF_8)

    /** Every file under `contract/`, by its path from there, sorted. Dot-files, such as Finder's, aren't its. */
    fun files(): List<String> =
        Files.walk(directory).use { paths ->
            paths
                .filter { it.isRegularFile() && !it.name.startsWith(".") }
                .map { directory.relativize(it).joinToString("/") }
                .toList()
                .sorted()
        }

    private fun property(name: String): String =
        System.getProperty(name) ?: error("$name is not set: the module must apply dadsaga.contract-replay.")
}

/**
 * How a replay reads `android/contract-pending.json` (ADR-0083 §6). A golden is named as the list names it, by its
 * path from the repository's root: `contract/content/catalog.json`. An invalid case is named by its
 * `expected.json`, a valid one by its folder.
 */
internal object ContractReplay {
    const val CATALOG = "contract/content/catalog.json"
    const val CALENDAR_DAY = "contract/rules/calendar-day.json"
    const val CHILD_AGE = "contract/rules/child-age.json"
    const val WEEKS = "contract/rules/weeks.json"
    const val FAMILY_FACTS = "contract/rules/family-facts.json"
    const val UNLOCK_RULES = "contract/rules/unlock-rules.json"
    const val WEEKLY_QUEST = "contract/rules/weekly-quest.json"
    const val TIMELINE = "contract/rules/timeline.json"
    const val FAMILY_MOMENTS = "contract/rules/family-moments.json"
    const val PROFILE_RULES = "contract/rules/profile-rules.json"
    const val FAMILY_EDITS = "contract/rules/family-edits.json"
    const val DAD_PROGRESS = "contract/rules/dad-progress.json"
    const val SKILL_GROWTH = "contract/rules/skill-growth.json"
    const val DAD_STANDING = "contract/rules/dad-standing.json"
    const val GEAR_RULES = "contract/rules/gear-rules.json"
    const val WEEKLY_REMINDER = "contract/rules/weekly-reminder.json"
    const val SAGA_COPY_RULES = "contract/rules/saga-copy-rules.json"
    const val SCREEN_QUERIES = "contract/rules/screen-queries.json"
    const val SMOKE_SCREEN_QUERIES = "contract/smoke/screen-queries.json"
    const val LINKS = "contract/links.json"

    /**
     * Read by `:designsystem:generateDesignTokens` in every build, not replayed by a test, so never pending: a build
     * that can't read it fails (ADR-0086 §3). The root `check` names that task.
     */
    const val DESIGN_TOKENS = "contract/design-tokens.json"
    val readByTheBuild = setOf(DESIGN_TOKENS)

    /** The recorded files a Kotlin test replays, outside the cases. `ContractCoverageTests` reads it. */
    val replayedFiles =
        setOf(
            CATALOG,
            CALENDAR_DAY,
            CHILD_AGE,
            WEEKS,
            FAMILY_FACTS,
            UNLOCK_RULES,
            WEEKLY_QUEST,
            TIMELINE,
            FAMILY_MOMENTS,
            PROFILE_RULES,
            FAMILY_EDITS,
            DAD_PROGRESS,
            SKILL_GROWTH,
            DAD_STANDING,
            GEAR_RULES,
            WEEKLY_REMINDER,
            SAGA_COPY_RULES,
            SCREEN_QUERIES,
            SMOKE_SCREEN_QUERIES,
            LINKS,
        )

    enum class Outcome { PASSED, FAILED, PENDING, NO_LONGER_PENDING }

    /** The goldens the list names. */
    fun pending(json: String = Contract.pendingList.readText(Charsets.UTF_8)): Set<String> =
        Json
            .parseToJsonElement(json)
            .jsonArray
            .map {
                it.jsonObject
                    .getValue("golden")
                    .jsonPrimitive.content
            }.toSet()

    fun exists(golden: String): Boolean = Contract.directory.resolveSibling(golden).exists()

    /**
     * - a listed golden that fails is pending;
     * - a listed golden that passes fails until it leaves the list;
     * - an unlisted golden that fails fails.
     */
    fun outcome(
        listed: Boolean,
        failed: Boolean,
    ): Outcome =
        when {
            listed && failed -> Outcome.PENDING
            listed -> Outcome.NO_LONGER_PENDING
            failed -> Outcome.FAILED
            else -> Outcome.PASSED
        }

    /** Runs [replay] of [golden] and reads its result against the pending list. A pending replay shows as skipped. */
    fun check(
        golden: String,
        pending: Set<String> = pending(),
        replay: () -> Unit,
    ) {
        val failure = runCatching(replay).exceptionOrNull()
        when (outcome(listed = golden in pending, failed = failure != null)) {
            Outcome.PASSED -> {
                Unit
            }

            Outcome.FAILED -> {
                throw checkNotNull(failure)
            }

            Outcome.PENDING -> {
                Assumptions.abort<Unit>("$golden is pending in contract-pending.json: ${failure?.message}")
            }

            Outcome.NO_LONGER_PENDING -> {
                fail<Unit>("contract-pending.json lists $golden, and its replay passes: remove it from the list.")
            }
        }
    }
}
