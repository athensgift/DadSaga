import CoreGraphics
import Testing
@testable import HeroArt

@Suite("The puddles, drawn")
struct NoLandArtTests {
    /// Every look a child can have, as both sizes it is drawn in, each with another dad.
    private static let families: [NoLandCast] = {
        let looks: [ChildFeatures] = [.standard]
            + ChildFeatures.Hair.allCases.flatMap { hair in
                [nil, .round, .square].map { ChildFeatures(hair: hair, glasses: $0) }
            }
            + ChildFeatures.Accessory.allCases.map { ChildFeatures(accessory: $0) }
        let children = [ChildAvatar.Stage.toddler, .preschooler].flatMap { stage in
            ChildAvatar.Gender.allCases.flatMap { gender in looks.map { (stage, gender, $0) } }
        }
        return children.enumerated().map { index, child in
            NoLandCast(
                dad: GameArtTests.dads[index % GameArtTests.dads.count], childStage: child.0, childGender: child.1,
                childSkin: AvatarSkin.allCases[index % AvatarSkin.allCases.count], childFeatures: child.2
            )
        }
    }()

    private static let worn: [NoLandBoots] = [.stripes, .frogs]

    // MARK: The child

    /// Every way the yard draws a child.
    private static let poses: [NoLandChildArt.Pose] = [
        .init(), .init(look: ArtVector(x: 0, y: -1)), .init(isLaughing: true),
        .init(stance: .splashing, hasShutEyes: true, isLaughing: true)
    ]

    @Test("Given every child, whatever it does, then its head is whole, with two boots and the bucket")
    func wholeChild() {
        for cast in Self.families {
            for pose in Self.poses {
                let child = NoLandChildArt.child(cast, pose, wearing: .init(coat: .spots, boots: Self.worn, hasBucket: true))
                let names = child.children.map(\.part)
                for part in GameChildHead.reliedOn + ["boot.left", "boot.right", "bucket"] {
                    #expect(names.count { $0 == part } == 1, "\(pose): \(part)")
                }
                let face = child.child("face")?.children.map(\.part) ?? []
                for part in GameChildHead.reliedOnFace { #expect(face.contains(part), "\(pose): \(part)") }
                checkNodeRules(child, "\(pose)")
            }
        }
    }

    @Test("Given any hair and glasses, when the bucket is on, then its rim is over the eyes, and over the glasses' frame")
    func bucketLeavesTheFace() throws {
        for cast in Self.families {
            let child = NoLandChildArt.child(
                cast, NoLandChildArt.Pose(stance: .standing), wearing: NoLandChildArt.Outfit(boots: Self.worn, hasBucket: true)
            )
            #expect(!child.all.contains { $0.part == "headband" }, "it would be a strap")
            let bucket = try #require(child.child("bucket")), face = try #require(child.child("face"))
            let eye = try #require(face.child("eye.left"))
            // Tipped away from a bow or a tail, so its rim is lower on one side.
            #expect(bucket.rotation == .degrees(-9))
            let rim = bucket.offset.y + 4
            let eyes = face.offset.y + eye.offset.y
            #expect(rim < eyes - 5, "\(cast.childFeatures): \(rim), \(eyes)")
        }
    }

    @Test("Given any moment in the yard, when the child has his finger, then its hand is not over its shoulder")
    func heldHandIsLow() {
        for cast in Self.families {
            for stance in [NoLandChildArt.Stance.standing, .splashing] {
                for side in [-1.0, 1] {
                    let hand = NoLandChildArt.heldHand(cast, stance, side: side)
                    let pose = NoLandChildArt.Pose(stance: .standing, left: side < 0 ? hand : nil, right: side > 0 ? hand : nil)
                    let body = NoLandChildBody(cast: cast, pose: pose, outfit: .init())
                    #expect(hand.y >= body.shoulder && body.raised.isEmpty, "\(stance)")
                }
            }
        }
    }

    // MARK: The dad and the goat

    @Test("Given every dad, when he stands and when he stamps, then each part it relies on is there, with two arms of his")
    func dad() {
        let left = ArtVector(x: -56, y: 32), right = ArtVector(x: 56, y: 32)
        for dad in GameArtTests.dads {
            let figure = HeroFigureArt.figure(
                style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: .rest,
                isCheering: false
            )
            for path in NoLandDadArt.reliedOn { #expect(figure.node(at: path) != nil, "\(dad.style): \(path)") }
            let drawings = [
                NoLandDadArt.inTheYard(dad, hand: left, isOnRight: true, isSplashing: false),
                NoLandDadArt.inTheYard(dad, hand: right, isOnRight: false, isSplashing: true)
            ]
            for drawing in drawings {
                let names = drawing.all.map(\.part)
                #expect(names.count { $0.hasPrefix("forearm.") } == 2 && !names.contains("arm.left"), "\(dad.style)")
                checkNodeRules(drawing, "\(dad.style)")
            }
        }
    }

    @Test("Given the goat and each piece, when drawn, then they keep the drawing's rules")
    func goatAndPieces() {
        checkNodeRules(NoLandGoat.goat(NoLandGoat.Pose()), "goat")
        checkNodeRules(NoLandGoat.goat(NoLandGoat.Pose(hat: true)), "goat with the hat")
        for boots in NoLandBoots.allCases { checkNodeRules(NoLandPieceArt.boot(boots, toe: 1), "\(boots)") }
        for coat in NoLandCoat.allCases {
            checkNodeRules(NoLandPieceArt.coat(coat, size: ArtSize(width: 32, height: 34)), "\(coat)")
        }
    }

    // MARK: Where things are

    @Test("Given any place in the yard, when it is drawn and touched, then it is the same place, on the house side of the fence")
    func yard() {
        for x in stride(from: 0.05, through: 0.95, by: 0.1) {
            for y in stride(from: 0.0, through: 0.55, by: 0.05) {
                let point = NoLandYard.point(of: NoLandYard.Spot(x: x, y: y)), spot = NoLandYard.spot(at: point)
                #expect(abs(spot.x - x) < 0.0001 && abs(spot.y - y) < 0.0001)
                #expect(point.y > NoLandYard.fence + 17)
            }
        }
        #expect(NoLandYard.spot(at: CGPoint(x: 340, y: 20)).y < NoLandYard.back)
        #expect(NoLandYard.goatsPuddle.y < NoLandYard.fence)
    }

    // MARK: Reduce Motion

    @Test("Given Reduce Motion, when they go into a puddle, then they stand beside it, and then in it, and nothing hops")
    func stillYard() {
        func settled(_ pair: NoLandStamping.Pair) -> NoLandStamping {
            NoLandStamping(
                puddles: [], child: NoLandYard.Spot(x: 0.5, y: 0.2), pair: pair, goat: .watching, coat: .plain, boots: Self.worn
            ).settled
        }
        for part in [0, 0.3, 0.7, 1] {
            #expect(settled(.hopping(part)).pair == .standing && settled(.walking(part)).pair == .standing)
            #expect(settled(.splashing(part, strength: 2)) == settled(.splashing(0, strength: 2)))
        }
        #expect(settled(.standing).step != settled(.splashing(1, strength: 1)).step)
        #expect(settled(.standing).step != settled(.bending(1)).step)
    }
}
