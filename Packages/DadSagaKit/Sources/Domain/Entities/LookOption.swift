/// A part of a look that has options: one of the dad's, or one of a child's (ADR-0131 §3).
public enum LookPart: CaseIterable, Hashable, Sendable {
    case dad(DadAppearance.Part)
    case child(ChildLook.Part)

    public static let allCases = DadAppearance.Part.allCases.map(LookPart.dad) + ChildLook.Part.allCases.map(LookPart.child)

    /// The part the content names `rawValue`, or `nil` when there is none.
    public init?(rawValue: String) {
        guard let part = Self.allCases.first(where: { $0.rawValue == rawValue }) else { return nil }
        self = part
    }

    /// As the content names it: "hair" is the dad's, "childHair" a child's.
    public var rawValue: String {
        switch self {
        case .dad(let part): part.rawValue
        case .child(let part): part.rawValue
        }
    }

    /// Every option of the part. The content must list exactly these, in an order of its own.
    public var optionIDs: [String] {
        switch self {
        case .dad(let part): DadAppearance.optionIDs(for: part)
        case .child(let part): ChildLook.optionIDs(for: part)
        }
    }
}

/// The name of one look option, from the content. Its id is unique within its part only.
public struct LookOption: Hashable, Sendable {
    public let part: LookPart
    public let id: String
    public let title: LocalizedText

    public init(part: LookPart, id: String, title: LocalizedText) {
        self.part = part
        self.id = id
        self.title = title
    }
}
