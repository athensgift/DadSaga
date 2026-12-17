import CoreGraphics
import Testing
@testable import HeroArt

@Suite("The child of the shadow theatre, drawn")
struct WhyArtTests {
    /// Every hair with everything that can be worn in it, with and without glasses.
    private static let casts: [WhyCast] = {
        let accessories = [nil] + ChildFeatures.Accessory.allCases.map(Optional.some)
        let looks = ([nil] + ChildFeatures.Hair.allCases.map(Optional.some)).flatMap { hair in
            accessories.flatMap { accessory in
                [nil, ChildFeatures.Glasses.round, .square].map { (hair: hair, accessory: accessory, glasses: $0) }
            }
        }
        return ChildAvatar.Gender.allCases.flatMap { gender in
            looks.enumerated().map { index, look in
                WhyCast(
                    childGender: gender, childSkin: AvatarSkin.allCases[index % AvatarSkin.allCases.count],
                    childFeatures: ChildFeatures(
                        hair: look.hair, hairColor: index.isMultiple(of: 4) ? nil : ChildFeatures.HairColor.allCases[index % 5],
                        accessory: look.accessory, glasses: look.glasses
                    )
                )
            }
        }
    }()

    private static func parts(_ cast: WhyCast, _ pose: WhyToyChild.Pose = .init()) -> [ArtNode] {
        WhyChildArt.watching(cast, pose: pose).child("leaning")?.children ?? []
    }

    /// Its head as `ChildFigureArt` draws it.
    private static func own(_ cast: WhyCast) -> [ArtNode] {
        GameChildHead.parts(
            stage: .preschooler, gender: cast.childGender, skin: cast.childSkin, features: cast.childFeatures, look: .zero,
            isLaughing: false, idle: HeroPose(time: 0)
        )
    }

    @Test("Given every look, whatever it does, then the child is whole, with two arms")
    func whole() {
        var pose = WhyToyChild.Pose()
        pose.look = CGPoint(x: 1, y: -1)
        pose.joy = 1
        pose.right = CGPoint(x: 300, y: -300)
        pose.tilt = 12
        for cast in Self.casts {
            for pose in [WhyToyChild.Pose(), pose] {
                let child = WhyChildArt.watching(cast, pose: pose), names = Self.parts(cast, pose).map(\.part)
                for part in GameChildHead.reliedOn + ["torso", "hand.left", "hand.right"] {
                    #expect(names.count { $0 == part } == 1, "\(cast.childFeatures): \(part)")
                }
                checkNodeRules(child, "\(cast.childFeatures)")
            }
        }
    }

    @Test("Given every look, then its hair, what is in it and its glasses are as on home, but for the edge over the eyes")
    func ownLook() throws {
        for cast in Self.casts {
            let drawn = Self.parts(cast), own = Self.own(cast), name = "\(cast.childFeatures)"
            let hair = try #require(drawn.first { $0.part == "hair" }), ownHair = try #require(own.first { $0.part == "hair" })
            let kept = ownHair.children.map(\.part).filter { $0 != "fringe" }
            #expect(hair.children.map(\.part) == kept, "\(name)")
            for part in kept where part != "cap" { #expect(hair.child(part) == ownHair.child(part), "\(name): \(part)") }
            let behind = [drawn, own].map { $0.first { $0.part == "hairBehind" }?.children }
            #expect(behind[0] == behind[1], "\(name)")
            let hasGlasses = drawn.first { $0.part == "face" }?.child("glasses") != nil
            #expect(hasGlasses == (cast.childFeatures.glasses != nil), "\(name)")
        }
    }

    @Test("Given a fringe, then it has the child's own colour, and hangs over no eye")
    func fringe() throws {
        for cast in Self.casts {
            let drawn = Self.parts(cast)
            guard let cap = drawn.first(where: { $0.part == "hair" })?.child("cap"), !cap.children.isEmpty else { continue }
            let color = ArtColor.hair(cast.childFeatures.hairColor?.tone ?? cast.childSkin.naturalHair.tones.hair)
            let eye = try #require(drawn.first { $0.part == "face" }?.child("eye.left"))
            for lock in cap.children {
                guard case let .shape(_, size, paint) = lock.content else { continue }
                #expect(paint == .solid(color))
                if lock.part != "crown", abs(lock.offset.x) < 12 { #expect(lock.offset.y + size.height / 2 < eye.offset.y - 3) }
            }
        }
    }

    @Test("Given a hand anywhere, then its arm is never longer than it is")
    func arms() throws {
        var pose = WhyToyChild.Pose()
        for hand in [CGPoint(x: 400, y: -400), CGPoint(x: 14, y: -21), CGPoint(x: -200, y: 30)] {
            pose.left = hand
            pose.right = hand
            for (name, side) in [("left", -1.0), ("right", 1)] {
                let drawn = try #require(Self.parts(Self.casts[0], pose).first { $0.part == "hand.\(name)" })
                let across = drawn.offset.x - side * WhyToyChild.shoulder.x, down = drawn.offset.y - WhyToyChild.shoulder.y
                #expect((across * across + down * down).squareRoot() <= 28, "\(hand)")
            }
        }
    }
}
