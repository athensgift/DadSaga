import ContractCatalogSupport
import ContractTestSupport
import Domain
import Foundation
import Testing

/// `contract/catalog/`: the frozen fixture catalog the rules are recorded on (ADR-0084 §3). Android's suite of the
/// same name loads the same files with its own mappers and compares with `contract/content/catalog.json`.
///
/// `.serialized`, as ADR-0084 §3 asks of a suite that records. That orders this suite's own tests only: the rule that
/// keeps two writers apart is the README's, one writing test per file.
@Suite("Contract catalog", .serialized)
struct ContractCatalogTests {
    /// The one test that writes `contract/content/catalog.json`.
    @Test("Given the fixture catalog, when loading it, then it is what contract/content/catalog.json records")
    func recordedCatalog() async throws {
        try Contract.check(CatalogContract(try await ContractCatalog.load()), at: "content/catalog.json")
    }

    @Test("Given the fixture catalog, when loading it, then the worlds are one before birth and two in a row, closed")
    func worlds() async throws {
        let catalog = try await ContractCatalog.load()
        #expect(catalog.worlds.map(\.span) == [.beforeBirth, .months(min: 0, max: 5), .months(min: 6, max: 11)])
    }

    @Test("Given the fixture catalog, when reading ages, then a month world has cards at its first, mid and last month")
    func ages() async throws {
        let catalog = try await ContractCatalog.load()
        for world in catalog.worlds {
            guard case .months(let min, let max?) = world.span else { continue }
            let ages = Set(catalog.quests.filter { $0.worldID == world.id }.map(\.minAgeMonths))
            #expect(ages.contains(min) && ages.contains(max), "\(world.id)")
            #expect(ages.contains { $0 > min && $0 < max }, "\(world.id)")
        }
    }

    @Test("Given the fixture catalog, when reading audiences, then every audience is used, once with another")
    func audiences() async throws {
        let catalog = try await ContractCatalog.load()
        let all = catalog.quests.map(\.onlyFor) + catalog.bosses.map(\.onlyFor)
        for audience in Audience.allCases {
            #expect(all.contains([audience]), "\(audience)")
        }
        #expect(all.contains { $0.count == 2 })
    }

    @Test("Given the fixture catalog, when reading flags, then evergreen and situational cards come in every mix")
    func evergreenAndSituational() async throws {
        let catalog = try await ContractCatalog.load()
        // In the file, the evergreen quests aren't in world order: a later world offers them sorted by world.
        let evergreen = catalog.quests.filter(\.isEvergreen)
        #expect(evergreen.map(\.worldID) == ["w1-nest", "w0-dock", "w0-dock", "w1-nest"])
        #expect(evergreen.contains { $0.onlyFor.isEmpty && $0.isWeekly })
        #expect(evergreen.contains { !$0.isWeekly })
        #expect(evergreen.contains { !$0.onlyFor.isEmpty })
        let bosses = catalog.bosses
        #expect(bosses.contains { $0.isEvergreen && !$0.isSituational })
        #expect(bosses.contains { $0.isSituational && !$0.isEvergreen && $0.onlyFor.isEmpty })
        #expect(bosses.contains { $0.isSituational && $0.isEvergreen })
        #expect(bosses.contains { $0.isSituational && !$0.onlyFor.isEmpty })
    }

    @Test("Given the fixture catalog, when reading weekly, then one quest is never weekly and a world has three that are")
    func weekly() async throws {
        let catalog = try await ContractCatalog.load()
        #expect(catalog.quests.filter { !$0.isWeekly }.count == 1)
        for world in catalog.worlds {
            let weekly = catalog.quests.filter { $0.worldID == world.id && $0.isWeekly && !$0.isRetired }
            #expect(weekly.count >= 3, "\(world.id)")
            if !world.isBeforeBirth { #expect(Set(weekly.map(\.minAgeMonths)).count >= 3, "\(world.id)") }
        }
        // The weekly pick ranks by a hash of the id: two ids that differ only in their last character.
        #expect(catalog.quest(id: "q-w0-pack-a") != nil && catalog.quest(id: "q-w0-pack-b") != nil)
    }

    @Test("Given the fixture catalog, when reading ids, then each kind has a former id and two cards are retired")
    func formerIDsAndRetired() async throws {
        let catalog = try await ContractCatalog.load()
        let kinds: [[any ContentItem]] = [
            catalog.worlds, catalog.quests, catalog.bosses, catalog.firsts, catalog.heroClasses, catalog.gear,
            catalog.titles
        ]
        for items in kinds {
            #expect(items.contains { !$0.formerIDs.isEmpty }, "\(type(of: items.first))")
        }
        #expect(catalog.quests.contains { $0.isRetired })
        #expect(catalog.firsts.contains { $0.isRetired })
    }

    @Test("Given the fixture catalog, when reading XP, then no two XP are equal and each skill has a quest and a boss")
    func xpAndSkills() async throws {
        let catalog = try await ContractCatalog.load()
        let xp = catalog.quests.map(\.xp) + catalog.bosses.map(\.xp) + catalog.firsts.map(\.xp)
        #expect(Set(xp).count == xp.count)
        #expect(Set(catalog.quests.map(\.skill)) == Set(Skill.allCases))
        #expect(Set(catalog.bosses.map(\.skill)) == Set(Skill.allCases))
    }

    @Test("Given the fixture catalog, when reading the curves, then the four differ and two care quests reach care's")
    func curves() async throws {
        let catalog = try await ContractCatalog.load()
        #expect(Set(catalog.skillCurves.map(\.halfGrownXP)).count == Skill.allCases.count)
        let reachable = try #require(catalog.quest(id: "q-w0-pack-a")).xp + (try #require(catalog.quest(id: "q-w1-rock"))).xp
        #expect(catalog.curve(for: .care)?.halfGrownXP == reachable)
    }

    @Test("Given the fixture catalog, when reading titles, then a title waits for cards, one for XP, and a slot has two")
    func titlesAndGear() async throws {
        let catalog = try await ContractCatalog.load()
        let titles = catalog.titles
        #expect(titles.first.map { [$0.minCards, $0.minXP] } == [0, 0])
        let smallest = (catalog.quests.map(\.xp) + catalog.firsts.map(\.xp)).sorted()
        let largest = (catalog.bosses.map(\.xp)).sorted(by: >)
        // Held back by XP: its count of the largest cards still gives too little. By cards: fewer cards give its XP.
        #expect(titles.contains { $0.minCards > 0 && smallest.prefix($0.minCards).reduce(0, +) < $0.minXP })
        #expect(titles.contains { $0.minCards > 1 && largest.prefix($0.minCards - 1).reduce(0, +) >= $0.minXP })
        #expect(Set(titles.map(\.gearIDs.count)) == [0, 1, 2])
        let care = catalog.gear.filter { $0.skill == .care }
        #expect(care.count == 2 && Set(care.map { catalog.title(bringing: $0.id)?.id }).count == 2)
        #expect(!catalog.gear.contains { $0.skill == .resilience })
        // In the file the slot's later item comes first: the wardrobe sorts a slot by the title that brings each.
        #expect(care.map { catalog.title(bringing: $0.id)?.order } == [4, 2])
        // A title names an item by the id it had before a rename.
        let duck = try #require(catalog.gearItem(id: "g-duck"))
        #expect(duck.formerIDs == ["g-toy"] && catalog.title(id: "t-handy")?.gearIDs.contains("g-toy") == true)
        #expect(catalog.title(bringing: "g-duck")?.id == "t-handy")
    }

    @Test("Given the fixture catalog, when reading firsts, then two are before birth, and the file isn't in order")
    func firsts() async throws {
        let catalog = try await ContractCatalog.load()
        #expect(catalog.firsts.map(\.id) == ["f-news", "f-scan", "f-smile", "f-old", "f-roll", "f-word"])
        #expect(catalog.firsts.map(\.isBeforeBirth) == [true, true, false, false, false, false])
        #expect(catalog.firsts.map(\.companionTrait) == [nil, nil, "smile", nil, "roll", nil])
    }

    @Test("Given the fixture catalog, when reading tips, then tips have one to six steps and guides one to three")
    func tipsAndGuides() async throws {
        let catalog = try await ContractCatalog.load()
        #expect(catalog.quests.contains { $0.tip == nil })
        #expect(Set(catalog.quests.compactMap(\.tip?.steps.count)) == [1, 2, 6])
        #expect(Set(catalog.quests.compactMap(\.tip?.isMedical)) == [true, false])
        #expect(Set(catalog.bosses.map(\.guide.count)) == [1, 2, 3])
    }

    @Test("Given the fixture catalog, when reading text, then Greek differs from English, with «», accents and an emoji")
    func text() async throws {
        let catalog = try await ContractCatalog.load()
        var texts: [LocalizedText] = []
        texts += catalog.worlds.flatMap { [$0.title, $0.tagline] }
        texts += catalog.quests.flatMap { [$0.title, $0.description] }
        texts += catalog.quests.compactMap(\.tip).flatMap { [$0.title] + $0.steps }
        texts += catalog.bosses.flatMap { [$0.title, $0.intro, $0.badge] + $0.guide }
        texts += catalog.firsts.map(\.title) + catalog.heroClasses.flatMap { [$0.title, $0.tagline] }
        texts += catalog.gear.map(\.title) + catalog.titles.map(\.name) + catalog.appearanceOptions.map(\.title)
        #expect(texts.allSatisfy { $0.el != $0.en })
        let greek = texts.map(\.el).joined()
        #expect(greek.contains("«") && greek.contains("ά") && greek.contains("🚀"))
        #expect(catalog.firsts.allSatisfy { !$0.emoji.isEmpty })
    }

    /// What the record can't show, because Domain sorts or drops it: read from the files as they are written.
    @Test("Given the fixture's files as written, when reading them, then worlds, titles, heroes and firsts aren't in order")
    func filesOutOfOrder() throws {
        for resource in ["worlds", "titles", "heroes", "firsts"] {
            let orders = try ContractCatalog.rawFile(resource).compactMap { $0["order"] as? Int }
            #expect(orders.count > 1 && orders != orders.sorted(), "\(resource)")
        }
    }

    @Test("Given the fixture's files as written, when reading them, then an unknown key and both kinds of no trait are there")
    func trapsInTheFiles() throws {
        #expect(try ContractCatalog.rawFile("quests").contains { $0["note"] != nil })
        let firsts = try ContractCatalog.rawFile("firsts")
        #expect(firsts.contains { $0["companionTrait"] is NSNull })
        #expect(firsts.contains { $0["companionTrait"] == nil })
        #expect(firsts.contains { $0["companionTrait"] is String })
    }

    /// A property added to a Domain entity fails here until `CatalogContract` records it, and its count is raised.
    @Test("Given one of each Domain entity in the catalog, when counting its properties, then the record knows them all")
    func mirrorsKnowEveryProperty() async throws {
        let catalog = try await ContractCatalog.load()
        func properties(_ value: Any?) -> Int? { value.map { Mirror(reflecting: $0).children.count } }
        #expect(properties(catalog) == CatalogContract.domainProperties)
        #expect(properties(catalog.worlds.first) == CatalogContract.World.domainProperties)
        #expect(properties(catalog.quests.first) == CatalogContract.Quest.domainProperties)
        #expect(properties(catalog.quests.compactMap(\.tip).first) == CatalogContract.Tip.domainProperties)
        #expect(properties(catalog.bosses.first) == CatalogContract.Boss.domainProperties)
        #expect(properties(catalog.firsts.first) == CatalogContract.First.domainProperties)
        #expect(properties(catalog.heroClasses.first) == CatalogContract.Hero.domainProperties)
        #expect(properties(catalog.gear.first) == CatalogContract.Gear.domainProperties)
        #expect(properties(catalog.titles.first) == CatalogContract.Title.domainProperties)
        #expect(properties(catalog.skillCurves.first) == CatalogContract.Curve.domainProperties)
        #expect(properties(catalog.appearanceOptions.first) == CatalogContract.Option.domainProperties)
        #expect(properties(catalog.worlds.first?.title) == CatalogContract.Text.domainProperties)
    }
}
