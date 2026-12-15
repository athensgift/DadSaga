import Domain
import Foundation
import Localization

/// "Look" on a child's card in "My family": one menu per part of the child's look (ADR-0131 §8).
public struct ChildLookSection: Equatable, Sendable {
    public let title: String
    public let rows: [AppearanceRow]

    /// "Automatic", the app's word for not chosen: no id of the content's, and not the accessory's "none".
    static let automaticID = "automatic"

    /// The rows in the Domain's part order, each listing the content's names in the content's order after "Automatic".
    /// The glasses have no "Automatic": their "none" is the same thing. `nil` for a child not born yet, who has no look
    /// to choose.
    static func make(options: [LookOption], look: ChildLook, stage: CompanionStage, locale: Locale) -> ChildLookSection? {
        guard stage != .onTheWay else { return nil }
        let strings = Strings(locale: locale)
        let automatic = AppearanceOptionModel(id: automaticID, title: strings.text("Automatic"))
        return ChildLookSection(
            title: strings.text("Look"),
            rows: ChildLook.Part.allCases.map { part in
                let chosen = look.optionID(for: part)
                let offered = options.filter {
                    // A style chosen before the birth day changed stays in the menu that marks it.
                    $0.part == .child(part) && (part != .hair || stage.canWear(hairID: $0.id) || $0.id == chosen)
                }
                return AppearanceRow(
                    id: part.rawValue,
                    title: strings.text(part.title),
                    options: (part == .glasses ? [] : [automatic]) + offered.map {
                        AppearanceOptionModel(id: $0.id, title: $0.title.resolved(for: locale))
                    },
                    selectedID: chosen ?? automaticID
                )
            }
        )
    }

    /// `look` with the option `optionID` of the menu `rowID`; `nil` when the menu doesn't offer it.
    func choosing(_ optionID: String, in rowID: String, of look: ChildLook) -> ChildLook? {
        guard let row = rows.first(where: { $0.id == rowID }), row.options.contains(where: { $0.id == optionID }),
              let part = ChildLook.Part(rawValue: rowID) else { return nil }
        return look.choosing(optionID == Self.automaticID ? nil : optionID, for: part)
    }
}

private extension CompanionStage {
    /// Only hair depends on age, and only a baby's (ADR-0131 §2); `HeroArt` draws the others as short on a baby.
    func canWear(hairID: String) -> Bool {
        guard self == .baby else { return true }
        return switch ChildLook.Hair(rawValue: hairID) {
        case .little, .short, .curly: true
        case .afro, .long, .ponytail, .pigtails, .braids, nil: false
        }
    }
}

private extension ChildLook.Part {
    /// The row's name in the String Catalog.
    var title: String.LocalizationValue {
        switch self {
        case .hair: "Hair"
        case .hairColor: "Hair colour"
        case .accessory: "Hair accessory"
        case .glasses: "Glasses"
        }
    }
}
