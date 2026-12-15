import SwiftUI
@testable import HeroArt

/// The hero art's reference set (ADR-0094): 12 dads and 8 children with 1.0's looks, then 8 dads and 6 children with
/// ADR-0131's, each in one appearance, at 3 px a design unit, which Android's showcase draws to be compared by eye.
/// Written to `contract/hero-art/reference/`.
enum ReferenceSet {
    struct Dad {
        let style: HeroAvatar.Style
        let features: HeroFeatures
        let skin: AvatarSkin
        let items: [HeroItem]
        let medals: Int
        let cheers: Bool
        let scheme: ColorScheme
    }

    struct Child {
        let stage: ChildAvatar.Stage
        let gender: ChildAvatar.Gender
        let traits: ChildAvatar.Traits
        var features = ChildFeatures.standard
        let skin: AvatarSkin
        let cheers: Bool
        let scheme: ColorScheme
    }

    static let folder = "contract/hero-art/reference"
    /// Pixels per design unit.
    static let scale: CGFloat = 3

    // swiftlint:disable:next function_parameter_count
    private static func dad(
        _ style: HeroAvatar.Style, _ hair: HeroFeatures.Hair, _ color: HeroFeatures.HairColor,
        _ beard: HeroFeatures.Beard, _ glasses: HeroFeatures.Glasses, _ skin: AvatarSkin, _ items: [HeroItem],
        _ medals: Int, cheers: Bool, _ scheme: ColorScheme
    ) -> Dad {
        Dad(style: style, features: HeroFeatures(hair: hair, hairColor: color, beard: beard, glasses: glasses),
            skin: skin, items: items, medals: medals, cheers: cheers, scheme: scheme)
    }

    static let dads: [Dad] = [
        dad(.hero, .short, .brown, .full, .heros, .mediumLight, [], 0, cheers: false, .light),
        dad(.hero, .shaved, .grey, .short, .roundUnderHeros, .medium, [.thermos], 0, cheers: true, .dark),
        dad(.cool, .curly, .black, .short, .roundUnderHeros, .dark, [.burpCloth], 1, cheers: false, .dark),
        dad(.cool, .long, .red, .full, .heros, .light, [.blocks], 2, cheers: true, .light),
        dad(.strong, .long, .blond, .none, .heros, .light, [.mug], 2, cheers: false, .light),
        dad(.strong, .short, .black, .short, .roundUnderHeros, .dark, [.burpCloth, .mug, .duck, .diaperBag], 3,
            cheers: true, .dark),
        dad(.smart, .shaved, .grey, .full, .heros, .medium, [.duck], 3, cheers: false, .dark),
        dad(.smart, .curly, .blond, .none, .heros, .mediumDark, [.burpClothGold, .megaBag], 1, cheers: true, .light),
        dad(.chef, .short, .red, .none, .roundUnderHeros, .mediumDark, [.diaperBag], 4, cheers: false, .light),
        dad(.chef, .long, .brown, .short, .heros, .medium, [.mug], 0, cheers: true, .dark),
        dad(.fixer, .curly, .brown, .short, .roundUnderHeros, .mediumLight, [.burpClothGold, .thermos, .blocks, .megaBag], 6,
            cheers: false, .dark),
        dad(.fixer, .shaved, .black, .none, .roundUnderHeros, .light, [.duck, .diaperBag], 5, cheers: true, .light)
    ]

    static let children: [Child] = [
        Child(stage: .baby, gender: .boy, traits: [], skin: .mediumLight, cheers: false, scheme: .light),
        Child(stage: .baby, gender: .girl, traits: [.tooth, .partyHat], skin: .dark, cheers: true, scheme: .dark),
        Child(stage: .toddler, gender: .boy, traits: .partyHat, skin: .medium, cheers: false, scheme: .dark),
        Child(stage: .toddler, gender: .girl, traits: [], skin: .light, cheers: true, scheme: .light),
        Child(stage: .preschooler, gender: .boy, traits: [], skin: .mediumDark, cheers: true, scheme: .dark),
        Child(stage: .preschooler, gender: .girl, traits: .partyHat, skin: .mediumLight, cheers: false, scheme: .light),
        Child(stage: .kid, gender: .boy, traits: [], skin: .dark, cheers: false, scheme: .light),
        Child(stage: .kid, gender: .girl, traits: .tooth, skin: .medium, cheers: true, scheme: .dark)
    ]

    /// Each new hair, beard, colour and pair of glasses at least once, some hair free and some under a hat or a band
    /// (ADR-0131 §7); `dad.json` holds the combinations.
    static let dadLooks: [Dad] = [
        dad(.hero, .short, .white, .long, .off, .mediumLight, [], 0, cheers: false, .light),
        dad(.cool, .afro, .black, .goatee, .heros, .dark, [.mug], 1, cheers: true, .dark),
        dad(.strong, .braids, .saltAndPepper, .moustache, .square, .mediumDark, [], 0, cheers: false, .light),
        dad(.smart, .turban, .darkBlond, .stubble, .round, .medium, [], 2, cheers: false, .dark),
        dad(.chef, .ponytail, .brown, .stubble, .off, .light, [], 0, cheers: false, .dark),
        dad(.fixer, .thinning, .saltAndPepper, .long, .square, .mediumLight, [.duck], 0, cheers: true, .light),
        dad(.strong, .bun, .white, .full, .round, .medium, [], 0, cheers: false, .dark),
        dad(.hero, .sidePart, .darkBlond, .moustache, .square, .light, [], 0, cheers: false, .light)
    ]

    static let childLooks: [Child] = [
        Child(stage: .baby, gender: .boy, traits: .smile,
              features: ChildFeatures(hair: .curly, hairColor: .red, accessory: .bow, glasses: .round),
              skin: .light, cheers: false, scheme: .light),
        Child(stage: .toddler, gender: .girl, traits: [],
              features: ChildFeatures(hair: .afro, hairColor: .black, accessory: .headband),
              skin: .dark, cheers: true, scheme: .dark),
        Child(stage: .preschooler, gender: .boy, traits: [],
              features: ChildFeatures(hair: .long, hairColor: .blond, accessory: .clip, glasses: .square),
              skin: .medium, cheers: false, scheme: .light),
        Child(stage: .preschooler, gender: .girl, traits: [],
              features: ChildFeatures(hair: .braids, hairColor: .darkBlond),
              skin: .mediumLight, cheers: false, scheme: .dark),
        Child(stage: .kid, gender: .boy, traits: .partyHat,
              features: ChildFeatures(hair: .ponytail, accessory: .headband, glasses: .round),
              skin: .mediumDark, cheers: false, scheme: .light),
        Child(stage: .kid, gender: .girl, traits: [],
              features: ChildFeatures(hair: .pigtails, hairColor: .red, accessory: .off, glasses: .square),
              skin: .light, cheers: true, scheme: .dark)
    ]

    /// iOS's `systemGroupedBackground`, `DSColor.background` on the phone (macOS's differs).
    private static func ground(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? .black : Color(red: 0xF2 / 255, green: 0xF2 / 255, blue: 0xF7 / 255)
    }

    private static func pose(_ cheers: Bool) -> String { cheers ? "cheer" : "rest" }
    private static func name(_ scheme: ColorScheme) -> String { scheme == .dark ? "dark" : "light" }

    /// Writes the images drawn in `scheme`; the run draws each appearance in turn.
    @MainActor
    static func write(scheme: ColorScheme) {
        // Numbered in one row, the looks after 1.0's, whose names stay.
        write(dads, from: 1, scheme: scheme)
        write(children, from: dads.count + 1, scheme: scheme)
        write(dadLooks, from: dads.count + children.count + 1, scheme: scheme)
        write(childLooks, from: dads.count + children.count + dadLooks.count + 1, scheme: scheme)
    }

    @MainActor
    private static func write(_ dads: [Dad], from first: Int, scheme: ColorScheme) {
        for (index, dad) in dads.enumerated() where dad.scheme == scheme {
            let figure = HeroFigure(
                style: dad.style, skin: dad.skin, features: dad.features,
                equipment: HeroEquipment(items: dad.items, medals: dad.medals), pose: .rest, isCheering: dad.cheers
            )
            render(figure, size: HeroFigure.designSize, scheme: scheme,
                   file: String(format: "dad-%02d-", first + index) + "\(dad.style)-\(pose(dad.cheers))-\(name(scheme))")
        }
    }

    @MainActor
    private static func write(_ children: [Child], from first: Int, scheme: ColorScheme) {
        for (index, child) in children.enumerated() where child.scheme == scheme {
            let figure = ChildFigure(
                stage: child.stage, gender: child.gender, skin: child.skin, traits: child.traits,
                features: child.features, pose: .rest, isCheering: child.cheers
            )
            render(figure, size: ChildFigure.designSize, scheme: scheme,
                   file: String(format: "child-%02d-", first + index)
                       + "\(child.stage)-\(child.gender)-\(pose(child.cheers))-\(name(scheme))")
        }
    }

    @MainActor
    private static func render(_ figure: some View, size: CGSize, scheme: ColorScheme, file: String) {
        let content = figure
            .frame(width: size.width, height: size.height)
            .background(ground(scheme))
            .environment(\.colorScheme, scheme)
        let renderer = ImageRenderer(content: content)
        renderer.scale = scale
        guard let image = renderer.cgImage else { fatalError("Could not render \(file)") }
        LaunchLogo.write(image, to: "\(folder)/\(file).png")
    }
}
