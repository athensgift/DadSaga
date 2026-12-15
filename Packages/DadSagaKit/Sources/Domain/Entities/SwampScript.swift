/// One line of the Swamp's night, shown over the picture and read by VoiceOver (ADR-0133 §3).
public struct SwampLine: Hashable, Sendable {
    public let text: LocalizedText
    /// The card a line about health or safety comes from; `nil` for a line that states nothing of the kind.
    public let sourceCardID: String?

    public init(text: LocalizedText, sourceCardID: String? = nil) {
        self.text = text
        self.sourceCardID = sourceCardID
    }
}

/// The words of the Swamp's night (ADR-0133 §3). Every pool has at least one line, and every comfort its reactions:
/// the Data layer checks it when it loads the script.
public struct SwampScript: Hashable, Sendable {
    /// What one comfort says: as it starts, and how the baby took it.
    public struct Reactions: Hashable, Sendable {
        /// Also said when the baby is calm and awake, so it never mentions crying.
        public let during: [SwampLine]
        /// It wasn't tonight's answer. Kind and funny, never "wrong".
        public let tried: [SwampLine]
        /// It was: the crying stops.
        public let answer: [SwampLine]

        public init(during: [SwampLine], tried: [SwampLine], answer: [SwampLine]) {
            self.during = during
            self.tried = tried
            self.answer = answer
        }
    }

    public let opening: [SwampLine]
    public let comforts: [Comfort: Reactions]
    /// While he only holds the baby.
    public let holding: [SwampLine]
    /// After an abrupt move of the phone.
    public let gently: [SwampLine]
    public let awake: [SwampLine]
    public let drowsy: [SwampLine]
    /// He found what the baby wanted.
    public let foundEndings: [SwampLine]
    /// It passed, and nobody knows what it was.
    public let unfoundEndings: [SwampLine]

    public init(
        opening: [SwampLine],
        comforts: [Comfort: Reactions],
        holding: [SwampLine],
        gently: [SwampLine],
        awake: [SwampLine],
        drowsy: [SwampLine],
        foundEndings: [SwampLine],
        unfoundEndings: [SwampLine]
    ) {
        self.opening = opening
        self.comforts = comforts
        self.holding = holding
        self.gently = gently
        self.awake = awake
        self.drowsy = drowsy
        self.foundEndings = foundEndings
        self.unfoundEndings = unfoundEndings
    }

    /// Every pool of lines, with a name for an error or a test to point at.
    public var pools: [(name: String, lines: [SwampLine])] {
        let reactions = Comfort.allCases.flatMap { comfort -> [(name: String, lines: [SwampLine])] in
            let pool = comforts[comfort]
            return [
                ("\(comfort.rawValue).during", pool?.during ?? []),
                ("\(comfort.rawValue).tried", pool?.tried ?? []),
                ("\(comfort.rawValue).answer", pool?.answer ?? [])
            ]
        }
        return [("opening", opening)] + reactions + [
            ("holding", holding), ("gently", gently), ("awake", awake), ("drowsy", drowsy),
            ("foundEndings", foundEndings), ("unfoundEndings", unfoundEndings)
        ]
    }
}
