package app.dadsaga.presentation.home

import app.dadsaga.application.ProgressChange
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillGrowth

/**
 * Where the skills' marks wait while their cards are celebrated (ADR-0059 §2, ADR-0100 §5), home's view model's: each
 * skill's growth before each card of it still celebrated, oldest first, and how many times each mark has risen.
 */
internal class MarkWaits {
    /** The skill each celebration on screen grew, by its id, until it goes. */
    private val celebratedSkills = mutableMapOf<Int, Skill>()

    /** Where each skill's mark waits: its growth before each card of it still celebrated, oldest first. */
    private val waitingGrowth = mutableMapOf<Skill, MutableList<Double>>()

    /** How many times each skill's mark has risen after a celebration. */
    private val skillRises = mutableMapOf<Skill, Int>()

    /**
     * A card of this skill was just recorded: its mark waits where it was before the card until the card's celebration
     * has gone. Called before home reads again, so the mark is never drawn grown first.
     */
    fun hold(
        skill: Skill?,
        change: ProgressChange,
        catalog: ContentCatalog?,
    ) {
        if (skill == null || change.eventID == null || catalog == null) return
        val before = SkillGrowth.all(change.before, catalog).firstOrNull { it.skill == skill }
        before?.let { waitingGrowth.getOrPut(skill) { mutableListOf() } += it.value }
    }

    /** The celebration [id] is of a card that grew [skill]. */
    fun celebrated(
        id: Int,
        skill: Skill,
    ) {
        celebratedSkills[id] = skill
    }

    /** The celebrated card's badge has gone: its mark rises now to where the card took it. Whether one rose. */
    fun raise(celebrationID: Int): Boolean {
        val skill = celebratedSkills.remove(celebrationID) ?: return false
        waitingGrowth[skill]?.removeFirstOrNull()
        skillRises[skill] = (skillRises[skill] ?: 0) + 1
        return true
    }

    /** The card's celebration was taken away before its time: its mark no longer waits for it, and nothing rises. */
    fun release(celebrationID: Int) {
        val skill = celebratedSkills.remove(celebrationID) ?: return
        waitingGrowth[skill]?.removeLastOrNull()
    }

    fun holds(): MarkHolds = MarkHolds(waitingGrowth.mapValues { it.value.toList() }, skillRises.toMap())
}
