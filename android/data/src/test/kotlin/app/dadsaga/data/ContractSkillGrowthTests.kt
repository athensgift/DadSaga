package app.dadsaga.data

import app.dadsaga.contractreplay.Contract
import app.dadsaga.contractreplay.ContractNumbers.fractionText
import app.dadsaga.contractreplay.ContractReplay
import app.dadsaga.contractreplay.answered
import app.dadsaga.contractreplay.cases
import app.dadsaga.contractreplay.firstDifference
import app.dadsaga.contractreplay.int
import app.dadsaga.contractreplay.json
import app.dadsaga.contractreplay.replayed
import app.dadsaga.contractreplay.requireInt
import app.dadsaga.contractreplay.requireString
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillCurve
import app.dadsaga.domain.SkillGrowth
import kotlinx.serialization.json.JsonObject
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * `contract/rules/skill-growth.json`, recorded by the Swift suite of the same name: `xp / (xp + halfGrownXP)` as one
 * IEEE division, written as its bits. A missing `halfGrownXP` is no curve; two XP values whose `Int` sum wraps still
 * divide as Swift's 64-bit sum does.
 */
class ContractSkillGrowthTests {
    private val recorded = Contract.json("rules/skill-growth.json")

    @Test
    fun `given XP and curves, when growing a skill, then its bits are what the recorded file holds`() {
        ContractReplay.check(ContractReplay.SKILL_GROWTH) {
            assertNull(firstDifference(recorded, replayed(recorded) { _, case -> answer(case) }))
        }
    }

    @Test
    fun `given the recorded file, when reading its sections, then each has cases`() {
        assertTrue(recorded.isNotEmpty())
        recorded.keys.forEach { assertTrue(recorded.cases(it).isNotEmpty(), it) }
    }

    private fun answer(case: JsonObject): JsonObject {
        val skill = checkNotNull(Skill.of(case.requireString("skill")))
        val curve = case.int("halfGrownXP")?.let { SkillCurve(skill, it) }
        val growth = SkillGrowth.of(skill, case.requireInt("xp"), curve)
        return case.answered(
            listOf("xp", "halfGrownXP"),
            "skill" to json(growth.skill.rawValue),
            "value" to json(fractionText(growth.value)),
        )
    }
}
