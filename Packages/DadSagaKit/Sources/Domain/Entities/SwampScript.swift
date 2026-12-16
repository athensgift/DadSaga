/// The words of the Swamp's night (ADR-0133 §3). Every pool has at least one line, and every comfort its reactions:
/// the Data layer checks it when it loads the script.
public struct SwampScript: Hashable, Sendable {
    /// What one comfort says: as it starts, and how the baby took it.
    public struct Reactions: Hashable, Sendable {
        /// Also said when the baby is calm and awake, so it never mentions crying.
        public let during: [GameLine]
        /// It wasn't tonight's answer. Kind and funny, never "wrong".
        public let tried: [GameLine]
        /// It was: the crying stops.
        public let answer: [GameLine]

        public init(during: [GameLine], tried: [GameLine], answer: [GameLine]) {
            self.during = during
            self.tried = tried
            self.answer = answer
        }
    }

    public let opening: [GameLine]
    public let comforts: [Comfort: Reactions]
    /// While he only holds the baby.
    public let holding: [GameLine]
    /// After an abrupt move of the phone.
    public let gently: [GameLine]
    public let awake: [GameLine]
    public let drowsy: [GameLine]
    /// He found what the baby wanted.
    public let foundEndings: [GameLine]
    /// It passed, and nobody knows what it was.
    public let unfoundEndings: [GameLine]

    public init(
        opening: [GameLine],
        comforts: [Comfort: Reactions],
        holding: [GameLine],
        gently: [GameLine],
        awake: [GameLine],
        drowsy: [GameLine],
        foundEndings: [GameLine],
        unfoundEndings: [GameLine]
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
    public var pools: [(name: String, lines: [GameLine])] {
        let reactions = Comfort.allCases.flatMap { comfort -> [(name: String, lines: [GameLine])] in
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
