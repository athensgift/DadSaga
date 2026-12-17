import CoreGraphics
import Testing
@testable import HeroArt

@Suite("The rainy day, drawn")
struct NoLandArtTests {
    private typealias Child = NoLandDressing.Child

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

    private static let parts = [0, 0.1, 0.3, 0.5, 0.7, 0.9, 1]
    private static let acts: [Child] = [.waiting, .looking, .holdingOutFoot, .wantingBucket, .keepingFeet, .wrapped]
        + parts.flatMap { part -> [Child] in
            NoLandDressing.Refusal.allCases.flatMap { refusal in
                [NoLandPorch.hand(.left), NoLandPorch.hand(.right), nil].map { Child.refusing(refusal, part, from: $0) }
            }
            + NoLandDressing.Answer.allCases.flatMap { answer in
                NoLandDressing.Hand.allCases.map { Child.choosing(answer, hand: $0, part) }
            }
            + [.refusingHats([.palm, .head], part), .refusingHats([.noodle, .coatStand], part), .leaving(part)]
        }

    private static let worn: [NoLandBoots] = [.stripes, .frogs]

    private func drawn(_ cast: NoLandCast, _ act: Child, time: Double?) -> ArtNode {
        let outfit = NoLandChildArt.Outfit(coat: .spots, boots: Self.worn, hasBucket: act == .leaving(1))
        return NoLandChildArt.child(cast, NoLandChildActs(cast: cast, time: time).pose(act, boots: 2), wearing: outfit)
    }

    // MARK: The child

    @Test("Given every child, whatever it does, then its head is whole, with two boots, and no bare head under the bucket")
    func wholeChild() {
        for cast in Self.families {
            for act in Self.acts {
                let child = drawn(cast, act, time: nil), names = child.children.map(\.part)
                for part in GameChildHead.reliedOn { #expect(names.contains(part), "\(act): \(part)") }
                for part in ["boot.left", "boot.right"] {
                    // At the end they dry by the door.
                    #expect(names.count { $0 == part } == (act == .wrapped ? 0 : 1), "\(act): \(part)")
                }
                #expect(names.contains("bucket") == (act == .leaving(1)))
                checkNodeRules(child, "\(act)")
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

    @Test("Given any act, when it moves, then no arm of the child's is stretched")
    func armsAreNotStretched() {
        for cast in Self.families {
            for act in Self.acts {
                for time in [nil, 0.2, 1.1] as [Double?] {
                    let child = drawn(cast, act, time: time)
                    for side in ["left", "right"] {
                        guard case let .shape(_, size, _)? = child.child("sleeve.\(side)")?.content else {
                            #expect(act == .wrapped, "\(act): no sleeve")
                            continue
                        }
                        #expect((size.height - size.width) / 0.8 < 46, "\(act): \(side) \(size.height)")
                    }
                }
            }
        }
    }

    // MARK: The dad and the goat

    @Test("Given every dad, when he kneels and when he stamps, then each part it relies on is there, with two arms of his")
    func dad() {
        let left = ArtVector(x: -56, y: 32), right = ArtVector(x: 56, y: 32)
        for dad in GameArtTests.dads {
            let figure = HeroFigureArt.figure(
                style: dad.style, skin: dad.skin, features: dad.features, equipment: dad.equipment, pose: .rest,
                isCheering: false
            )
            for path in NoLandDadArt.reliedOn { #expect(figure.node(at: path) != nil, "\(dad.style): \(path)") }
            let drawings = [
                NoLandDadArt.kneeling(dad, left: left, right: right, look: 0),
                NoLandDadArt.kneeling(dad, left: left, right: right, look: 1, isTowelled: true),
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
        let pieces = NoLandBoots.allCases.flatMap { [NoLandPiece.boots($0), .boot($0, isFirst: true), .boot($0, isFirst: false)] }
            + [.woollyHat, .rainHat, .bucket]
        for piece in pieces { checkNodeRules(NoLandPieceArt.piece(piece), "\(piece)") }
        for coat in NoLandCoat.allCases {
            checkNodeRules(NoLandPieceArt.coat(coat, size: ArtSize(width: 32, height: 34)), "\(coat)")
        }
    }

    // MARK: Where things are

    @Test("Given the porch, then what waits or is held out is out of the child's reach, and each thing has its own place")
    func porch() {
        let homes = [
            NoLandPorch.home(.boots(.stripes), order: 0), NoLandPorch.home(.boots(.spots), order: 1),
            NoLandPorch.home(.woollyHat, order: 0), NoLandPorch.home(.rainHat, order: 0), NoLandPorch.home(.bucket, order: 0),
            NoLandPorch.arm
        ]
        let places = homes + NoLandDressing.Hand.allCases.map(NoLandPorch.hand)
        for (index, place) in places.enumerated() {
            #expect(distance(place, NoLandPorch.child) > NoLandPorch.noticed, "\(place)")
            for other in places.dropFirst(index + 1) { #expect(distance(place, other) > 50) }
        }
    }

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

    private func distance(_ one: CGPoint, _ other: CGPoint) -> Double {
        ((one.x - other.x) * (one.x - other.x) + (one.y - other.y) * (one.y - other.y)).squareRoot()
    }

    // MARK: Reduce Motion

    @Test("Given Reduce Motion, when the child acts, then each act has a few still pictures, each with a number of its own")
    func stillPorch() {
        func steps(_ act: (Double) -> Child) -> Int {
            Set(stride(from: 0.0, through: 1, by: 0.02).map { act($0).settled.step }).count
        }
        #expect(steps { .refusing(.noodle, $0, from: nil) } == 3)
        #expect(steps { .choosing(.swap, hand: .left, $0) } == 2)
        #expect(steps { .refusingHats([.palm, .head], $0) } == 3)
        #expect(steps { .leaving($0) } == 1)
        let still: [Child] = [
            .waiting, .refusing(.palm, 1, from: nil), .looking, .choosing(.reach, hand: .left, 1), .holdingOutFoot,
            .refusingHats([], 1), .wantingBucket, .keepingFeet, .leaving(1), .wrapped
        ]
        #expect(Set(still.map(\.step)).count == still.count)
    }

    @Test("Given Reduce Motion, when they go into a puddle, then they stand beside it, and then in it, and nothing hops")
    func stillYard() {
        func settled(_ pair: NoLandStamping.Pair) -> NoLandStamping {
            NoLandStamping(
                puddles: [], child: NoLandYard.Spot(x: 0.5, y: 0.2), pair: pair, goat: .watching, coat: .plain, boots: Self.worn
            ).settled
        }
        for part in Self.parts {
            #expect(settled(.hopping(part)).pair == .standing && settled(.walking(part)).pair == .standing)
            #expect(settled(.splashing(part, strength: 2)) == settled(.splashing(0, strength: 2)))
        }
        #expect(settled(.standing).step != settled(.splashing(1, strength: 1)).step)
        #expect(settled(.standing).step != settled(.bending(1)).step)
    }
}
