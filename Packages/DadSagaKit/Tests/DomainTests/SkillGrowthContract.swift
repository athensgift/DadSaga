import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/skill-growth.json`: `SkillGrowth(skill:xp:curve:)`, its value as the 16 hex digits of its IEEE 754
/// bits. A missing `halfGrownXP` is no curve. Every number fits in 32 bits, Kotlin's `Int`.
struct SkillGrowthContract: Codable, Equatable {
    struct Growth: Codable, Equatable {
        let skill: String
        let xp: Int
        let halfGrownXP: Int?
        let value: String
    }

    let growth: [Growth]

    /// One case's inputs.
    struct Input: Sendable {
        let skill: Skill
        let xp: Int
        let halfGrownXP: Int?
    }

    static let neverFull = [30, 60, 1000, 100_000, 10_000_000, 2_147_483_647]

    static let inputs: [Input] = [
        Input(skill: .care, xp: 0, halfGrownXP: 32),
        Input(skill: .care, xp: 32, halfGrownXP: 32),
        Input(skill: .care, xp: 96, halfGrownXP: 32),
        Input(skill: .patience, xp: 100, halfGrownXP: 400),
        Input(skill: .play, xp: 1, halfGrownXP: 2),
        Input(skill: .play, xp: 2, halfGrownXP: 1),
        Input(skill: .resilience, xp: 3, halfGrownXP: 7),
        Input(skill: .resilience, xp: 1, halfGrownXP: 1000)
    ] + neverFull.map { Input(skill: .patience, xp: $0, halfGrownXP: 400) } + [
        Input(skill: .play, xp: 2_147_483_647, halfGrownXP: 1),
        Input(skill: .resilience, xp: 2_147_483_647, halfGrownXP: 2_147_483_647),
        Input(skill: .care, xp: -1, halfGrownXP: 32),
        Input(skill: .play, xp: 32, halfGrownXP: 0),
        Input(skill: .patience, xp: 32, halfGrownXP: -1),
        Input(skill: .care, xp: 500, halfGrownXP: nil),
        Input(skill: .resilience, xp: 0, halfGrownXP: nil)
    ]

    static func recorded() -> SkillGrowthContract {
        SkillGrowthContract(growth: inputs.map { input in
            let curve = input.halfGrownXP.map { SkillCurve(skill: input.skill, halfGrownXP: $0) }
            let growth = SkillGrowth(skill: input.skill, xp: input.xp, curve: curve)
            return Growth(
                skill: growth.skill.rawValue, xp: input.xp, halfGrownXP: input.halfGrownXP,
                value: ContractValues.fractionText(growth.value)
            )
        })
    }
}
