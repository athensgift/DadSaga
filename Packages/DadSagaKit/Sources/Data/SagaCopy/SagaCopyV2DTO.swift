import Application
import Domain
import Foundation

// Format 2 of a copy of the saga (ADR-0131 §5): format 1 with a child's look, and names for the looks 1.0 didn't have.
// Written only for a saga format 1 can't name whole. Changed in place until a 1.1 build is on TestFlight, and FROZEN
// after, as format 1 is. What didn't change is format 1's own: the hero's keys, the entries, the wardrobe, the titles,
// the manifest, the checksums and the names of every other value.

struct SagaCopySagaV2: Codable, Equatable {
    struct Child: Codable, Equatable {
        let id: UUID
        let name: String
        /// `yyyy-MM-dd`; absent while the child is not born yet.
        let birthDay: String?
        let gender: String
        let skinTone: String
        /// The look's parts (`ChildLook`); absent: not chosen.
        let hair: String?
        let hairColor: String?
        let accessory: String?
        let glasses: String?
        /// Removed from the family (ADR-0065 §4), as in format 1.
        let removed: Bool
    }

    let hero: SagaCopySagaV1.Hero
    let children: [Child]
    let entries: [SagaCopySagaV1.Entry]
    let wardrobe: [SagaCopySagaV1.WardrobeChoice]
    let standing: SagaCopySagaV1.Standing
    let answeredOccasionIDs: [String]
}

// MARK: - Mapping

extension SagaCopySagaV2 {
    init(copy: SagaCopy) {
        let profile = copy.saga.profile
        let look = profile.dadAppearance
        hero = SagaCopySagaV1.Hero(
            id: profile.id, classID: profile.heroClassID, skinTone: SagaCopyNamesV1.name(of: profile.dadSkinTone),
            hair: SagaCopyNamesV2.name(of: look.hair), hairColor: SagaCopyNamesV2.name(of: look.hairColor),
            beard: SagaCopyNamesV2.name(of: look.beard), glasses: SagaCopyNamesV2.name(of: look.glasses),
            hasPartner: profile.hasPartner
        )
        children = profile.children.map { Child($0, removed: false) }
            + profile.removedChildren.map { Child($0, removed: true) }
        entries = copy.saga.events.map(SagaCopySagaV1.Entry.init)
        wardrobe = SagaCopySagaV1.WardrobeChoice.all(of: copy.saga.outfit)
        standing = SagaCopySagaV1.Standing(titleID: copy.saga.kept.titleID, seenTitleID: copy.saga.kept.seenTitleID)
        answeredOccasionIDs = copy.answeredOccasionIDs.sorted()
    }

    /// Throws `.damaged` for any value format 2 doesn't have.
    func toDomain(madeAt: Date) throws(SagaCopyError) -> SagaCopy {
        let look = DadAppearance(
            hair: try SagaCopyNamesV2.hair(hero.hair), hairColor: try SagaCopyNamesV2.hairColor(hero.hairColor),
            beard: try SagaCopyNamesV2.beard(hero.beard), glasses: try SagaCopyNamesV2.glasses(hero.glasses)
        )
        var family: [Domain.Child] = []
        var removed: [Domain.Child] = []
        for child in children {
            let read = try child.toDomain()
            if child.removed { removed.append(read) } else { family.append(read) }
        }
        let saga = StoredSaga(
            profile: PlayerProfile(
                id: hero.id, children: family, heroClassID: hero.classID,
                dadSkinTone: try SagaCopyNamesV1.skinTone(hero.skinTone), dadAppearance: look,
                hasPartner: hero.hasPartner, removedChildren: removed
            ),
            events: try SagaCopySagaV1.Entry.events(entries),
            outfit: try SagaCopySagaV1.WardrobeChoice.outfit(wardrobe),
            kept: KeptStanding(titleID: standing.titleID, seenTitleID: standing.seenTitleID)
        )
        return SagaCopy(saga: saga, answeredOccasionIDs: Set(answeredOccasionIDs), madeAt: madeAt)
    }
}

private extension SagaCopySagaV2.Child {
    init(_ child: Domain.Child, removed: Bool) {
        self.init(
            id: child.id, name: child.name, birthDay: child.birthDay.map(SagaCopyNamesV1.name(of:)),
            gender: SagaCopyNamesV1.name(of: child.gender), skinTone: SagaCopyNamesV1.name(of: child.skinTone),
            hair: child.look.hair.map(SagaCopyNamesV2.name(of:)),
            hairColor: child.look.hairColor.map(SagaCopyNamesV2.name(of:)),
            accessory: child.look.accessory.map(SagaCopyNamesV2.name(of:)),
            glasses: child.look.glasses.map(SagaCopyNamesV2.name(of:)), removed: removed
        )
    }

    func toDomain() throws(SagaCopyError) -> Domain.Child {
        var look = ChildLook()
        if let hair { look.hair = try SagaCopyNamesV2.childHair(hair) }
        if let hairColor { look.hairColor = try SagaCopyNamesV2.childHairColor(hairColor) }
        if let accessory { look.accessory = try SagaCopyNamesV2.childAccessory(accessory) }
        if let glasses { look.glasses = try SagaCopyNamesV2.childGlasses(glasses) }
        return Domain.Child(
            id: id, name: name, birthDay: try SagaCopyNamesV1.birthDay(birthDay),
            gender: try SagaCopyNamesV1.gender(gender), skinTone: try SagaCopyNamesV1.skinTone(skinTone), look: look
        )
    }
}

/// Format 2's names for the looks, both ways; every other value keeps format 1's. Each writing switch is exhaustive, so
/// a new case doesn't compile until it has a name: here until a 1.1 build is on TestFlight, in a new
/// format after.
enum SagaCopyNamesV2 {
    // MARK: The dad's

    // swiftlint:disable:next cyclomatic_complexity
    static func name(of hair: DadAppearance.Hair) -> String {
        switch hair {
        case .short: "short"
        case .curly: "curly"
        case .long: "long"
        case .shaved: "shaved"
        case .thinning: "thinning"
        case .afro: "afro"
        case .braids: "braids"
        case .bun: "bun"
        case .ponytail: "ponytail"
        case .sidePart: "sidePart"
        case .turban: "turban"
        }
    }

    // swiftlint:disable:next cyclomatic_complexity
    static func hair(_ name: String) throws(SagaCopyError) -> DadAppearance.Hair {
        switch name {
        case "short": .short
        case "curly": .curly
        case "long": .long
        case "shaved": .shaved
        case "thinning": .thinning
        case "afro": .afro
        case "braids": .braids
        case "bun": .bun
        case "ponytail": .ponytail
        case "sidePart": .sidePart
        case "turban": .turban
        default: throw .damaged
        }
    }

    static func name(of color: DadAppearance.HairColor) -> String {
        switch color {
        case .black: "black"
        case .brown: "brown"
        case .darkBlond: "darkBlond"
        case .blond: "blond"
        case .red: "red"
        case .grey: "grey"
        case .saltAndPepper: "saltAndPepper"
        case .white: "white"
        }
    }

    static func hairColor(_ name: String) throws(SagaCopyError) -> DadAppearance.HairColor {
        switch name {
        case "black": .black
        case "brown": .brown
        case "darkBlond": .darkBlond
        case "blond": .blond
        case "red": .red
        case "grey": .grey
        case "saltAndPepper": .saltAndPepper
        case "white": .white
        default: throw .damaged
        }
    }

    static func name(of beard: DadAppearance.Beard) -> String {
        switch beard {
        case .none: "none"
        case .short: "short"
        case .full: "full"
        case .moustache: "moustache"
        case .goatee: "goatee"
        case .stubble: "stubble"
        case .long: "long"
        }
    }

    static func beard(_ name: String) throws(SagaCopyError) -> DadAppearance.Beard {
        switch name {
        case "none": DadAppearance.Beard.none
        case "short": .short
        case "full": .full
        case "moustache": .moustache
        case "goatee": .goatee
        case "stubble": .stubble
        case "long": .long
        default: throw .damaged
        }
    }

    static func name(of glasses: DadAppearance.Glasses) -> String {
        switch glasses {
        case .heros: "none"
        case .roundUnderHeros: "round"
        case .off: "off"
        case .round: "roundFrames"
        case .square: "square"
        }
    }

    static func glasses(_ name: String) throws(SagaCopyError) -> DadAppearance.Glasses {
        switch name {
        case "none": .heros
        case "round": .roundUnderHeros
        case "off": .off
        case "roundFrames": .round
        case "square": .square
        default: throw .damaged
        }
    }

    // MARK: A child's

    static func name(of hair: ChildLook.Hair) -> String {
        switch hair {
        case .little: "little"
        case .short: "short"
        case .curly: "curly"
        case .afro: "afro"
        case .long: "long"
        case .ponytail: "ponytail"
        case .pigtails: "pigtails"
        case .braids: "braids"
        }
    }

    static func childHair(_ name: String) throws(SagaCopyError) -> ChildLook.Hair {
        switch name {
        case "little": .little
        case "short": .short
        case "curly": .curly
        case "afro": .afro
        case "long": .long
        case "ponytail": .ponytail
        case "pigtails": .pigtails
        case "braids": .braids
        default: throw .damaged
        }
    }

    static func name(of color: ChildLook.HairColor) -> String {
        switch color {
        case .black: "black"
        case .brown: "brown"
        case .darkBlond: "darkBlond"
        case .blond: "blond"
        case .red: "red"
        }
    }

    static func childHairColor(_ name: String) throws(SagaCopyError) -> ChildLook.HairColor {
        switch name {
        case "black": .black
        case "brown": .brown
        case "darkBlond": .darkBlond
        case "blond": .blond
        case "red": .red
        default: throw .damaged
        }
    }

    static func name(of accessory: ChildLook.Accessory) -> String {
        switch accessory {
        case .off: "none"
        case .bow: "bow"
        case .clip: "clip"
        case .headband: "headband"
        }
    }

    static func childAccessory(_ name: String) throws(SagaCopyError) -> ChildLook.Accessory {
        switch name {
        case "none": .off
        case "bow": .bow
        case "clip": .clip
        case "headband": .headband
        default: throw .damaged
        }
    }

    static func name(of glasses: ChildLook.Glasses) -> String {
        switch glasses {
        case .round: "round"
        case .square: "square"
        }
    }

    static func childGlasses(_ name: String) throws(SagaCopyError) -> ChildLook.Glasses {
        switch name {
        case "round": .round
        case "square": .square
        default: throw .damaged
        }
    }
}
