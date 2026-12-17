import Domain
import Foundation

/// UI text from the shared String Catalog, in Greek or English (ADR-0027). Presenters hold one, built from their locale.
public struct Strings: Sendable {
    /// The full locale, for formatting dates and numbers.
    public let locale: Locale
    /// "el" or "en", by the same rule as content.
    private let lookup: Locale
    /// That language's own table. Asked through the whole bundle, a language that isn't the app's is read from its file
    /// again for every text.
    private let table: Bundle

    private static let tables = Dictionary(uniqueKeysWithValues: Bundle.module.localizations.compactMap { language in
        Bundle.module.url(forResource: language, withExtension: "lproj").flatMap(Bundle.init(url:)).map { (language, $0) }
    })

    public init(locale: Locale = .current) {
        self.locale = locale
        let language = LocalizedText.languageCode(for: locale)
        lookup = Locale(identifier: language)
        table = Self.tables[language] ?? .module
    }

    /// The catalog entry for `key`: its English text, with `\(…)` values filled in.
    public func text(_ key: String.LocalizationValue) -> String {
        #if DEBUG
        let sentinel = "\u{1}missing", name = LocalizedStringResource(key).key
        assert(
            table.localizedString(forKey: name, value: sentinel, table: nil) != sentinel,
            "Missing from Localizable.xcstrings: \(name)"
        )
        #endif
        return String(localized: key, bundle: table, locale: lookup)
    }

    /// The skill's name, e.g. "Φροντίδα" or "Care".
    public func skill(_ skill: Skill) -> String {
        switch skill {
        case .care: text("Care")
        case .play: text("Play")
        case .patience: text("Patience")
        case .resilience: text("Resilience")
        }
    }

    /// What doing a card grew, e.g. "Η υπομονή σου μεγάλωσε" or "Your patience grew". Never a number (ADR-0055 §6).
    public func skillGrew(_ skill: Skill) -> String {
        switch skill {
        case .care: text("Your care grew")
        case .play: text("Your play grew")
        case .patience: text("Your patience grew")
        case .resilience: text("Your resilience grew")
        }
    }

    /// A short day, e.g. "18 Νοε" or "Nov 18", in the full locale.
    public func day(_ date: Date) -> String {
        date.formatted(Date.FormatStyle(locale: locale).day().month(.abbreviated))
    }
}
