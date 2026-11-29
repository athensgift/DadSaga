import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/rules/skill-growth.json`, replayed by Android's suite of the same name. The other tests are the record's
/// own checklist. `.serialized`, as a suite that records (ADR-0084 §3).
@Suite("Contract skill growth", .serialized)
struct ContractSkillGrowthTests {
    /// The one test that writes `contract/rules/skill-growth.json`.
    @Test("Given XP and curves, when growing a skill, then its bits are what contract/rules/skill-growth.json records")
    func recordedGrowth() throws {
        try Contract.check(SkillGrowthContract.recorded(), at: "rules/skill-growth.json")
    }

    @Test("Given ever more XP on one curve, when growing the skill, then it rises every time and stays below 1")
    func neverFull() throws {
        let values = try SkillGrowthContract.recorded().growth
            .filter { $0.halfGrownXP == 400 && SkillGrowthContract.neverFull.contains($0.xp) }
            .map { Double(bitPattern: try #require(UInt64($0.value, radix: 16))) }
        #expect(values.count == SkillGrowthContract.neverFull.count)
        #expect(zip(values, values.dropFirst()).allSatisfy { $0 < $1 })
        #expect(values.allSatisfy { $0 < 1 })
    }

    @Test("Given half and three times the curve, when growing the skill, then it is exactly 0.5 and 0.75")
    func exactValues() {
        let growth = SkillGrowthContract.recorded().growth
        #expect(growth.first { $0.xp == 32 && $0.halfGrownXP == 32 }?.value == ContractValues.fractionText(0.5))
        #expect(growth.first { $0.xp == 96 && $0.halfGrownXP == 32 }?.value == ContractValues.fractionText(0.75))
        #expect(growth.contains { $0.xp > 0 && ($0.halfGrownXP ?? 0) > 0 && $0.xp + ($0.halfGrownXP ?? 0) > Int(Int32.max) })
        #expect(Set(growth.map(\.skill)) == Set(Skill.allCases.map(\.rawValue)))
    }
}
