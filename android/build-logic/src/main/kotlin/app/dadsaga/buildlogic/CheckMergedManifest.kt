package app.dadsaga.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/** Checks the release build's merged manifest and the backup rules against [ManifestRules] and [BackupRules]. */
abstract class CheckMergedManifest : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val allowList: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val dataExtractionRules: RegularFileProperty

    /** Every file named like the backup rules, in any module's sources. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val backupRulesFiles: ConfigurableFileCollection

    @get:Internal
    abstract val gradleRoot: DirectoryProperty

    @TaskAction
    fun check() {
        val violations =
            ManifestRules.violations(
                mergedManifest.get().asFile.readText(),
                allowList.get().asFile.readText(),
            ) + BackupRules.violations(dataExtractionRules.get().asFile.readText()) +
                BackupRules.copyViolations(backupRulesFiles.files.map { it.relativeTo(gradleRoot.get().asFile).path })
        if (violations.isNotEmpty()) {
            throw GradleException(
                (listOf("The merged manifest breaks the privacy rules (ADR-0083 §7, ADR-0084 §6):") + violations)
                    .joinToString("\n  "),
            )
        }
    }
}
