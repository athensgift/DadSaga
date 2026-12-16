import Domain
import Testing

// What a Data test checks of every game's bundled script (ADR-0133 §3, ADR-0136 §1).

/// Every pool has lines, short enough for the screen in both languages: 80 letters, or 140 for one with a source.
func checkLinesFit(_ pools: [(name: String, lines: [GameLine])]) {
    for (name, lines) in pools {
        #expect(!lines.isEmpty, "\(name)")
        for line in lines {
            let limit = line.sourceCardID == nil ? 80 : 140
            #expect(line.text.el.count <= limit, "\(name): \(line.text.el)")
            #expect(line.text.en.count <= limit, "\(name): \(line.text.en)")
        }
    }
}

/// Each source is a quest or a boss of the game's own world.
func checkSources(_ pools: [(name: String, lines: [GameLine])], worldID: String, in catalog: ContentCatalog) {
    let cards = Set(
        catalog.quests.filter { $0.worldID == worldID }.map(\.id) + catalog.bosses.filter { $0.worldID == worldID }.map(\.id)
    )
    for (name, lines) in pools {
        for source in lines.compactMap(\.sourceCardID) { #expect(cards.contains(source), "\(name): \(source)") }
    }
}
