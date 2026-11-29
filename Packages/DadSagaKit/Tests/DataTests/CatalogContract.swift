import Domain

/// `contract/content/catalog.json`: a catalog as Domain holds it after the mappers, every default filled in. Domain
/// isn't `Codable`, so these mirror it; Android compares what its own mappers give with the same file.
///
/// - A missing value is a missing key.
/// - `worlds`, `firsts`, `heroClasses` and `titles` are sorted by `order`, as `ContentCatalog` holds them.
/// - `quests`, `bosses`, `gear`, `skillCurves` and `appearanceOptions` keep the file's order.
/// - `onlyFor`, a set, is ascending by raw value. Every other list keeps the file's order.
struct CatalogContract: Encodable {
    struct Text: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 2

        let el: String
        let en: String

        init(_ text: LocalizedText) {
            el = text.el
            en = text.en
        }
    }

    struct World: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares. `span` is the three
        /// keys of ages here.
        static let domainProperties = 6

        let id: String
        let formerIDs: [String]
        let order: Int
        let title: Text
        let tagline: Text
        let isBeforeBirth: Bool
        let minAgeMonths: Int?
        let maxAgeMonths: Int?
    }

    struct Tip: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 3

        let title: Text
        let steps: [Text]
        let isMedical: Bool
    }

    struct Quest: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 13

        let id: String
        let formerIDs: [String]
        let worldID: String
        let title: Text
        let description: Text
        let skill: String
        let xp: Int
        let minAgeMonths: Int
        let tip: Tip?
        let isEvergreen: Bool
        let onlyFor: [String]
        let isRetired: Bool
        let isWeekly: Bool
    }

    struct Boss: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 13

        let id: String
        let formerIDs: [String]
        let worldID: String
        let title: Text
        let intro: Text
        let guide: [Text]
        let badge: Text
        let skill: String
        let xp: Int
        let minAgeMonths: Int
        let onlyFor: [String]
        let isSituational: Bool
        let isEvergreen: Bool
    }

    struct First: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 9

        let id: String
        let formerIDs: [String]
        let order: Int
        let emoji: String
        let title: Text
        let xp: Int
        let companionTrait: String?
        let isBeforeBirth: Bool
        let isRetired: Bool
    }

    struct Hero: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 6

        let id: String
        let formerIDs: [String]
        let order: Int
        let title: Text
        let tagline: Text
        let look: String
    }

    struct Gear: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 5

        let id: String
        let formerIDs: [String]
        let skill: String
        let look: String
        let title: Text
    }

    struct Title: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 7

        let id: String
        let formerIDs: [String]
        let order: Int
        let minCards: Int
        let minXP: Int
        let gearIDs: [String]
        let name: Text
    }

    struct Curve: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 2

        let skill: String
        let halfGrownXP: Int
    }

    struct Option: Encodable {
        /// How many stored properties the Domain entity has: `ContractCatalogTests` compares.
        static let domainProperties = 3

        let part: String
        let id: String
        let title: Text
    }

    /// `ContentCatalog`'s stored properties: the nine collections below and its eight private indexes by id.
    static let domainProperties = 17

    let worlds: [World]
    let quests: [Quest]
    let bosses: [Boss]
    let firsts: [First]
    let heroClasses: [Hero]
    let gear: [Gear]
    let titles: [Title]
    let skillCurves: [Curve]
    let appearanceOptions: [Option]

    init(_ catalog: ContentCatalog) {
        worlds = catalog.worlds.map(World.init)
        quests = catalog.quests.map(Quest.init)
        bosses = catalog.bosses.map(Boss.init)
        firsts = catalog.firsts.map { first in
            First(
                id: first.id, formerIDs: first.formerIDs, order: first.order, emoji: first.emoji,
                title: Text(first.title), xp: first.xp, companionTrait: first.companionTrait,
                isBeforeBirth: first.isBeforeBirth, isRetired: first.isRetired
            )
        }
        heroClasses = catalog.heroClasses.map { hero in
            Hero(
                id: hero.id, formerIDs: hero.formerIDs, order: hero.order, title: Text(hero.title),
                tagline: Text(hero.tagline), look: hero.look
            )
        }
        gear = catalog.gear.map { item in
            Gear(
                id: item.id, formerIDs: item.formerIDs, skill: item.skill.rawValue, look: item.look,
                title: Text(item.title)
            )
        }
        titles = catalog.titles.map { title in
            Title(
                id: title.id, formerIDs: title.formerIDs, order: title.order, minCards: title.minCards,
                minXP: title.minXP, gearIDs: title.gearIDs, name: Text(title.name)
            )
        }
        skillCurves = catalog.skillCurves.map { Curve(skill: $0.skill.rawValue, halfGrownXP: $0.halfGrownXP) }
        appearanceOptions = catalog.appearanceOptions.map {
            Option(part: $0.part.rawValue, id: $0.id, title: Text($0.title))
        }
    }
}

extension CatalogContract.World {
    init(_ world: Domain.World) {
        var ages: (min: Int?, max: Int?) = (nil, nil)
        if case .months(let min, let max) = world.span { ages = (min, max) }
        self.init(
            id: world.id, formerIDs: world.formerIDs, order: world.order, title: .init(world.title),
            tagline: .init(world.tagline), isBeforeBirth: world.isBeforeBirth, minAgeMonths: ages.min,
            maxAgeMonths: ages.max
        )
    }
}

extension CatalogContract.Quest {
    init(_ quest: Domain.Quest) {
        self.init(
            id: quest.id, formerIDs: quest.formerIDs, worldID: quest.worldID, title: .init(quest.title),
            description: .init(quest.description), skill: quest.skill.rawValue, xp: quest.xp,
            minAgeMonths: quest.minAgeMonths,
            tip: quest.tip.map {
                CatalogContract.Tip(
                    title: .init($0.title), steps: $0.steps.map(CatalogContract.Text.init), isMedical: $0.isMedical
                )
            },
            isEvergreen: quest.isEvergreen, onlyFor: quest.onlyFor.map(\.rawValue).sorted(),
            isRetired: quest.isRetired, isWeekly: quest.isWeekly
        )
    }
}

extension CatalogContract.Boss {
    init(_ boss: BossFight) {
        self.init(
            id: boss.id, formerIDs: boss.formerIDs, worldID: boss.worldID, title: .init(boss.title),
            intro: .init(boss.intro), guide: boss.guide.map(CatalogContract.Text.init), badge: .init(boss.badge),
            skill: boss.skill.rawValue, xp: boss.xp, minAgeMonths: boss.minAgeMonths,
            onlyFor: boss.onlyFor.map(\.rawValue).sorted(), isSituational: boss.isSituational,
            isEvergreen: boss.isEvergreen
        )
    }
}
