import ContractCatalogSupport
import ContractTestSupport
import Domain
import Foundation

/// `contract/rules/gear-rules.json`: `GearRules.ordered` on the fixture catalog and on `valid/no-titles`, named by
/// `overlay`, and `GearRules.equipped`. Items are named by their current ids. An outfit is an object by skill, each
/// `{"choice": "automatic" | "hidden" | "item", "id"?}`; a missing skill is no choice. `given` hands `equipped` its gear
/// inline, as `{id, skill, formerIDs}`: the fixture has one play item only, so no case of its own can choose an item by
/// a former id that isn't its slot's best.
struct GearRulesContract: Codable, Equatable {
    struct Ordered: Codable, Equatable {
        let overlay: String?
        let itemIDs: [String]
        let orderedIDs: [String]
    }

    struct Choice: Codable, Equatable {
        let choice: String
        let id: String?

        init(_ choice: OutfitChoice) {
            switch choice {
            case .automatic: (self.choice, id) = ("automatic", nil)
            case .hidden: (self.choice, id) = ("hidden", nil)
            case .item(let id): (self.choice, self.id) = ("item", id)
            }
        }
    }

    struct Equipped: Codable, Equatable {
        let earnedIDs: [String]
        let outfit: [String: Choice]
        let equippedIDs: [String]
    }

    struct GivenItem: Codable, Equatable, Sendable {
        let id: String
        let skill: String
        let formerIDs: [String]

        var item: GearItem {
            get throws {
                guard let skill = Skill(rawValue: skill) else { throw ContractValueError(text: skill) }
                return GearItem(id: id, skill: skill, look: "x", title: LocalizedText(el: "x", en: "x"), formerIDs: formerIDs)
            }
        }
    }

    struct Given: Codable, Equatable {
        let earned: [GivenItem]
        let outfit: [String: Choice]
        let equippedIDs: [String]
    }

    /// One `given` case's inputs.
    struct GivenWearing: Sendable {
        let earned: [GivenItem]
        let choices: [Skill: OutfitChoice]
    }

    /// One `equipped` case's inputs.
    struct Wearing: Sendable {
        let earned: [String]
        var choices: [Skill: OutfitChoice] = [:]
    }

    let ordered: [Ordered]
    let equipped: [Equipped]
    let given: [Given]

    /// A renamed care item first, so the slot's best is the other one.
    static let renamed = [
        GivenItem(id: "cloth", skill: "care", formerIDs: ["rag"]), GivenItem(id: "mug", skill: "care", formerIDs: []),
        GivenItem(id: "duck", skill: "play", formerIDs: [])
    ]

    static let givenWearings: [GivenWearing] = [
        GivenWearing(earned: renamed, choices: [:]),
        GivenWearing(earned: renamed, choices: [.care: .item("rag")]),
        GivenWearing(earned: renamed, choices: [.care: .item("cloth")]),
        GivenWearing(earned: renamed, choices: [.play: .item("rag")])
    ]

    static let wearings: [Wearing] = [
        Wearing(earned: []),
        Wearing(earned: ["g-cloth", "g-cloth-gold", "g-duck", "g-mug", "g-flask"]),
        Wearing(earned: ["g-cloth-gold", "g-cloth"]),
        Wearing(earned: ["g-cloth", "g-cloth-gold"], choices: [.care: .automatic]),
        Wearing(earned: ["g-cloth", "g-cloth-gold", "g-duck", "g-mug", "g-flask"],
                choices: [.care: .item("g-cloth"), .patience: .hidden]),
        Wearing(earned: ["g-cloth", "g-duck"], choices: [.play: .item("g-toy")]),
        Wearing(earned: ["g-cloth", "g-cloth-gold", "g-mug"], choices: [.care: .item("g-mug")]),
        Wearing(earned: ["g-cloth"], choices: [.care: .item("g-cloth-gold")]),
        Wearing(earned: ["g-cloth", "g-cloth-gold"], choices: [.care: .item("nope")]),
        Wearing(earned: ["g-cloth"], choices: [.resilience: .item("g-mug"), .play: .hidden])
    ]

    static func recorded() async throws -> GearRulesContract {
        let catalog = try await ContractCatalog.load()
        let bare = try await ContractCatalog.load(overlay: DadStandingContract.noTitles)
        let fileOrder = catalog.gear.map(\.id)
        let onCatalog = [fileOrder, fileOrder.reversed(), ["g-flask", "g-mug"], ["g-mug", "g-mug"], []]
        let onBare = [["g-cloth-gold", "g-cloth"], ["g-cloth", "g-cloth-gold"], bare.gear.map(\.id)]
        return GearRulesContract(
            ordered: try onCatalog.map { try ordered($0, overlay: nil, catalog: catalog) }
                + onBare.map { try ordered($0, overlay: DadStandingContract.noTitles, catalog: bare) },
            equipped: try wearings.map { wearing in
                let earned = try items(wearing.earned, catalog: catalog)
                return Equipped(
                    earnedIDs: wearing.earned,
                    outfit: Dictionary(uniqueKeysWithValues: wearing.choices.map { ($0.key.rawValue, Choice($0.value)) }),
                    equippedIDs: GearRules.equipped(earned, outfit: Outfit(choices: wearing.choices)).map(\.id)
                )
            },
            given: try givenWearings.map { wearing in
                Given(
                    earned: wearing.earned,
                    outfit: Dictionary(uniqueKeysWithValues: wearing.choices.map { ($0.key.rawValue, Choice($0.value)) }),
                    equippedIDs: GearRules.equipped(try wearing.earned.map { try $0.item },
                                                    outfit: Outfit(choices: wearing.choices)).map(\.id)
                )
            }
        )
    }

    static func items(_ ids: [String], catalog: ContentCatalog) throws -> [GearItem] {
        try ids.map { id in
            guard let item = catalog.gearItem(id: id) else { throw ContractValueError(text: id) }
            return item
        }
    }

    private static func ordered(_ ids: [String], overlay: String?, catalog: ContentCatalog) throws -> Ordered {
        Ordered(overlay: overlay, itemIDs: ids,
                orderedIDs: GearRules.ordered(try items(ids, catalog: catalog), in: catalog).map(\.id))
    }
}
