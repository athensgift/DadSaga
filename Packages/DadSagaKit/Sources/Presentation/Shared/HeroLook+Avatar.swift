import DesignSystem
import HeroArt

extension HeroLook {
    var avatarStyle: HeroAvatar.Style {
        switch self {
        case .hero: .hero
        case .cool: .cool
        case .strong: .strong
        case .smart: .smart
        case .chef: .chef
        case .fixer: .fixer
        }
    }
}

extension CardModel.Kind {
    var cardStyle: QuestCard.Style {
        switch self {
        case .quest: .quest
        case .boss: .boss
        }
    }
}

extension SkinToneChoice {
    var avatarSkin: AvatarSkin {
        switch self {
        case .light: .light
        case .mediumLight: .mediumLight
        case .medium: .medium
        case .mediumDark: .mediumDark
        case .dark: .dark
        }
    }
}

extension DadAppearanceChoice {
    var avatarFeatures: HeroFeatures {
        HeroFeatures(hair: hair.avatar, hairColor: hairColor.avatar, beard: beard.avatar, glasses: glasses.avatar)
    }
}

private extension DadAppearanceChoice.Hair {
    var avatar: HeroFeatures.Hair {
        switch self {
        case .short: .short
        case .curly: .curly
        case .long: .long
        case .shaved: .shaved
        case .thinning: .thinning
        case .afro: .afro
        case .braids: .braids
        case .bun: .bun
        case .ponytail: .ponytail
        case .sidePart: .sidePart
        case .turban: .turban
        }
    }
}

private extension DadAppearanceChoice.HairColor {
    var avatar: HeroFeatures.HairColor {
        switch self {
        case .black: .black
        case .brown: .brown
        case .darkBlond: .darkBlond
        case .blond: .blond
        case .red: .red
        case .grey: .grey
        case .saltAndPepper: .saltAndPepper
        case .white: .white
        }
    }
}

private extension DadAppearanceChoice.Beard {
    var avatar: HeroFeatures.Beard {
        switch self {
        case .none: .none
        case .short: .short
        case .full: .full
        case .moustache: .moustache
        case .goatee: .goatee
        case .stubble: .stubble
        case .long: .long
        }
    }
}

private extension DadAppearanceChoice.Glasses {
    var avatar: HeroFeatures.Glasses {
        switch self {
        case .heros: .heros
        case .roundUnderHeros: .roundUnderHeros
        case .off: .off
        case .round: .round
        case .square: .square
        }
    }
}

extension ChildLookChoice {
    var avatarFeatures: ChildFeatures {
        ChildFeatures(
            hair: hair?.avatar, hairColor: hairColor?.avatar, accessory: accessory?.avatar, glasses: glasses?.avatar
        )
    }
}

private extension ChildLookChoice.Hair {
    var avatar: ChildFeatures.Hair {
        switch self {
        case .little: .little
        case .short: .short
        case .curly: .curly
        case .afro: .afro
        case .long: .long
        case .ponytail: .ponytail
        case .pigtails: .pigtails
        case .braids: .braids
        }
    }
}

private extension ChildLookChoice.HairColor {
    var avatar: ChildFeatures.HairColor {
        switch self {
        case .black: .black
        case .brown: .brown
        case .darkBlond: .darkBlond
        case .blond: .blond
        case .red: .red
        }
    }
}

private extension ChildLookChoice.Accessory {
    var avatar: ChildFeatures.Accessory {
        switch self {
        case .off: .off
        case .bow: .bow
        case .clip: .clip
        case .headband: .headband
        }
    }
}

private extension ChildLookChoice.Glasses {
    var avatar: ChildFeatures.Glasses {
        switch self {
        case .round: .round
        case .square: .square
        }
    }
}

extension CompanionStage {
    /// `nil` for a child not born yet, who is drawn as a mark (`CompanionFigure`).
    var avatarStage: ChildAvatar.Stage? {
        switch self {
        case .onTheWay: nil
        case .baby: .baby
        case .toddler: .toddler
        case .preschooler: .preschooler
        case .kid: .kid
        }
    }
}

extension GenderChoice {
    var avatarGender: ChildAvatar.Gender {
        switch self {
        case .boy: .boy
        case .girl: .girl
        }
    }
}

extension HeroGearLook {
    var heroItem: HeroItem {
        switch self {
        case .burpCloth: .burpCloth
        case .burpClothGold: .burpClothGold
        case .mug: .mug
        case .thermos: .thermos
        case .duck: .duck
        case .blocks: .blocks
        case .diaperBag: .diaperBag
        case .megaBag: .megaBag
        }
    }
}

extension Set where Element == CompanionTrait {
    var avatarTraits: ChildAvatar.Traits {
        reduce(into: []) { traits, trait in
            switch trait {
            case .smile: traits.insert(.smile)
            case .tooth: traits.insert(.tooth)
            case .walks: traits.insert(.walks)
            case .partyHat: traits.insert(.partyHat)
            }
        }
    }
}
