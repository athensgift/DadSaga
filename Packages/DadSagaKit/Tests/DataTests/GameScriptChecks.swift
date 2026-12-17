import Domain
import Foundation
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

/// A game's file with the path of its pool as the words of each line, to see that its mapping swaps no two.
func linesSayingWhere(in file: Data) throws -> Data {
    func named(_ value: Any, path: [String]) -> Any {
        if let object = value as? [String: Any] {
            return Dictionary(uniqueKeysWithValues: object.map { ($0, named($1, path: path + [$0])) }) as [String: Any]
        }
        let name = path.joined(separator: ".")
        return [["el": name, "en": name]]
    }
    return try JSONSerialization.data(withJSONObject: named(JSONSerialization.jsonObject(with: file), path: []))
}

/// As the narrator counts a line's time (ADR-0138 §1).
func readingSeconds(_ line: GameLine, _ language: KeyPath<LocalizedText, String>) -> Double {
    max(4, 1 + Double(line.text[keyPath: language].count) / 12)
}
