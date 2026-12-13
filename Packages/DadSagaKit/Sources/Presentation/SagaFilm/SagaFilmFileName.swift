import Foundation

/// The film's file name: "DadSaga-<name>.mp4", or "DadSaga.mp4", in ASCII with no spaces, so every receiver reads it
/// as it is; Gmail encodes any other and iPhone Mail can't open what it sends (ADR-0126 §3). Android names its films
/// by the same rule, letter for letter.
enum SagaFilmFileName {
    private static let app = "DadSaga"
    private static let fileExtension = ".mp4"
    private static let longestName = 40

    /// Greek letters, one by one, no digraphs. A capital is its small letter's spelling with the first letter capital.
    private static let greek: [Character: String] = [
        "α": "a", "β": "v", "γ": "g", "δ": "d", "ε": "e", "ζ": "z", "η": "i", "θ": "th", "ι": "i", "κ": "k",
        "λ": "l", "μ": "m", "ν": "n", "ξ": "x", "ο": "o", "π": "p", "ρ": "r", "σ": "s", "ς": "s", "τ": "t",
        "υ": "y", "φ": "f", "χ": "ch", "ψ": "ps", "ω": "o"
    ]

    static func forChild(_ childName: String) -> String {
        var name = ""
        var pendingHyphen = false
        // Scalar by scalar, as Android walks code points: an emoji or a letter with its marks is several of them.
        for scalar in childName.decomposedStringWithCanonicalMapping.unicodeScalars {
            if scalar.properties.generalCategory.isMark { continue }
            guard let spelled = latin(scalar) else {
                pendingHyphen = !name.isEmpty
                continue
            }
            if pendingHyphen {
                name += "-"
                pendingHyphen = false
            }
            name += spelled
        }
        name = String(name.prefix(longestName))
        while name.hasSuffix("-") {
            name.removeLast()
        }
        return (name.isEmpty ? app : "\(app)-\(name)") + fileExtension
    }

    /// The scalar in ASCII letters or digits, or `nil` for what becomes a hyphen.
    private static func latin(_ scalar: Unicode.Scalar) -> String? {
        if scalar.isASCII, scalar.properties.isAlphabetic || ("0"..."9").contains(scalar) {
            return String(scalar)
        }
        // Only the Greek letters of the table: Α to ω, so no symbol such as ϴ is spelled by its lowercase.
        guard (0x391...0x3C9).contains(scalar.value) else { return nil }
        let small = Character(String(scalar).lowercased())
        guard let spelled = greek[small] else { return nil }
        return String(scalar).lowercased() == String(scalar) ? spelled : spelled.prefix(1).uppercased() + spelled.dropFirst()
    }
}

private extension Unicode.GeneralCategory {
    var isMark: Bool {
        self == .nonspacingMark || self == .spacingMark || self == .enclosingMark
    }
}
