import Application
import Domain
import Foundation
import Testing
@testable import Data

@Suite("BundledWhyScriptRepository")
struct BundledWhyScriptRepositoryTests {
    private static func script() async throws -> WhyScript { try await BundledWhyScriptRepository().fetchScript() }

    private static func words(_ text: String) -> String {
        text.lowercased().folding(options: .diacriticInsensitive, locale: nil)
    }

    @Test("Given the bundled script, when fetching, then every line fits in el and en, and a story has 25 of its own")
    func bundled() async throws {
        let script = try await Self.script()
        #expect(script.pools.count == script.stories.count * 25 + 1)
        #expect(Set(script.pools.flatMap(\.lines)).count == script.pools.flatMap(\.lines).count)
        checkLinesFit(script.pools)
    }

    @Test("Given the bundled script, when reading its sources, then each is a card of this world, and each fact has a page")
    func sources() async throws {
        let script = try await Self.script()
        checkSources(script.pools, worldID: WhyNight.worldID, in: try await BundledContentRepository().fetchCatalog())
        for ending in script.stories.flatMap(\.endings.values) { #expect(ending.factSource.scheme == "https") }
    }

    // MARK: What marks a tale, an explanation and the truth (ADR-0144 §3)

    @Test("Given every line, when reading how it starts, then tale, explanation and truth can't be mistaken")
    func marks() async throws {
        for (name, lines) in try await Self.script().pools {
            let mark: (el: String, en: String) = switch name.split(separator: ".").last {
            case "tale": ("Λες: ", "You say: ")
            case "explanation": ("Η δική του εξήγηση: ", "Their explanation: ")
            case "fact": ("Η κουκουβάγια: «", "The owl: “")
            default: ("", "")
            }
            for line in lines {
                #expect(line.text.el.hasPrefix(mark.el) && line.text.en.hasPrefix(mark.en), "\(name): \(line.text.el)")
                guard mark.el.isEmpty else { continue }
                #expect(!line.text.el.hasPrefix("Λες") && !line.text.en.hasPrefix("You say"), "\(name): \(line.text.el)")
            }
        }
    }

    @Test("Given every line, when reading it, then none has the child speak, praises it, compares it or scares it")
    func neverSaid() async throws {
        let greek = [
            "λεει", "ρωταει", "απανταει", "μιλαει", "λεξη", "εξυπν", "μπραβο", "ηδη", "μεγαλο παιδι", "για την ηλικια",
            "επιτελους", "ψεμα", "ψευτ", "κοροιδ", "τερας", "τερατ", "φοβ", "θεο", "ουρανο", "μαμα", "γιαγια",
            "παππου", "αδερφ", "πρεπει να κοιμ"
        ]
        let english = [
            "says", "asks", "tells", "answers", "word", "talk", "clever", "smart", "well done", "already", "big boy", "big girl",
            "for their age", "at last", "liar", "fib", "trick", "monster", "scar", "afraid", "god", "heaven", "wish", "mum",
            "mom", "grand", "brother", "sister", " she ", " her "
        ]
        for (name, lines) in try await Self.script().pools {
            for line in lines {
                for word in greek { #expect(!Self.words(line.text.el).contains(word), "\(name): \(word)") }
                for word in english { #expect(!Self.words(line.text.en).contains(word), "\(name): \(word)") }
            }
        }
    }

    // MARK: How long a night is (ADR-0144 §4)

    /// As the narrator counts a line's time (ADR-0138 §1).
    private static func reading(_ line: GameLine, _ language: KeyPath<LocalizedText, String>) -> Double {
        max(4, 1 + Double(line.text[keyPath: language].count) / 12)
    }

    @Test("Given every way in both languages, when each line is read to its end, then it takes about 40 seconds")
    func length() async throws {
        for story in try await Self.script().stories {
            for language in [\LocalizedText.el, \.en] {
                for way in story.ways {
                    let ending = try #require(story.endings[way[0].thing])
                    let questions = [story.start.question] + way.compactMap(\.next?.question)
                    let seconds = (questions + way.map(\.tale) + [ending.explanation, ending.fact])
                        .reduce(0) { $0 + Self.reading($1, language) }
                    #expect((34...43).contains(seconds), "\(way.map(\.thing)): \(seconds)")
                }
            }
        }
    }
}

@Suite("WhyStoryValidator")
struct WhyStoryValidatorTests {
    /// The bundled file, with something in its first story changed.
    private static func validate(changing change: (inout [String: Any]) -> Void) throws {
        let url = try JSONResourceDataSource().url(of: "why-night.json")
        var file = try #require(JSONSerialization.jsonObject(with: Data(contentsOf: url)) as? [String: Any])
        var stories = try #require(file["stories"] as? [[String: Any]])
        change(&stories[0])
        file["stories"] = stories
        let data = try JSONSerialization.data(withJSONObject: file)
        try WhyStoryValidator.validate(JSONDecoder().decode(WhyScriptDTO.self, from: data).toDomain().stories)
    }

    /// The two answers that follow the bucket.
    private static func changeSecondAnswers(of story: inout [String: Any], _ change: (inout [[String: Any]]) -> Void) {
        changeFirstAnswer(of: &story) { first in
            guard var next = first["next"] as? [String: Any], var answers = next["answers"] as? [[String: Any]] else { return }
            change(&answers)
            next["answers"] = answers
            first["next"] = next
        }
    }

    private static func changeFirstAnswer(of story: inout [String: Any], _ change: (inout [String: Any]) -> Void) {
        guard var start = story["start"] as? [String: Any], var answers = start["answers"] as? [[String: Any]] else { return }
        change(&answers[0])
        start["answers"] = answers
        story["start"] = start
    }

    @Test("Given the bundled stories, when nothing is changed, then they load")
    func sound() throws { try Self.validate { _ in } }

    @Test("Given a movement nobody drew or an unknown thing, then the story doesn't load",
          arguments: ["move", "thing"])
    func unknown(key: String) {
        #expect(throws: WhyStoryError.self) {
            try Self.validate { Self.changeFirstAnswer(of: &$0) { $0[key] = "kite" } }
        }
    }

    @Test("Given a way that stops early, a movement that can't be there, or one thing on the rug, then it doesn't load")
    func broken() {
        #expect(throws: WhyStoryError(storyID: "night", reason: "start.bucket: three answers")) {
            try Self.validate { Self.changeFirstAnswer(of: &$0) { $0["next"] = nil } }
        }
        #expect(throws: WhyStoryError(storyID: "night", reason: "start.bucket: can't hat here")) {
            try Self.validate { Self.changeFirstAnswer(of: &$0) { $0["move"] = "hat" } }
        }
        #expect(throws: WhyStoryError(storyID: "night", reason: "start: two things on the rug")) {
            try Self.validate { Self.changeFirstAnswer(of: &$0) { $0["thing"] = "teddy" } }
        }
    }

    @Test("Given a thing that is at the light already, or one on the rug with no answer, then the story doesn't load")
    func rug() {
        #expect(throws: WhyStoryError(storyID: "night", reason: "bucket: a thing is used once")) {
            try Self.validate { Self.changeSecondAnswers(of: &$0) { $0[0]["thing"] = "bucket" } }
        }
        #expect(throws: WhyStoryError(storyID: "night", reason: "bucket: no answer with the teddy")) {
            try Self.validate { Self.changeSecondAnswers(of: &$0) { $0[0]["thing"] = "stick" } }
        }
    }

    @Test("Given two stories with one id, then neither loads")
    func twins() async throws {
        let story = try #require(try await BundledWhyScriptRepository().fetchScript().stories.first)
        #expect(throws: WhyStoryError(storyID: "night", reason: "an id used twice")) {
            try WhyStoryValidator.validate([story, story])
        }
    }

    @Test("Given a first thing without an ending, or no story at all, then it doesn't load")
    func endings() {
        #expect(throws: WhyStoryError(storyID: "night", reason: "endings: one for each first thing")) {
            try Self.validate { story in
                var endings = story["endings"] as? [String: Any]
                endings?["teddy"] = nil
                story["endings"] = endings
            }
        }
        #expect(throws: WhyStoryError(storyID: "", reason: "no story")) { try WhyStoryValidator.validate([]) }
    }
}
