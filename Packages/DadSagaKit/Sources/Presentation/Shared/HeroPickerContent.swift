import Domain
import Foundation
import Localization

/// Text and heroes for the hero picker, shared by onboarding and the "Your hero" page.
public struct HeroPickerContent: Equatable, Sendable {
    public let subtitle: String
    public let skinToneLabel: String
    /// Accessibility names of the tones, in `SkinToneChoice.allCases` order.
    public let skinToneNames: [String]
    public let heroes: [HeroOption]

    static func make(heroClasses: [HeroClass], locale: Locale) -> HeroPickerContent {
        let strings = Strings(locale: locale)
        return HeroPickerContent(
            subtitle: strings.text("It's only your look. Every hero is equally strong."),
            skinToneLabel: strings.text("Your skin tone"),
            skinToneNames: ChildEditorLabels.make(locale: locale).skinToneNames,
            heroes: heroClasses.map { hero in
                HeroOption(
                    id: hero.id,
                    title: hero.title.resolved(for: locale),
                    tagline: hero.tagline.resolved(for: locale),
                    look: HeroLook(look: hero.look)
                )
            }
        )
    }
}

/// "Your look" on the hero page: one menu per part of the dad's look (ADR-0044 §2).
public struct AppearanceSection: Equatable, Sendable {
    public let title: String
    public let rows: [AppearanceRow]

    /// The rows in the Domain's part order, each listing the content's names in the content's order. "The hero's own"
    /// glasses are offered only for a hero who has a pair (ADR-0131 §8).
    static func make(options: [LookOption], appearance: DadAppearance, hero: HeroLook, locale: Locale) -> AppearanceSection {
        let strings = Strings(locale: locale)
        let shown = appearance.asNamed(on: hero)
        let offered = options.filter { $0.part != .dad(.glasses) || $0.id != Self.herosOwnGlasses || hero.hasOwnGlasses }
        return AppearanceSection(
            title: strings.text("Your look"),
            rows: DadAppearance.Part.allCases.map { part in
                AppearanceRow(
                    id: part.rawValue,
                    title: strings.text(part.title),
                    options: offered.filter { $0.part == .dad(part) }.map {
                        AppearanceOptionModel(id: $0.id, title: $0.title.resolved(for: locale))
                    },
                    selectedID: shown.optionID(for: part)
                )
            }
        )
    }

    private static let herosOwnGlasses = DadAppearance(glasses: .heros).optionID(for: .glasses)
}

private extension DadAppearance {
    /// This look in the choices the menus name on `hero`: what 1.0 stored for the glasses reads as what he is drawn
    /// with, the hero's own pair, or none or round on a hero without one (ADR-0131 §8).
    func asNamed(on hero: HeroLook) -> DadAppearance {
        var look = self
        switch glasses {
        case .heros: look.glasses = hero.hasOwnGlasses ? .heros : .off
        case .roundUnderHeros: look.glasses = hero.hasOwnGlasses ? .heros : .round
        case .off, .round, .square: break
        }
        return look
    }
}

/// One part of the look: its name, its options and the one chosen.
public struct AppearanceRow: Equatable, Identifiable, Sendable {
    /// The part, as the content names it: "hair" is the dad's, "childHair" a child's (`LookPart`).
    public let id: String
    public let title: String
    public let options: [AppearanceOptionModel]
    public let selectedID: String
}

public struct AppearanceOptionModel: Equatable, Identifiable, Sendable {
    public let id: String
    public let title: String
}

private extension DadAppearance.Part {
    /// The row's name in the String Catalog.
    var title: String.LocalizationValue {
        switch self {
        case .hair: "Hair"
        case .hairColor: "Hair colour"
        case .beard: "Beard"
        case .glasses: "Glasses"
        }
    }
}

public struct HeroOption: Equatable, Identifiable, Sendable {
    public let id: String
    public let title: String
    public let tagline: String
    public let look: HeroLook
}
