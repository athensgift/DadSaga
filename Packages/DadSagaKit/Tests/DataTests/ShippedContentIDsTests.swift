@testable import Data
import Domain
import Foundation
import Testing

/// Every content id the app has shipped, with what it was worth then (ADR-0048 §5), recorded from 1.0.0 (3), the first
/// store release (ADR-0060 §5, ADR-0083 §4). Events, outfit choices and film answers are stored by these ids, so none
/// may ever go. Add each new card here in the same change; never remove one.
struct ShippedContentIDs: Codable {
    struct Item: Codable {
        let id: String
        var skill: String?
        var xp: Int?
    }

    let worlds: [Item]
    let heroes: [Item]
    let quests: [Item]
    let bosses: [Item]
    let firsts: [Item]
    let gear: [Item]
    /// Each title as it shipped: its order, which is its level, what it needed and the gear it brought (ADR-0055 §11,
    /// ADR-0059 §1).
    let titles: [Title]
    /// Each skill's curve as it shipped (ADR-0059 §2).
    let skills: [SkillCurve]

    struct Title: Codable {
        let id: String
        let order: Int
        let minCards: Int
        let minXP: Int
        let gear: [String]
    }

    struct SkillCurve: Codable {
        let skill: String
        let halfGrownXP: Int
    }

    static var url: URL {
        URL(filePath: #filePath).deletingLastPathComponent().appending(path: "Fixtures/ShippedContentIDs.json")
    }

    static func load() throws -> ShippedContentIDs {
        try JSONDecoder().decode(ShippedContentIDs.self, from: Data(contentsOf: url))
    }

    /// What the bundled content ships, in its own order.
    init(catalog: ContentCatalog) {
        worlds = catalog.worlds.map { Item(id: $0.id) }
        heroes = catalog.heroClasses.map { Item(id: $0.id) }
        quests = catalog.quests.map { Item(id: $0.id, skill: $0.skill.rawValue, xp: $0.xp) }
        bosses = catalog.bosses.map { Item(id: $0.id, skill: $0.skill.rawValue, xp: $0.xp) }
        firsts = catalog.firsts.map { Item(id: $0.id, xp: $0.xp) }
        gear = catalog.gear.map { Item(id: $0.id, skill: $0.skill.rawValue) }
        titles = catalog.titles.map {
            Title(id: $0.id, order: $0.order, minCards: $0.minCards, minXP: $0.minXP, gear: $0.gearIDs)
        }
        skills = catalog.skillCurves.map { SkillCurve(skill: $0.skill.rawValue, halfGrownXP: $0.halfGrownXP) }
    }

    /// One item to a line, so a new id is one added line in a diff.
    func encoded() throws -> Data {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys, .withoutEscapingSlashes]
        func list(_ name: String, _ items: [some Encodable]) throws -> String {
            let lines = try items.map { "    " + (String(bytes: try encoder.encode($0), encoding: .utf8) ?? "") }
            return "  \"\(name)\": [\n" + lines.joined(separator: ",\n") + "\n  ]"
        }
        let lists = try [
            list("worlds", worlds), list("heroes", heroes), list("quests", quests), list("bosses", bosses),
            list("firsts", firsts), list("gear", gear), list("titles", titles), list("skills", skills)
        ]
        return Data(("{\n" + lists.joined(separator: ",\n") + "\n}\n").utf8)
    }
}

@Suite("Shipped content ids")
struct ShippedContentIDsTests {
    let shipped: ShippedContentIDs
    let catalog: ContentCatalog

    init() async throws {
        shipped = try ShippedContentIDs.load()
        catalog = try await BundledContentRepository().fetchCatalog()
    }

    /// One kind of content: the items shipped, and how to find today's item by any id it has had.
    struct Kind {
        let name: String
        let shipped: [ShippedContentIDs.Item]
        let find: (String) -> (any ContentItem)?
    }

    var kinds: [Kind] {
        [
            Kind(name: "worlds", shipped: shipped.worlds) { catalog.world(id: $0) },
            Kind(name: "heroes", shipped: shipped.heroes) { catalog.heroClass(id: $0) },
            Kind(name: "quests", shipped: shipped.quests) { catalog.quest(id: $0) },
            Kind(name: "bosses", shipped: shipped.bosses) { catalog.boss(id: $0) },
            Kind(name: "firsts", shipped: shipped.firsts) { catalog.first(id: $0) },
            Kind(name: "gear", shipped: shipped.gear) { catalog.gearItem(id: $0) },
            Kind(name: "titles", shipped: shipped.titles.map { ShippedContentIDs.Item(id: $0.id) }) { catalog.title(id: $0) }
        ]
    }

    var current: [(name: String, items: [any ContentItem])] {
        [
            ("worlds", catalog.worlds), ("heroes", catalog.heroClasses), ("quests", catalog.quests),
            ("bosses", catalog.bosses), ("firsts", catalog.firsts), ("gear", catalog.gear),
            ("titles", catalog.titles)
        ]
    }

    @Test("Given every id the app has shipped, when loading today's content, then each still finds an item of its kind")
    func everyShippedIDIsStillThere() {
        for kind in kinds {
            for item in kind.shipped {
                #expect(kind.find(item.id) != nil, "\(kind.name): \(item.id) is gone; keep it, or list it in formerIDs")
            }
        }
    }

    @Test("Given today's content, when checking each item, then its id is listed as shipped")
    func everyCurrentIDHasShipped() {
        for (kind, items) in zip(kinds, current) {
            let shippedIDs = Set(kind.shipped.map(\.id))
            for item in items.items {
                #expect(shippedIDs.contains(item.id), "\(items.name): add \(item.id) to ShippedContentIDs.json")
            }
        }
    }

    @Test("Given today's content, when checking its former ids, then each is an id that shipped as the same kind")
    func everyFormerIDHasShipped() {
        for (kind, items) in zip(kinds, current) {
            let shippedIDs = Set(kind.shipped.map(\.id))
            for item in items.items {
                for former in item.formerIDs {
                    #expect(shippedIDs.contains(former), "\(items.name): \(former) never shipped")
                }
            }
        }
    }

    @Test("Given today's content, when checking its retired cards, then each is one that shipped: an unshipped card is deleted")
    func everyRetiredCardHasShipped() {
        let quests = Set(shipped.quests.map(\.id))
        let firsts = Set(shipped.firsts.map(\.id))
        for quest in catalog.quests where quest.isRetired {
            #expect(quests.contains(quest.id), "\(quest.id) never shipped: delete it instead of retiring it")
        }
        for first in catalog.firsts where first.isRetired {
            #expect(firsts.contains(first.id), "\(first.id) never shipped: delete it instead of retiring it")
        }
    }

    @Test("Given what each shipped item was worth, when reading today's content, then nothing earned goes down or moves skill")
    func nothingEarnedGoesDown() {
        for item in shipped.quests {
            guard let quest = catalog.quest(id: item.id) else { continue }
            #expect(quest.skill.rawValue == item.skill, "\(item.id) moved skill")
            #expect(quest.xp >= item.xp ?? 0, "\(item.id) is worth less XP")
        }
        for item in shipped.bosses {
            guard let boss = catalog.boss(id: item.id) else { continue }
            #expect(boss.skill.rawValue == item.skill, "\(item.id) moved skill")
            #expect(boss.xp >= item.xp ?? 0, "\(item.id) is worth less XP")
        }
        for item in shipped.firsts {
            guard let first = catalog.first(id: item.id) else { continue }
            #expect(first.xp >= item.xp ?? 0, "\(item.id) is worth less XP")
        }
        for item in shipped.gear {
            guard let gear = catalog.gearItem(id: item.id) else { continue }
            #expect(gear.skill.rawValue == item.skill, "\(item.id) moved skill")
        }
    }

    @Test("Given each shipped title, when reading today's titles, then none needs more and no item comes later")
    func titlesNeverAskForMore() {
        for shippedTitle in shipped.titles {
            guard let title = catalog.title(id: shippedTitle.id) else { continue }
            #expect(title.minCards <= shippedTitle.minCards, "\(shippedTitle.id) needs more cards")
            #expect(title.minXP <= shippedTitle.minXP, "\(shippedTitle.id) needs more XP")
            for gearID in shippedTitle.gear {
                let bringing = catalog.title(bringing: gearID)
                #expect((bringing?.order ?? .max) <= title.order, "\(gearID) moved to a later title")
            }
        }
    }

    @Test("Given each shipped title, when reading today's titles, then it keeps its order, so a level always names it")
    func titlesKeepTheirOrder() {
        for shippedTitle in shipped.titles {
            guard let title = catalog.title(id: shippedTitle.id) else { continue }
            #expect(title.order == shippedTitle.order, "\(shippedTitle.id) moved: a new title goes after the highest")
        }
    }

    @Test("Given each shipped skill curve, when reading today's curves, then none grows slower, and every skill shipped one")
    func skillsNeverGrowSlower() {
        for skill in Skill.allCases {
            let shippedCurve = shipped.skills.first { $0.skill == skill.rawValue }
            #expect(shippedCurve != nil, "\(skill.rawValue): add its curve to ShippedContentIDs.json")
            guard let shippedCurve, let curve = catalog.curve(for: skill) else { continue }
            // A higher value would shrink every dad's mark without him doing anything (ADR-0059 §2).
            #expect(curve.halfGrownXP <= shippedCurve.halfGrownXP, "\(skill.rawValue)'s halfGrownXP went up")
        }
    }
}

@Suite("Recording the shipped content ids")
struct ShippedContentIDsRecorder {
    /// Writes `Fixtures/ShippedContentIDs.json` from the bundled content, once; from then on it only grows, by hand:
    /// `DADSAGA_RECORD_SHIPPED_CONTENT_IDS=1 swift test --build-system swiftbuild --filter ShippedContentIDsRecorder`.
    @Test("Recording what the first store release ships",
          .enabled(if: FixtureRecorder.isOn("DADSAGA_RECORD_SHIPPED_CONTENT_IDS")))
    func record() async throws {
        try FixtureRecorder.refuseIfRecorded(ShippedContentIDs.url)
        let catalog = try await BundledContentRepository().fetchCatalog()
        try ShippedContentIDs(catalog: catalog).encoded().write(to: ShippedContentIDs.url)
    }
}
