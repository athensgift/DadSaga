import Application
import Domain
import Foundation
import Testing
@testable import Data

@Suite("BundledRainScriptRepository")
struct BundledRainScriptRepositoryTests {
    private static func script() async throws -> RainScript { try await BundledRainScriptRepository().fetchScript() }

    @Test("Given the bundled script, when fetching, then every pool has lines in el and en that fit the screen")
    func bundled() async throws {
        let script = try await Self.script()
        #expect(script.pools.count == 20)
        checkLinesFit(script.pools)
    }

    @Test("Given the bundled script, when reading its sources, then each is a card of the Land of No")
    func sources() async throws {
        let script = try await Self.script()
        checkSources(script.pools, worldID: RainyDay.worldID, in: try await BundledContentRepository().fetchCatalog())
        #expect(script.bootsOn.allSatisfy { $0.sourceCardID == "q-w3-special-time" })
        #expect(Set(script.closing.compactMap(\.sourceCardID)) == ["q-w3-puddles", "b-w3-red-mist"])
    }

    @Test("Given a script whose every line says where it stands in the file, when mapping it, then no two pools are swapped")
    func mapping() throws {
        let url = try JSONResourceDataSource().url(of: "rainy-day.json")
        let script = try JSONDecoder().decode(RainScriptDTO.self, from: linesSayingWhere(in: Data(contentsOf: url))).toDomain()
        for (name, lines) in script.pools { #expect(Set(lines.map(\.text.el)) == [name]) }
    }

    // MARK: What the words say, and never say (ADR-0143 §3)

    private static func words(_ text: String) -> String {
        text.lowercased().folding(options: .diacriticInsensitive, locale: nil)
    }

    @Test("Given every line, when reading it, then none gives the child words, praises it, judges it or teaches him")
    func neverSaid() async throws {
        let greek = [
            "λεει", "ειπε", "λεξη", "μιλαει", "μονο του", "μονη της", "ηδη", "μπραβο", "πηδ", "ατακτ", "πεισματαρ", "ξεσπασμα",
            "νικ", "κολπο", "βροντ", "αστραπ", "κουκουλα"
        ]
        let english = [
            "says", "said", "word", "talk", "by itself", "alone", "already", "big boy", "big girl", "well done", "jump",
            "both feet", "naughty", "stubborn", "tantrum", "wins", "gives in", "trick", "thunder", "lightning", "hood"
        ]
        for (name, lines) in try await Self.script().pools {
            for line in lines {
                for word in greek { #expect(!Self.words(line.text.el).contains(word), "\(name): \(line.text.el)") }
                for word in english { #expect(!Self.words(line.text.en).contains(word), "\(name): \(line.text.en)") }
            }
        }
    }

    @Test("Given the lines that stand for a hint, when reading them, then each says what comes next")
    func instructions() async throws {
        let script = try await Self.script()
        for line in script.chose.values.joined() {
            #expect(Self.words(line.text.el).contains("μια μια"), "\(line.text.el)")
            #expect(Self.words(line.text.en).contains("one by one") || line.text.en.contains("one boot at a time"))
        }
        for line in script.refusedHats {
            #expect(Self.words(line.text.el).contains("κουβαδακι") && line.text.en.contains("bucket"))
        }
    }

    // MARK: How long until the first puddle (ADR-0143 §4)

    private struct Length {
        var puddle = 0.0, end = 0.0, lines = 1
    }

    /// The seconds until the first splash, and until the closing words have been read. A finger carries each piece in two
    /// seconds and gives a boot or a touch in one; every line has its full time, and so has the one hint that stands while
    /// he dresses, and the one in the yard. `pushes`: first he pushes a piece onto the child, as in every dress-up game.
    private static func length(
        of start: RainyDay, pushes: Bool, in script: RainScript, _ language: KeyPath<LocalizedText, String>,
        pick: ([Double]) -> Double?
    ) -> Length {
        func reading(_ pool: [GameLine]) -> Double { pick(pool.map { readingSeconds($0, language) }) ?? 0 }
        let frame = 0.05, hint = 4.0, carrying = 2.0, touching = 1.0
        var day = start, unread = reading(script.opening) + hint, busy = 0.0, length = Length(), hasPushed = !pushes
        var step = day.step
        while day.step != .porch, length.end < 300 {
            length.end += frame
            unread -= frame
            busy += frame
            if day.step != step { (step, busy) = (day.step, 0) }
            if day.step == .yard, length.puddle == 0 { unread = max(unread, hint) }
            if let piece = day.toOffer.first(where: { !day.offered.values.contains($0) }) {
                if busy >= carrying {
                    busy = 0
                    if hasPushed {
                        day.carry(piece, near: 0)
                        day.letGo(piece, at: .left)
                    } else {
                        day.carry(piece, near: 1)
                        day.letGo(piece, at: nil)
                        hasPushed = true
                    }
                }
            } else if [.puttingOn, .bucket, .yard].contains(day.step), busy >= (day.step == .bucket ? carrying : touching) {
                busy = 0
                day.act()
                if day.splashes == 1 { length.puddle = length.end }
            }
            if let event = day.advance(seconds: frame, isRead: unread <= 0), case let lines = script.lines(for: event) {
                unread = reading(lines)
                length.lines += 1
            }
        }
        length.end += unread
        return length
    }

    private static func days() -> [RainyDay] {
        (0..<40).map { seed in RainyDay.next(after: nil) { (seed * 7919 + $0 * 104_729) % 1009 % $0 } }
    }

    @Test("Given any day in both languages, when every word is read, then the first puddle comes within 40 seconds")
    func firstPuddle() async throws {
        let script = try await Self.script()
        var puddles: [Double] = [], ends: [Double] = []
        for language in [\LocalizedText.el, \.en] {
            for day in Self.days() {
                for pushes in [false, true] {
                    let length = Self.length(of: day, pushes: pushes, in: script, language) { $0.max() }
                    #expect((9...11).contains(length.lines))
                    puddles.append(length.puddle)
                    ends.append(length.end)
                }
            }
        }
        let longest = puddles.max() ?? 0, end = ends.max() ?? 0
        #expect(longest <= 40 && end <= 80, "puddle \(puddles.min() ?? 0) to \(longest), end \(ends.min() ?? 0) to \(end)")
    }
}
