import Testing
@testable import Domain

@Suite("PlainsScript")
struct PlainsScriptTests {
    /// Each pool says its own name.
    private static func pool(_ name: String) -> [GameLine] { [GameLine(text: LocalizedText(el: name, en: name))] }

    private static let script = PlainsScript(
        opening: pool("opening"),
        ways: Dictionary(uniqueKeysWithValues: PlainsWay.allCases.map { ($0, pool("ways.\($0.rawValue)")) }),
        finds: Dictionary(uniqueKeysWithValues: PlainsFind.allCases.map { ($0, pool("finds.\($0.rawValue)")) }),
        surprises: Dictionary(uniqueKeysWithValues: PlainsSurprise.allCases.map { ($0, pool("surprises.\($0.rawValue)")) }),
        sat: pool("sat"),
        hand: pool("hand"),
        closing: pool("closing")
    )

    @Test("Given every pool, when reading their names, then each is there once and names its own lines")
    func pools() {
        #expect(Self.script.pools.count == 13)
        #expect(Set(Self.script.pools.map(\.name)).count == 13)
        for (name, lines) in Self.script.pools { #expect(lines == Self.pool(name)) }
    }

    @Test("Given everything that can happen, when it happens, then each has its own words, and only the opening is left over")
    func linesForEvents() {
        let events: [PlainsMorning.Event] = PlainsWay.allCases.map { .setOff($0) } + PlainsFind.allCases.map { .found($0) }
            + PlainsSurprise.allCases.map { .surprised($0) } + [.satDown, .heldOutHand, .onBench]
        let said = events.flatMap { Self.script.lines(for: $0) }.map(\.text.en)
        #expect(["opening"] + said == Self.script.pools.map(\.name))
    }
}
