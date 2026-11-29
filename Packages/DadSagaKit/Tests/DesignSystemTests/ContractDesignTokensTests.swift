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

    @Test("Given xp's light value, when exported, then it keeps its leading zero")
    func leadingZero() throws {
        #expect(try DesignTokensContract.recorded().tint.colors["xp"]?.light == "#046C4E")
    }
}
