package app.dadsaga.presentation.home

import java.util.UUID

/** Home's actions, recorded for the screen's device tests. */
internal class RecordingHomeActions : HomeActions {
    val chosen = mutableListOf<UUID>()
    var retries = 0
    val cards = mutableListOf<String>()
    var dismissals = 0
    var completions = 0
    var defeats = 0
    val situational = mutableListOf<Boolean>()

    override fun retry() {
        retries += 1
    }

    override fun selectChild(id: UUID) {
        chosen += id
    }

    override fun onForeground() = Unit

    override fun selectCard(id: String) {
        cards += id
    }

    override fun dismissSheet() {
        dismissals += 1
    }

    override fun completeSelectedQuest() {
        completions += 1
    }

    override fun defeatSelectedBoss() {
        defeats += 1
    }

    override fun setSituationalOpen(open: Boolean) {
        situational += open
    }
}
