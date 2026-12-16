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
        choosing: pool("choosing"),
        gently: pool("gently"),
        seat: HarbourScript.Seat(
            start: pool("seat.start"), gull: pool("seat.gull"), lowered: pool("seat.lowered"),
            straightened: pool("seat.straightened"), buckled: pool("seat.buckled"), liftedOut: pool("seat.liftedOut")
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

    private static let withNest = HarbourEvening(gifts: [.pillow, .nest, .whale, .wedge], ownOrder: Rehearsal.allCases)
    private static let withoutNest = HarbourEvening(gifts: [.duvet, .bumper, .rabbit, .wedge], ownOrder: Rehearsal.allCases)

    /// The names of the pools for everything that happens as the evening passes by itself.
    private func said(on evening: HarbourEvening) -> [String] {
        var evening = evening
        var names: [String] = []
        for _ in 0..<(300 * 10) {
            for event in evening.advance(seconds: 0.1) {
                names += Self.script.lines(for: event, on: evening).map(\.text.en)
            }
        }
        return names
    }

    @Test("Given every pool, when reading their names, then each is there once and names its own lines")
    func pools() {
        #expect(Self.script.pools.count == 30)
        #expect(Set(Self.script.pools.map(\.name)).count == 30)
        for (name, lines) in Self.script.pools { #expect(lines == Self.pool(name)) }
    }

    @Test("Given an evening, when things happen, then each has its own words, and the gull's only when it is in the seat")
    func linesForEvents() {
        #expect(said(on: Self.withNest) == [
            "crate", "choosing",
            "seat.start", "seat.lowered", "seat.straightened", "seat.buckled", "seat.liftedOut", "choosing",
            "cot.start", "cot.gifts.pillow", "cot.gifts.nest", "cot.gifts.whale", "cot.gifts.wedge", "cot.mattress",
            "cot.turnedDown", "choosing",
            "lamp.start", "lamp.food", "lamp.roughHours", "lamp.knowsBabies",
            "sea", "closing"
        ])
        #expect(said(on: Self.withoutNest).contains("seat.gull"))
        #expect(!said(on: Self.withoutNest).contains("seat.start"))
        let song = [HarbourEvening.Event.began(.song), .did(.verse), .did(.chorus), .gently]
        #expect(song.flatMap { Self.script.lines(for: $0, on: Self.withNest) }.map(\.text.en)
            == ["song.start", "song.verse", "song.chorus", "gently"])
    }

    @Test("Given every pool, when everything can happen, then only the openings and \"gently\" need more than time")
    func everyPoolIsSaid() {
        let orders = Rehearsal.allCases.map { first in [first] + Rehearsal.allCases.filter { $0 != first } }
        let gifts: [[HarbourGift]] = [[.pillow, .nest, .whale, .wedge], [.duvet, .bumper, .rabbit, .wedge]]
        let heard = Set(orders.flatMap { order in
            gifts.flatMap { said(on: HarbourEvening(gifts: $0, ownOrder: order)) }
        })
        let never = Set(Self.script.pools.map(\.name)).subtracting(heard)
        #expect(never == ["opening", "openingBorn", "gently"])
        #expect(Self.script.opening(isChildBorn: false) == Self.pool("opening"))
        #expect(Self.script.opening(isChildBorn: true) == Self.pool("openingBorn"))
    }
}
