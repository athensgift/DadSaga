/// Which avatar a hero class is drawn with, from the content's `look` names. An unknown or missing look
/// (a hero class removed from the content, say) falls back to Super Dad, so the screen never breaks.
public enum HeroLook: Equatable, Sendable {
    case hero, cool, strong, smart, chef, fixer

    init(look: String?) {
        switch look {
        case "cool": self = .cool
        case "strong": self = .strong
        case "smart": self = .smart
        case "chef": self = .chef
        case "fixer": self = .fixer
        default: self = .hero
        }
    }

    /// Whether the hero is drawn with glasses of his own: Cool Dad's shades, Smart Dad's round pair. As `HeroArt` draws
    /// him, which a test checks (ADR-0131 §8).
    var hasOwnGlasses: Bool {
        switch self {
        case .cool, .smart: true
        case .hero, .strong, .chef, .fixer: false
        }
    }
}
