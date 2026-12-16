import Testing
@testable import Domain

@Suite("HarbourScript")
struct HarbourScriptTests {
    /// Each pool says its own name.
    private static func pool(_ name: String) -> [GameLine] { [GameLine(text: LocalizedText(el: name, en: name))] }

    private static let script = HarbourScript(
        opening: pool("opening"),
        openingBorn: pool("openingBorn"),
        crate: pool("crate"),
        gently: pool("gently"),
        seat: HarbourScript.Seat(
            start: pool("seat.start"), gull: pool("seat.gull"), lowered: pool("seat.lowered"),
            buckled: pool("seat.buckled"), liftedOut: pool("seat.liftedOut")
        ),
        cot: HarbourScript.Cot(
            start: pool("cot.start"),
            gifts: Dictionary(uniqueKeysWithValues: HarbourGift.allCases.map { ($0, pool("cot.gifts.\($0.rawValue)")) }),
            mattress: pool("cot.mattress"),
            turnedDown: pool("cot.turnedDown")
        ),
        lamp: HarbourScript.Lamp(
            start: pool("lamp.start"),
            helpers: Dictionary(uniqueKeysWithValues: HarbourHelper.allCases.map { ($0, pool("lamp.\($0.rawValue)")) })
        ),
        song: HarbourScript.Song(start: pool("song.start"), verse: pool("song.verse"), chorus: pool("song.chorus")),
        sea: pool("sea"),
        closing: pool("closing")
    )

    private static let withNest = HarbourEvening(gifts: [.pillow, .nest, .whale])
    private static let withoutNest = HarbourEvening(gifts: [.duvet, .bumper, .rabbit])

    /// The names of the pools for everything that happens in an evening of `rehearsals`.
    private func said(on evening: HarbourEvening, _ rehearsals: [Rehearsal]) -> [String] {
        var evening = evening, rehearsals = rehearsals
        var events: [HarbourEvening.Event] = []
        while evening.stage != .sea {
            if evening.stage == .choosing { events += evening.start(rehearsals.removeFirst()) }
            evening.move(by: 1)
            events += evening.advance(seconds: 0.1)
            events += evening.goOn()
        }
        return events.flatMap { Self.script.lines(for: $0, on: evening) }.map(\.text.en)
    }

    @Test("Given every pool, when reading their names, then each is there once and names its own lines")
    func pools() {
        #expect(Self.script.pools.count == 28)
        #expect(Set(Self.script.pools.map(\.name)).count == 28)
        for (name, lines) in Self.script.pools { #expect(lines == Self.pool(name)) }
    }

    @Test("Given an evening, when things happen, then each has its own words, and the gull's only when it is in the seat")
    func linesForEvents() {
        #expect(said(on: Self.withNest, [.seat, .cot, .lamp]) == [
            "crate",
            "seat.start", "seat.lowered", "seat.buckled", "seat.liftedOut",
            "cot.start", "cot.gifts.pillow", "cot.gifts.nest", "cot.gifts.whale", "cot.mattress",
            "cot.turnedDown",
            "lamp.start", "lamp.food", "lamp.roughHours", "lamp.knowsBabies",
            "sea"
        ])
        let withGull = said(on: Self.withoutNest, [.seat, .cot, .song])
        #expect(withGull.contains("seat.gull") && !withGull.contains("seat.start"))
        #expect(Self.script.lines(for: .gently, on: Self.withNest).map(\.text.en) == ["gently"])
    }

    @Test("Given every pool, when everything can happen, then only the first lines, the last and \"gently\" aren't of an event")
    func everyPoolIsSaid() {
        let evenings = [
            said(on: Self.withNest, [.seat, .cot, .lamp]), said(on: Self.withoutNest, [.seat, .cot, .song]),
            said(on: HarbourEvening(gifts: [.wedge]), [.cot, .lamp, .song])
        ]
        let heard = Set(evenings.joined())
        let never = Set(Self.script.pools.map(\.name)).subtracting(heard)
        #expect(never == ["opening", "openingBorn", "gently", "closing"])
        #expect(Self.script.opening(isChildBorn: false) == Self.pool("opening"))
        #expect(Self.script.opening(isChildBorn: true) == Self.pool("openingBorn"))
    }
}
