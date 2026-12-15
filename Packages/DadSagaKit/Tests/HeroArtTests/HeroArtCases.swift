import DesignSystem
@testable import HeroArt

/// The figures and shapes `ContractHeroArtTests` records (ADR-0093 §4). Together the figures hold every level of every
/// input, each style cheering once, and the pairs the code ties together.
enum HeroArtCases {
    struct Figure {
        let style: HeroAvatar.Style
        let skin: AvatarSkin
        let features: HeroFeatures
        let items: [HeroItem]
        let medals: Int
        let poseName: String
        let pose: HeroPose
        let isCheering: Bool

        /// One of ADR-0131's looks: named by its whole look.
        var isLook = false

        var name: String {
            let look = isLook ? "-\(features.hairColor)-\(features.beard)-\(features.glasses)" : ""
            return "\(style)-\(features.hair)\(look)-\(poseName)" + (isCheering ? "-cheering" : "")
        }

        var equipment: HeroEquipment { HeroEquipment(items: items, medals: medals) }

        var node: ArtNode {
            HeroFigureArt.figure(
                style: style, skin: skin, features: features, equipment: equipment, pose: pose, isCheering: isCheering
            )
        }
    }

    static let rest = HeroPose.rest
    /// The top of every idle wave.
    static let high = pose(bob: 2.5, breath: 1.02, eyeScale: 1, look: 1.2, sway: 4, glow: 1, pump: 1)
    /// Decimals no binary fraction holds, with the eyes mid-blink: they pin the order of every sum to the bit.
    static let low = pose(bob: -1.7, breath: 0.987, eyeScale: 0.1, look: -0.9, sway: -3.3, glow: 0.15, pump: 0.35)

    // swiftlint:disable:next function_parameter_count
    private static func pose(
        bob: Double, breath: Double, eyeScale: Double, look: Double, sway: Double, glow: Double, pump: Double
    ) -> HeroPose {
        var pose = HeroPose.rest
        pose.bob = bob
        pose.breath = breath
        pose.eyeScale = eyeScale
        pose.look = look
        pose.sway = sway
        pose.glow = glow
        pose.pump = pump
        return pose
    }

    // One row of the table below.
    // swiftlint:disable:next function_parameter_count
    private static func figure(
        _ style: HeroAvatar.Style, _ hair: HeroFeatures.Hair, _ color: HeroFeatures.HairColor,
        _ beard: HeroFeatures.Beard, _ glasses: HeroFeatures.Glasses, _ skin: AvatarSkin, _ items: [HeroItem],
        _ medals: Int, _ pose: String, cheering: Bool = false
    ) -> Figure {
        let poses = ["rest": rest, "high": high, "low": low]
        return Figure(
            style: style, skin: skin,
            features: HeroFeatures(hair: hair, hairColor: color, beard: beard, glasses: glasses),
            items: items, medals: medals, poseName: pose, pose: poses[pose] ?? rest, isCheering: cheering
        )
    }

    static let figures: [Figure] = standing + looks

    /// 1.0's 13 dads: their trees change only by the patch at the temples (ADR-0131 §7).
    private static let standing: [Figure] = [
        figure(.hero, .short, .brown, .full, .heros, .mediumLight, [], 0, "rest"),
        // Cool Dad's shades over his own glasses.
        figure(.cool, .curly, .black, .short, .roundUnderHeros, .dark, [.burpCloth], 1, "rest"),
        // Strong Dad's wide arm, holding the mug and pumping.
        figure(.strong, .long, .blond, .none, .heros, .light, [.mug], 2, "high"),
        // Smart Dad's glasses, without the choice.
        figure(.smart, .shaved, .grey, .full, .heros, .medium, [.duck], 3, "low"),
        figure(.chef, .short, .red, .none, .roundUnderHeros, .mediumDark, [.diaperBag], 4, "rest"),
        // Every legendary item, and medals above four.
        figure(.fixer, .curly, .brown, .short, .roundUnderHeros, .mediumLight, [.burpClothGold, .thermos, .blocks, .megaBag], 6,
               "high"),
        // A shaved Super Dad: no quiff.
        figure(.hero, .shaved, .grey, .short, .roundUnderHeros, .medium, [.thermos], 0, "high", cheering: true),
        figure(.cool, .long, .red, .full, .heros, .light, [.blocks], 2, "low", cheering: true),
        figure(.strong, .short, .black, .short, .roundUnderHeros, .dark, [.burpCloth, .mug, .duck, .diaperBag], 3, "low",
               cheering: true),
        // Two items in one slot: the last is worn.
        figure(.smart, .curly, .blond, .none, .heros, .mediumDark, [.burpCloth, .burpClothGold, .megaBag], 1, "rest",
               cheering: true),
        figure(.chef, .long, .brown, .short, .heros, .medium, [.mug], 0, "high", cheering: true),
        figure(.fixer, .shaved, .black, .none, .roundUnderHeros, .light, [.duck, .diaperBag], 5, "rest", cheering: true),
        // A long-haired Super Dad.
        figure(.hero, .long, .blond, .none, .heros, .dark, [], 1, "low")
    ]

    // One row of the table below.
    // swiftlint:disable:next function_parameter_count
    private static func look(
        _ style: HeroAvatar.Style, _ hair: HeroFeatures.Hair, _ color: HeroFeatures.HairColor,
        _ beard: HeroFeatures.Beard, _ glasses: HeroFeatures.Glasses, _ skin: AvatarSkin, _ pose: String = "rest",
        cheering: Bool = false
    ) -> Figure {
        var figure = figure(style, hair, color, beard, glasses, skin, [], 0, pose, cheering: cheering)
        figure.isLook = true
        return figure
    }

    /// ADR-0131's looks: each new hair free, under a hat and with the band; each new beard; the two mixed colours once
    /// on every kind of hair, some with a beard and some without, the quiff's edge and strand swaying; each choice of
    /// glasses on Smart Dad, Cool Dad and another.
    private static let looks: [Figure] = [
        look(.hero, .thinning, .darkBlond, .moustache, .square, .light),
        look(.cool, .thinning, .saltAndPepper, .stubble, .off, .medium),
        look(.strong, .thinning, .white, .long, .heros, .dark),
        look(.smart, .afro, .black, .goatee, .off, .dark),
        look(.chef, .afro, .white, .full, .square, .mediumDark),
        look(.hero, .afro, .white, .none, .round, .medium),
        look(.strong, .afro, .saltAndPepper, .none, .off, .mediumDark, cheering: true),
        look(.hero, .braids, .white, .moustache, .off, .dark),
        look(.fixer, .braids, .black, .long, .round, .mediumDark),
        look(.strong, .braids, .saltAndPepper, .goatee, .heros, .medium),
        look(.smart, .bun, .saltAndPepper, .full, .square, .mediumLight),
        look(.cool, .bun, .white, .goatee, .round, .light, cheering: true),
        look(.strong, .bun, .darkBlond, .stubble, .square, .medium),
        look(.hero, .ponytail, .brown, .stubble, .off, .medium),
        look(.smart, .ponytail, .white, .short, .square, .dark),
        look(.chef, .ponytail, .saltAndPepper, .none, .off, .light),
        look(.strong, .ponytail, .red, .goatee, .heros, .mediumLight),
        look(.smart, .sidePart, .white, .none, .round, .mediumLight),
        look(.chef, .sidePart, .darkBlond, .long, .off, .light),
        look(.strong, .sidePart, .saltAndPepper, .moustache, .round, .dark),
        look(.smart, .turban, .black, .long, .heros, .medium),
        look(.cool, .turban, .saltAndPepper, .long, .heros, .mediumDark),
        look(.fixer, .turban, .white, .short, .off, .dark),
        look(.strong, .turban, .darkBlond, .full, .heros, .light),
        look(.hero, .short, .white, .stubble, .heros, .medium, "high", cheering: true),
        look(.hero, .short, .saltAndPepper, .short, .heros, .light, "low"),
        look(.hero, .curly, .white, .none, .heros, .dark),
        look(.smart, .curly, .saltAndPepper, .none, .roundUnderHeros, .light),
        look(.hero, .long, .white, .full, .off, .mediumDark),
        look(.chef, .long, .saltAndPepper, .none, .heros, .mediumLight),
        look(.smart, .shaved, .white, .none, .off, .light),
        look(.cool, .shaved, .saltAndPepper, .full, .square, .medium)
    ]

    /// Each custom shape in the rectangle it is drawn in, and in one with an origin off zero and odd sides.
    static let shapes: [(shape: ArtShape, rect: ShapeRect)] = {
        let odd = ShapeRect(x: 1.5, y: 2.25, width: 13.5, height: 9.25)
        let drawn: [(ArtShape, ShapeRect)] = [
            (.trapezoid(topRatio: 0), ShapeRect(x: 0, y: 0, width: 18, height: 20)),
            (.trapezoid(topRatio: 0.5), ShapeRect(x: 0, y: 0, width: 42, height: 37)),
            (.trapezoid(topRatio: 0.55), ShapeRect(x: 0, y: 0, width: 62, height: 58)),
            (.shield, ShapeRect(x: 0, y: 0, width: 21, height: 21)),
            (.crestLetter, ShapeRect(x: 0, y: 0, width: 7, height: 8)),
            (.mouth(openness: 0), ShapeRect(x: 0, y: 0, width: 12, height: 9)),
            (.mouth(openness: 0.35), ShapeRect(x: 0, y: 0, width: 12, height: 9)),
            (.mouth(openness: 1), ShapeRect(x: 0, y: 0, width: 12, height: 9)),
            (.sparkle, ShapeRect(x: 0, y: 0, width: 5, height: 5))
        ]
        return drawn.flatMap { shape, rect in [(shape, rect), (shape, odd)] }
    }()

    /// A child of the golden (ADR-0094).
    struct Child {
        let stage: ChildAvatar.Stage
        let gender: ChildAvatar.Gender
        let skin: AvatarSkin
        let traits: [String]
        var features = ChildFeatures.standard
        let poseName: String
        let pose: HeroPose
        let isCheering: Bool

        static let traitNames: [(String, ChildAvatar.Traits)] = [
            ("smile", .smile), ("tooth", .tooth), ("walks", .walks), ("partyHat", .partyHat)
        ]

        var traitSet: ChildAvatar.Traits {
            ChildAvatar.Traits(Self.traitNames.filter { traits.contains($0.0) }.map(\.1))
        }

        var name: String {
            // The look, when one is chosen, as the dads' names hold theirs.
            let look = features == .standard ? "" : "-" + [
                features.hair.map { "\($0)" }, features.hairColor.map { "\($0)" }, features.accessory.map { "\($0)" },
                features.glasses.map { "\($0)" }
            ].map { $0 ?? "auto" }.joined(separator: "-")
            return "\(stage)-\(gender)\(look)-\(poseName)" + (isCheering ? "-cheering" : "")
                + traits.map { "+\($0)" }.joined()
        }

        var node: ArtNode {
            ChildFigureArt.figure(
                stage: stage, gender: gender, skin: skin, traits: traitSet, features: features, pose: pose,
                isCheering: isCheering
            )
        }
    }

    private static func child(
        _ stage: ChildAvatar.Stage, _ gender: ChildAvatar.Gender, _ skin: AvatarSkin, _ traits: [String],
        _ pose: String, cheering: Bool = false, _ features: ChildFeatures = .standard
    ) -> Child {
        let poses = ["rest": rest, "high": high, "low": low]
        return Child(stage: stage, gender: gender, skin: skin, traits: traits, features: features, poseName: pose,
                     pose: poses[pose] ?? rest, isCheering: cheering)
    }

    static let children: [Child] = todaysChildren + chosenChildren

    /// 1.0's ten, whose trees change only by the girls' pigtails and ponytail (ADR-0131 §7): every stage and gender, each
    /// trait, every skin tone twice, each stage cheering once, a walking baby.
    private static let todaysChildren: [Child] = [
        // The dummy.
        child(.baby, .boy, .mediumLight, [], "rest"),
        child(.baby, .girl, .dark, ["smile"], "high"),
        child(.baby, .boy, .medium, ["tooth", "partyHat"], "low", cheering: true),
        // A baby who walks stands as a toddler.
        child(.baby, .girl, .light, ["walks"], "high"),
        child(.toddler, .boy, .mediumDark, ["partyHat"], "high", cheering: true),
        child(.toddler, .girl, .light, [], "low"),
        child(.preschooler, .boy, .dark, [], "rest"),
        child(.preschooler, .girl, .mediumLight, ["partyHat"], "high", cheering: true),
        child(.kid, .boy, .medium, [], "low", cheering: true),
        child(.kid, .girl, .mediumDark, ["tooth", "partyHat"], "high")
    ]

    /// ADR-0131's: each style a stage can wear, each accessory, each colour and both glasses, some parts
    /// not chosen, a baby with a style he can't wear.
    private static let chosenChildren: [Child] = [
        child(.baby, .boy, .light, [], "rest", .init(hair: .little, hairColor: .red, accessory: .clip, glasses: .round)),
        child(.baby, .girl, .medium, [], "high", .init(hair: .short, hairColor: .black, accessory: .off)),
        child(.baby, .boy, .dark, ["smile"], "low", .init(hair: .curly, accessory: .headband, glasses: .square)),
        child(.baby, .boy, .mediumLight, ["walks"], "rest", .init(hair: .braids, hairColor: .brown, accessory: .bow)),
        child(.toddler, .boy, .light, [], "rest", .init(hair: .little, hairColor: .blond, accessory: .headband)),
        child(.toddler, .girl, .mediumDark, [], "high", .init(hair: .short, accessory: .clip)),
        child(.toddler, .boy, .medium, [], "low", .init(hair: .curly, hairColor: .darkBlond, accessory: .bow)),
        child(.toddler, .girl, .dark, ["partyHat"], "rest", .init(hair: .afro, glasses: .round)),
        child(.toddler, .boy, .mediumLight, [], "high", .init(hair: .long, hairColor: .brown, accessory: .off)),
        child(.toddler, .girl, .light, [], "high", .init(hair: .ponytail, hairColor: .red, glasses: .square)),
        child(.toddler, .boy, .dark, [], "rest", .init(hair: .pigtails, accessory: .headband)),
        child(.toddler, .girl, .mediumDark, [], "low", .init(hair: .braids, hairColor: .black, accessory: .clip)),
        child(.preschooler, .girl, .mediumLight, [], "rest", .init(hair: .little, accessory: .clip)),
        child(.preschooler, .girl, .light, [], "high", .init(hair: .short, hairColor: .blond, glasses: .round)),
        child(.preschooler, .boy, .mediumDark, [], "rest", .init(hair: .curly, accessory: .headband)),
        child(.preschooler, .girl, .dark, [], "high", .init(hair: .afro, accessory: .bow, glasses: .square)),
        child(.preschooler, .girl, .medium, [], "low", .init(hair: .long, hairColor: .darkBlond)),
        child(.preschooler, .boy, .light, [], "high", .init(hair: .ponytail, hairColor: .red, accessory: .clip)),
        child(.preschooler, .boy, .mediumLight, ["partyHat"], "high", .init(hair: .pigtails, hairColor: .brown)),
        child(.preschooler, .girl, .dark, [], "high", .init(hair: .braids, accessory: .off)),
        child(.kid, .boy, .medium, [], "rest", .init(hair: .little, hairColor: .black, glasses: .square)),
        child(.kid, .girl, .mediumDark, [], "rest", .init(hair: .short, accessory: .off)),
        child(.kid, .boy, .light, ["tooth"], "high", .init(hair: .curly, hairColor: .red, accessory: .clip)),
        child(.kid, .boy, .dark, [], "high", .init(hair: .afro, accessory: .headband, glasses: .round)),
        child(.kid, .girl, .mediumLight, [], "low", .init(hair: .long, hairColor: .blond, accessory: .headband)),
        child(.kid, .girl, .medium, [], "high", .init(hair: .ponytail, hairColor: .brown, accessory: .bow)),
        child(.kid, .girl, .light, [], "high", .init(hair: .pigtails, hairColor: .darkBlond)),
        child(.kid, .boy, .mediumDark, ["partyHat"], "low", cheering: true, .init(hair: .braids, accessory: .bow)),
        // Hair not chosen.
        child(.kid, .girl, .medium, [], "rest", .init(hairColor: .red, accessory: .off, glasses: .round)),
        child(.preschooler, .girl, .dark, [], "rest", .init(accessory: .headband))
    ]

    /// Every item, each drawn as the wardrobe's detailed icon (ADR-0108 §6).
    static let items: [HeroItem] = HeroItem.allCases
}
