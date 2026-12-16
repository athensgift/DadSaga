import Application
import Domain
import Foundation
import SagaMusic
import Testing
@testable import Data

@Suite("BundledPlainsScriptRepository")
struct BundledPlainsScriptRepositoryTests {
    private static func script() async throws -> PlainsScript { try await BundledPlainsScriptRepository().fetchScript() }

    @Test("Given the bundled script, when fetching, then every pool has lines in el and en that fit the screen")
    func bundled() async throws {
        let script = try await Self.script()
        #expect(script.pools.count == 13)
        checkLinesFit(script.pools)
    }

    @Test("Given the bundled script, when reading its sources, then each is a card of the Plains, and the check has its own")
    func sources() async throws {
        let script = try await Self.script()
        checkSources(script.pools, worldID: PlainsMorning.worldID, in: try await BundledContentRepository().fetchCatalog())
        #expect(script.opening.allSatisfy { $0.sourceCardID == "q-w2-barefoot" })
    }

    @Test("Given a script whose every line says where it stands in the file, when mapping it, then no two pools are swapped")
    func mapping() throws {
        let url = try JSONResourceDataSource().url(of: "plains-morning.json")
        let file = try JSONSerialization.jsonObject(with: Data(contentsOf: url))
        let named = try JSONSerialization.data(withJSONObject: Self.sayingWhere(file))
        let script = try JSONDecoder().decode(PlainsScriptDTO.self, from: named).toDomain()
        for (name, lines) in script.pools { #expect(Set(lines.map(\.text.el)) == [name]) }
    }

    /// The same file, with the path of its pool as the words of each line.
    private static func sayingWhere(_ value: Any, path: [String] = []) -> Any {
        if let object = value as? [String: Any] {
            return Dictionary(uniqueKeysWithValues: object.map { ($0, sayingWhere($1, path: path + [$0])) }) as [String: Any]
        }
        let name = path.joined(separator: ".")
        return [["el": name, "en": name]]
    }

    // MARK: What the words never say (ADR-0140 §3)

    private static func words(_ text: String) -> String {
        text.lowercased().folding(options: .diacriticInsensitive, locale: nil)
    }

    @Test("Given every line, when reading it, then the bench is named only when they sit on it")
    func bench() async throws {
        for (name, lines) in try await Self.script().pools where name != "closing" {
            for line in lines {
                #expect(!Self.words(line.text.el).contains("παγκακ"), "\(name): \(line.text.el)")
                #expect(!Self.words(line.text.en).contains("bench"), "\(name): \(line.text.en)")
            }
        }
    }

    @Test("Given every line, when reading it, then none names a goal, praises, or measures what the child can do")
    func neverSaid() async throws {
        let greek = [
            "στοχο", "αποστολη", "αποσταση", "σχεδον", "επιτελους", "καταφερ", "φτασατε", "μπραβο", "βημα", "περπατα",
            "μπουσουλαει", "πρωτη φορα", "πρωτα του", "ηδη", "συντομα", "υπομονη"
        ]
        let english = [
            "target", "goal", "mission", "distance", "almost", "nearly", "at last", "made it", "well done", "step", "walk",
            "crawl", "first time", "already", "soon", "now they can", "patience"
        ]
        for (name, lines) in try await Self.script().pools {
            for line in lines {
                for word in greek { #expect(!Self.words(line.text.el).contains(word), "\(name): \(line.text.el)") }
                for word in english { #expect(!Self.words(line.text.en).contains(word), "\(name): \(line.text.en)") }
            }
        }
    }

    // MARK: How long a morning is (ADR-0140 §4)

    /// As the narrator counts a line's time (ADR-0138 §1).
    private static func readingSeconds(_ line: GameLine, _ language: KeyPath<LocalizedText, String>) -> Double {
        max(4, 1 + Double(line.text[keyPath: language].count) / 12)
    }

    private struct Length {
        var bench = 0.0, end = 0.0, lines = 1
    }

    /// The seconds until they sit on the bench, and with the closing words read; and how many lines were said. He plays with
    /// his finger beside the child, taps a way after two seconds, and every line has its full time. `pick` chooses the line.
    private static func length(
        of morning: PlainsMorning, way: PlainsWay, in script: PlainsScript, _ language: KeyPath<LocalizedText, String>,
        pick: ([Double]) -> Double?
    ) -> Length {
        func reading(_ pool: [GameLine]) -> Double { pick(pool.map { readingSeconds($0, language) }) ?? 0 }
        let frame = 0.05, lifted = 0.4
        var step = PlainsMorning.Step.grass, stepSeconds = 0.0
        var morning = morning, unread = reading(script.opening), choosing = 0.0, length = Length()
        while morning.step != .bench, length.bench < 300 {
            length.bench += frame
            unread -= frame
            stepSeconds = morning.step == step ? stepSeconds + frame : 0
            step = morning.step
            // Each step but a walk is a new touch. He brushes the lawn's width in a second.
            let isLifted = if case .walk = step { false } else { stepSeconds < lifted }
            let hand = step == .grass ? LawnSpot(x: stepSeconds.truncatingRemainder(dividingBy: 1), y: 0) : morning.child
            var events = [morning.advance(seconds: frame, hand: isLifted ? nil : hand)]
            if morning.step == .choosing {
                choosing += frame
                if choosing >= 2 { events.append(morning.start(way)) }
            }
            if unread <= 0 { events.append(morning.goOn()) }
            for event in events.compactMap(\.self) {
                // No line ever cuts another.
                #expect(unread <= 0)
                unread = reading(script.lines(for: event))
                length.lines += 1
            }
        }
        length.end = length.bench + unread
        return length
    }

    @Test("Given every morning in both languages, when read to the end, then it says seven lines in about 43 seconds")
    func length() async throws {
        let script = try await Self.script()
        var shortest = Double.infinity, longest = 0.0
        for language in [\LocalizedText.el, \.en] {
            for draw in 0..<18 {
                let morning = PlainsMorning.next(after: nil) { draw / ($0 == 6 ? 3 : 1) % $0 }
                for way in PlainsWay.allCases {
                    let quick = Self.length(of: morning, way: way, in: script, language) { $0.min() }
                    let slow = Self.length(of: morning, way: way, in: script, language) { $0.max() }
                    #expect(quick.lines == 7 && slow.lines == 7)
                    shortest = min(shortest, quick.bench)
                    longest = max(longest, slow.end)
                }
            }
        }
        #expect(shortest > 38 && longest < 51, "from \(shortest) to \(longest)")
    }
}
