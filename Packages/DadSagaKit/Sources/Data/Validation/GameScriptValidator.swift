import Domain
import Foundation

/// Checks a game's script as it loads (ADR-0136 §1). A game says one line of a pool at each moment, so none may be
/// empty, nor any line blank in a language. That each source is a real card is a test's: the games don't read the
/// catalog (ADR-0133 §3).
enum GameScriptValidator {
    /// Throws `ContentDataError.emptyText` with the pool's name.
    static func validate(_ pools: [(name: String, lines: [GameLine])]) throws {
        for (name, lines) in pools {
            let texts = lines.flatMap { [$0.text.el, $0.text.en] }
            guard !texts.isEmpty, texts.allSatisfy({ !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }) else {
                throw ContentDataError.emptyText(itemID: name)
            }
        }
    }
}
