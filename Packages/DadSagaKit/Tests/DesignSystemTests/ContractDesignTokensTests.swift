import ContractTestSupport
@testable import DesignSystem
import Testing

/// `contract/design-tokens.json`, from which Android's build generates its tokens (ADR-0086). `.serialized`, as a
/// suite that records (ADR-0084 §3).
@Suite("Contract design tokens", .serialized)
struct ContractDesignTokensTests {
    /// The one test that writes `contract/design-tokens.json`.
    @Test("Given DesignSystem's tokens, when exporting them, then they are what contract/design-tokens.json records")
    func recordedTokens() throws {
        try Contract.check(try DesignTokensContract.recorded(), at: "design-tokens.json")
    }

    @Test("Given the export, when listing its tints, then they are DSTint.all")
    func tintsAreAll() {
        #expect(Set(DesignTokensContract.tintPairs.values) == Set(DSTint.all))
        #expect(DesignTokensContract.tintPairs.count == DSTint.all.count)
    }

    @Test("Given a value past 0xFFFFFF or points that aren't whole, when exported, then the export throws")
    func refusesWhatAndroidCantWrite() throws {
        #expect(throws: ContractValueError.self) { try ContractValues.colorText(0x1_000_000) }
        #expect(throws: ContractValueError.self) { try DesignTokensContract.points(["m": 3.5]) }
        #expect(try DesignTokensContract.points(["m": 16]) == ["m": 16])
    }

    @Test("Given a stale design-tokens file, when the mismatch is told, then it says the file is never pending")
    func staleTokensMessage() {
        let message = ContractMismatch(path: "contract/design-tokens.json", reason: .stale(line: 3)).description
        #expect(message.contains("ADR-0086") && !message.contains("contract-pending"))
    }

    @Test("Given xp's light value, when exported, then it keeps its leading zero")
    func leadingZero() throws {
        #expect(try DesignTokensContract.recorded().tint.colors["xp"]?.light == "#046C4E")
    }
}
