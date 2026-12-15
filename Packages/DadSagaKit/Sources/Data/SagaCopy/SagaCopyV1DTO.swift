import Application
import Domain
import Foundation

// Format 1 of a copy of the saga (ADR-0057 §3, §4), as 1.0 wrote it. FROZEN: every copy in format 1 is read with exactly
// these types, and a change to what a copy holds is a new format (`SagaCopyV2DTO`), which takes from here the parts it
// doesn't change. It is still written, for a saga it can name whole (ADR-0131 §5).
//
// `hero.id`, each child's `removed` and each entry's `author` are required (ADR-0065 §5), so a copy made before they
// were added is damaged: nothing had shipped, and no reader is kept for those.
//
// Every value is spelled out by a switch, never by a Swift `rawValue` alone, so renaming a case in the Domain can't
// change the file. A value format 1 doesn't know throws `.damaged`: an older app never restores less than the file holds
// without saying so.

/// Only what every format's manifest has, read first so a newer format is refused before anything else is.
struct SagaCopyManifestHead: Decodable {
    let kind: String
    let formatVersion: Int
}

/// The manifest of formats 1 and 2, which differ only in `saga.json`.
struct SagaCopyManifestV1: Codable, Equatable {
    let kind: String
    let formatVersion: Int
    /// Seconds since 1 January 2001, as `Date` holds them, so a date comes back exactly.
    let madeAt: Double
    /// The version and build that wrote it, such as `1.0 (12)`, so a later version can read around a faulty build's
    /// files.
    let app: String
    /// How many `photos/` entries follow `saga.json`.
    let photoCount: Int
}

struct SagaCopySagaV1: Codable, Equatable {
    struct Hero: Codable, Equatable {
        /// `PlayerProfile.id`: whoever restores the copy becomes this player (ADR-0065 §6).
        let id: UUID
        let classID: String
        let skinTone: String
        let hair: String
        let hairColor: String
        let beard: String
        let glasses: String
        let hasPartner: Bool
    }

    struct Child: Codable, Equatable {
        let id: UUID
        let name: String
        /// `yyyy-MM-dd`; absent while the child is not born yet.
        let birthDay: String?
        let gender: String
        let skinTone: String
        /// Removed from the family (ADR-0065 §4). This version writes them after the family; it reads them anywhere in
        /// `children`, as a later version may write them.
        let removed: Bool
    }

    struct Entry: Codable, Equatable {
        let id: UUID
        /// Who recorded it: a hero's id, this copy's or a partner's (ADR-0065 §5).
        let author: UUID
        /// `quest`, `boss` or `first`.
        let kind: String
        /// As stored, known to this version or not (ADR-0057 §5).
        let contentID: String
        let childID: UUID
        /// Seconds since 1 January 2001.
        let date: Double
        let note: String?
        /// Photo ids, in the dad's order; each has its `photos/<id>.jpg` entry.
        let photos: [String]
    }

    struct WardrobeChoice: Codable, Equatable {
        let skill: String
        /// `hidden` or `item`; automatic is not written.
        let choice: String
        let itemID: String?
    }

    struct Standing: Codable, Equatable {
        let titleID: String?
        let seenTitleID: String?
    }

    let hero: Hero
    let children: [Child]
    let entries: [Entry]
    let wardrobe: [WardrobeChoice]
    let standing: Standing
    let answeredOccasionIDs: [String]
}

/// The checksums of formats 1 and 2.
struct SagaCopyChecksumsV1: Codable, Equatable {
    /// SHA-256 of each entry before `checksums.json`, in lowercase hex, by path.
    let sha256: [String: String]
}

// MARK: - Mapping

extension SagaCopyManifestV1 {
    init(copy: SagaCopy, app: String, formatVersion: Int) {
        self.init(
            kind: SagaCopyFormat.kind,
            formatVersion: formatVersion,
            madeAt: copy.madeAt.timeIntervalSinceReferenceDate,
            app: app,
            photoCount: copy.saga.photoIDs.count
        )
    }
}

extension SagaCopySagaV1 {
    /// Nil when the saga holds something format 1 has no name for: a look 1.0 didn't have (ADR-0131 §5).
    init?(copy: SagaCopy) {
        let profile = copy.saga.profile
        let look = profile.dadAppearance
        let family = profile.children + profile.removedChildren
        guard let hair = SagaCopyNamesV1.name(of: look.hair), let hairColor = SagaCopyNamesV1.name(of: look.hairColor),
              let beard = SagaCopyNamesV1.name(of: look.beard), let glasses = SagaCopyNamesV1.name(of: look.glasses),
              family.allSatisfy({ $0.look == ChildLook() }) else { return nil }
        hero = Hero(
            id: profile.id, classID: profile.heroClassID, skinTone: SagaCopyNamesV1.name(of: profile.dadSkinTone),
            hair: hair, hairColor: hairColor, beard: beard, glasses: glasses, hasPartner: profile.hasPartner
        )
        children = profile.children.map { Child($0, removed: false) }
            + profile.removedChildren.map { Child($0, removed: true) }
        entries = copy.saga.events.map(Entry.init)
        wardrobe = WardrobeChoice.all(of: copy.saga.outfit)
        standing = Standing(titleID: copy.saga.kept.titleID, seenTitleID: copy.saga.kept.seenTitleID)
        answeredOccasionIDs = copy.answeredOccasionIDs.sorted()
    }

    /// Throws `.damaged` for any value format 1 doesn't have.
    func toDomain(madeAt: Date) throws(SagaCopyError) -> SagaCopy {
        let look = DadAppearance(
            hair: try SagaCopyNamesV1.hair(hero.hair), hairColor: try SagaCopyNamesV1.hairColor(hero.hairColor),
            beard: try SagaCopyNamesV1.beard(hero.beard), glasses: try SagaCopyNamesV1.glasses(hero.glasses)
        )
        var family: [Domain.Child] = []
        var removed: [Domain.Child] = []
        for child in children {
            let read = Domain.Child(
                id: child.id, name: child.name, birthDay: try SagaCopyNamesV1.birthDay(child.birthDay),
                gender: try SagaCopyNamesV1.gender(child.gender), skinTone: try SagaCopyNamesV1.skinTone(child.skinTone)
            )
            if child.removed { removed.append(read) } else { family.append(read) }
        }
        let saga = StoredSaga(
            profile: PlayerProfile(
                id: hero.id, children: family, heroClassID: hero.classID,
                dadSkinTone: try SagaCopyNamesV1.skinTone(hero.skinTone), dadAppearance: look,
                hasPartner: hero.hasPartner, removedChildren: removed
            ),
            events: try Entry.events(entries),
            outfit: try WardrobeChoice.outfit(wardrobe),
            kept: KeptStanding(titleID: standing.titleID, seenTitleID: standing.seenTitleID)
        )
        return SagaCopy(saga: saga, answeredOccasionIDs: Set(answeredOccasionIDs), madeAt: madeAt)
    }
}

private extension SagaCopySagaV1.Child {
    init(_ child: Domain.Child, removed: Bool) {
        self.init(
            id: child.id, name: child.name, birthDay: child.birthDay.map(SagaCopyNamesV1.name(of:)),
            gender: SagaCopyNamesV1.name(of: child.gender), skinTone: SagaCopyNamesV1.name(of: child.skinTone),
            removed: removed
        )
    }
}

extension SagaCopySagaV1.Entry {
    init(_ event: ProgressEvent) {
        let (kind, contentID) = SagaCopyNamesV1.names(of: event.kind)
        self.init(
            id: event.id, author: event.authorID, kind: kind, contentID: contentID, childID: event.childID,
            date: event.date.timeIntervalSinceReferenceDate, note: event.note, photos: event.photoIDs
        )
    }

    static func events(_ entries: [Self]) throws(SagaCopyError) -> [ProgressEvent] {
        var events: [ProgressEvent] = []
        for entry in entries {
            events.append(ProgressEvent(
                id: entry.id, authorID: entry.author, kind: try SagaCopyNamesV1.kind(entry.kind, contentID: entry.contentID),
                childID: entry.childID,
                date: Date(timeIntervalSinceReferenceDate: entry.date), note: entry.note, photoIDs: entry.photos
            ))
        }
        return events
    }
}

extension SagaCopySagaV1.WardrobeChoice {
    static func all(of outfit: Outfit) -> [Self] {
        Skill.allCases.compactMap { skill in
            switch outfit.choice(for: skill) {
            case .automatic: nil
            case .hidden: Self(skill: SagaCopyNamesV1.name(of: skill), choice: "hidden", itemID: nil)
            case .item(let id): Self(skill: SagaCopyNamesV1.name(of: skill), choice: "item", itemID: id)
            }
        }
    }

    static func outfit(_ wardrobe: [Self]) throws(SagaCopyError) -> Outfit {
        var outfit = Outfit()
        for choice in wardrobe {
            let skill = try SagaCopyNamesV1.skill(choice.skill)
            guard outfit.choices[skill] == nil else { throw .damaged }
            switch (choice.choice, choice.itemID) {
            case ("hidden", nil): outfit.choices[skill] = .hidden
            case ("item", let id?): outfit.choices[skill] = .item(id)
            default: throw .damaged
            }
        }
        return outfit
    }
}

/// Format 1's names for the Domain's values, both ways. A value with no name here gives nil, which decides that the copy
/// is written in a later format: no list of "new" values is kept by hand (ADR-0131 §5).
enum SagaCopyNamesV1 {
    static func name(of tone: SkinTone) -> String {
        switch tone {
        case .light: "light"
        case .mediumLight: "mediumLight"
        case .medium: "medium"
        case .mediumDark: "mediumDark"
        case .dark: "dark"
        }
    }

    static func skinTone(_ name: String) throws(SagaCopyError) -> SkinTone {
        switch name {
        case "light": .light
        case "mediumLight": .mediumLight
        case "medium": .medium
        case "mediumDark": .mediumDark
        case "dark": .dark
        default: throw .damaged
        }
    }

    static func name(of gender: Gender) -> String {
        switch gender {
        case .boy: "boy"
        case .girl: "girl"
        }
    }

    static func gender(_ name: String) throws(SagaCopyError) -> Gender {
        switch name {
        case "boy": .boy
        case "girl": .girl
        default: throw .damaged
        }
    }

    static func name(of hair: DadAppearance.Hair) -> String? {
        switch hair {
        case .short: "short"
        case .curly: "curly"
        case .long: "long"
        case .shaved: "shaved"
        default: nil
        }
    }

    static func hair(_ name: String) throws(SagaCopyError) -> DadAppearance.Hair {
        switch name {
        case "short": .short
        case "curly": .curly
        case "long": .long
        case "shaved": .shaved
        default: throw .damaged
        }
    }

    static func name(of color: DadAppearance.HairColor) -> String? {
        switch color {
        case .black: "black"
        case .brown: "brown"
        case .blond: "blond"
        case .red: "red"
        case .grey: "grey"
        default: nil
        }
    }

    static func hairColor(_ name: String) throws(SagaCopyError) -> DadAppearance.HairColor {
        switch name {
        case "black": .black
        case "brown": .brown
        case "blond": .blond
        case "red": .red
        case "grey": .grey
        default: throw .damaged
        }
    }

    static func name(of beard: DadAppearance.Beard) -> String? {
        switch beard {
        case .none: "none"
        case .short: "short"
        case .full: "full"
        default: nil
        }
    }

    static func beard(_ name: String) throws(SagaCopyError) -> DadAppearance.Beard {
        switch name {
        case "none": DadAppearance.Beard.none
        case "short": .short
        case "full": .full
        default: throw .damaged
        }
    }

    static func name(of glasses: DadAppearance.Glasses) -> String? {
        switch glasses {
        case .heros: "none"
        case .roundUnderHeros: "round"
        default: nil
        }
    }

    static func glasses(_ name: String) throws(SagaCopyError) -> DadAppearance.Glasses {
        switch name {
        case "none": .heros
        case "round": .roundUnderHeros
        default: throw .damaged
        }
    }

    static func name(of skill: Skill) -> String {
        switch skill {
        case .care: "care"
        case .play: "play"
        case .patience: "patience"
        case .resilience: "resilience"
        }
    }

    static func skill(_ name: String) throws(SagaCopyError) -> Skill {
        switch name {
        case "care": .care
        case "play": .play
        case "patience": .patience
        case "resilience": .resilience
        default: throw .damaged
        }
    }

    static func names(of kind: ProgressEvent.Kind) -> (kind: String, contentID: String) {
        switch kind {
        case .quest(let id): ("quest", id)
        case .boss(let id): ("boss", id)
        case .first(let id): ("first", id)
        }
    }

    static func kind(_ name: String, contentID: String) throws(SagaCopyError) -> ProgressEvent.Kind {
        switch name {
        case "quest": .quest(id: contentID)
        case "boss": .boss(id: contentID)
        case "first": .first(id: contentID)
        default: throw .damaged
        }
    }

    static func name(of day: CalendarDay) -> String {
        String(format: "%04d-%02d-%02d", day.year, day.month, day.day)
    }

    static func birthDay(_ name: String?) throws(SagaCopyError) -> CalendarDay? {
        guard let name else { return nil }
        return try day(name)
    }

    /// Only `yyyy-MM-dd` naming a day the Gregorian calendar has.
    static func day(_ name: String) throws(SagaCopyError) -> CalendarDay {
        let parts = name.split(separator: "-", omittingEmptySubsequences: false)
        guard parts.count == 3, parts[0].count == 4, parts[1].count == 2, parts[2].count == 2,
              parts.allSatisfy({ $0.allSatisfy(\.isASCII) && $0.allSatisfy(\.isNumber) }),
              let year = Int(parts[0]), let month = Int(parts[1]), let day = Int(parts[2]),
              let calendarDay = CalendarDay(year: year, month: month, day: day) else { throw .damaged }
        return calendarDay
    }
}
