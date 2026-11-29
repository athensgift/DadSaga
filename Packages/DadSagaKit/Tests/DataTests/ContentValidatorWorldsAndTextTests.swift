import Domain
import Testing
@testable import Data

/// The checks that were tests of the bundled content until Android needed them as rules (ADR-0084 §3): every world has
/// a quest and a boss, no card is younger than its world, and no text is empty.
@Suite("ContentValidator: worlds, ages and text")
struct ContentValidatorWorldsAndTextTests {
    let text = LocalizedText(el: "x", en: "x")

    /// A catalog with one world from birth, `quests` and `bosses` in it, and nothing else wrong.
    func catalog(
        worlds: [World]? = nil, quests: [Quest]? = nil, bosses: [BossFight]? = nil,
        options: [DadAppearanceOption]? = nil
    ) -> ContentCatalog {
        ContentCatalog(
            worlds: worlds ?? [World(id: "w", order: 1, title: text, tagline: text, span: .months(min: 0, max: nil))],
            quests: quests ?? [quest()],
            bosses: bosses ?? [boss()],
            firsts: [],
            skillCurves: Skill.allCases.map { SkillCurve(skill: $0, halfGrownXP: 400) },
            appearanceOptions: options ?? DadAppearance.Part.allCases.flatMap { part in
                DadAppearance.optionIDs(for: part).map { DadAppearanceOption(part: part, id: $0, title: text) }
            }
        )
    }

    func quest(
        _ id: String = "q", world: String = "w", title: LocalizedText? = nil, description: LocalizedText? = nil,
        age: Int = 0, tip: QuestTip? = nil
    ) -> Quest {
        Quest(id: id, worldID: world, title: title ?? text, description: description ?? text, skill: .care, xp: 1,
              minAgeMonths: age, tip: tip)
    }

    func boss(
        _ id: String = "b", world: String = "w", title: LocalizedText? = nil, intro: LocalizedText? = nil,
        guide: [LocalizedText]? = nil, badge: LocalizedText? = nil, age: Int = 0
    ) -> BossFight {
        BossFight(id: id, worldID: world, title: title ?? text, intro: intro ?? text, guide: guide ?? [text],
                  badge: badge ?? text, skill: .care, xp: 1, minAgeMonths: age)
    }

    @Test("Given a world with a quest and a boss, when validating, then it passes")
    func worldWithContent() throws {
        try ContentValidator.validate(catalog())
    }

    @Test("Given a world with no quest, or with no boss, when validating, then it is refused")
    func worldWithoutContent() {
        #expect(throws: ContentDataError.worldWithoutQuest(worldID: "w")) {
            try ContentValidator.validate(catalog(quests: []))
        }
        #expect(throws: ContentDataError.worldWithoutBoss(worldID: "w")) {
            try ContentValidator.validate(catalog(bosses: []))
        }
        // A quest of another world doesn't count, and a retired one does: the world still has it for who did it.
        let before = World(id: "w0", order: 0, title: text, tagline: text, span: .beforeBirth)
        #expect(throws: ContentDataError.worldWithoutQuest(worldID: "w0")) {
            try ContentValidator.validate(catalog(worlds: [before, World(
                id: "w", order: 1, title: text, tagline: text, span: .months(min: 0, max: nil)
            )], bosses: [boss(), boss("b0", world: "w0")]))
        }
    }

    /// The world still has the card for a dad who did it, and with no quest on offer it needs no weekly one.
    @Test("Given a world whose only quest is retired, when validating, then it passes")
    func worldWithOnlyARetiredQuest() throws {
        let retired = Quest(id: "q", worldID: "w", title: text, description: text, skill: .care, xp: 1, minAgeMonths: 0,
                            isRetired: true)
        try ContentValidator.validate(catalog(quests: [retired]))
    }

    @Test("Given a quest or a boss younger than its world's first month, when validating, then belowWorldAge is thrown")
    func belowWorldAge() throws {
        let worlds = [
            World(id: "w0", order: 0, title: text, tagline: text, span: .beforeBirth),
            World(id: "w1", order: 1, title: text, tagline: text, span: .months(min: 0, max: 8)),
            World(id: "w2", order: 2, title: text, tagline: text, span: .months(min: 9, max: nil))
        ]
        let quests = [quest("q0", world: "w0"), quest("q1", world: "w1"), quest("q2", world: "w2", age: 9)]
        let bosses = [boss("b0", world: "w0"), boss("b1", world: "w1"), boss("b2", world: "w2", age: 30)]
        try ContentValidator.validate(catalog(worlds: worlds, quests: quests, bosses: bosses))
        #expect(throws: ContentDataError.belowWorldAge(itemID: "q2")) {
            try ContentValidator.validate(catalog(
                worlds: worlds, quests: quests.dropLast() + [quest("q2", world: "w2", age: 8)], bosses: bosses
            ))
        }
        #expect(throws: ContentDataError.belowWorldAge(itemID: "b2")) {
            try ContentValidator.validate(catalog(
                worlds: worlds, quests: quests, bosses: bosses.dropLast() + [boss("b2", world: "w2", age: 0)]
            ))
        }
        // The world before birth counts as month 0.
        #expect(throws: ContentDataError.belowWorldAge(itemID: "q0")) {
            try ContentValidator.validate(catalog(
                worlds: worlds, quests: [quest("q0", world: "w0", age: -1)] + quests.dropFirst(), bosses: bosses
            ))
        }
    }

    @Test("Given a text that is empty in Greek or in English, when validating, then emptyText names its card")
    func emptyText() {
        let noGreek = LocalizedText(el: "", en: "x")
        let noEnglish = LocalizedText(el: "x", en: "")
        let world = World(id: "w", order: 1, title: text, tagline: noGreek, span: .months(min: 0, max: nil))
        let options = DadAppearance.Part.allCases.flatMap { part in
            DadAppearance.optionIDs(for: part).map {
                DadAppearanceOption(part: part, id: $0, title: part == .beard && $0 == "full" ? noEnglish : text)
            }
        }
        let refused: [(String, ContentCatalog)] = [
            ("w", catalog(worlds: [world])),
            ("w", catalog(worlds: [World(id: "w", order: 1, title: noEnglish, tagline: text, span: .months(min: 0, max: nil))])),
            ("q", catalog(quests: [quest(title: noEnglish)])),
            ("q", catalog(quests: [quest(description: noGreek)])),
            ("q", catalog(quests: [quest(tip: QuestTip(title: noGreek, steps: [text]))])),
            ("q", catalog(quests: [quest(tip: QuestTip(title: text, steps: [text, noEnglish]))])),
            ("b", catalog(bosses: [boss(title: noGreek)])),
            ("b", catalog(bosses: [boss(intro: noEnglish)])),
            ("b", catalog(bosses: [boss(guide: [text, noGreek])])),
            ("b", catalog(bosses: [boss(badge: noEnglish)])),
            ("beard.full", catalog(options: options))
        ]
        for (id, catalog) in refused {
            #expect(throws: ContentDataError.emptyText(itemID: id)) { try ContentValidator.validate(catalog) }
        }
        let first = FirstMoment(id: "f", order: 1, emoji: "", title: noGreek, xp: 1, companionTrait: nil)
        let withFirst = ContentCatalog(
            worlds: catalog().worlds, quests: [quest()], bosses: [boss()], firsts: [first],
            skillCurves: catalog().skillCurves, appearanceOptions: catalog().appearanceOptions
        )
        #expect(throws: ContentDataError.emptyText(itemID: "f")) { try ContentValidator.validate(withFirst) }
    }

    /// The bundled-content test this check replaces compared with `isEmpty`: a space is text.
    @Test("Given a text of one space, when validating, then it passes: only an empty text is refused")
    func blankTextPasses() throws {
        try ContentValidator.validate(catalog(quests: [quest(title: LocalizedText(el: " ", en: " "))]))
    }
}
