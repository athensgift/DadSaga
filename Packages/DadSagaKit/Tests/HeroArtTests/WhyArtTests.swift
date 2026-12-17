import CoreGraphics
@testable import HeroArt
import Testing

@Suite("The Kingdom of Why's night, drawn")
struct WhyArtTests {
    /// Every look a child can have, each with another dad.
    private static let casts: [WhyCast] = {
        let children: [ChildFeatures] = ChildFeatures.Hair.allCases.map { ChildFeatures(hair: $0) }
            + ChildFeatures.Accessory.allCases.map { ChildFeatures(accessory: $0) }
            + ChildFeatures.Glasses.allCases.map { ChildFeatures(glasses: $0) }
        return children.enumerated().flatMap { index, child in
            [ChildAvatar.Gender.girl, .boy].map { gender in
                WhyCast(
                    dad: GameArtTests.dads[index], childGender: gender,
                    childSkin: AvatarSkin.allCases[index % AvatarSkin.allCases.count], childFeatures: child
                )
            }
        }
    }()

    private func parts(of node: ArtNode) -> [String] { [node.part] + node.children.flatMap(parts) }

    @Test("Given every child's look, when it is drawn in its bed, then its own head, hair and face are there")
    func childsParts() {
        for cast in Self.casts {
            let child = WhyChildArt.child(cast, look: .zero, isReaching: false)
            for part in WhyChildArt.reliedOnHead { #expect(child.node(at: [part]) != nil, "\(cast.childFeatures): \(part)") }
            let standing = ChildFigureArt.figure(
                stage: .preschooler, gender: cast.childGender, skin: cast.childSkin, traits: .smile,
                features: cast.childFeatures, pose: .rest, isCheering: false
            )
            #expect(parts(of: child).contains("hairBehind") == parts(of: standing).contains("hairBehind"))
        }
    }

    @Test("Given any look, at whatever it looks, reaching or not, when described, then the nodes follow ArtView's rules")
    func childFollowsTheRules() {
        for cast in Self.casts {
            for look in [ArtVector.zero, ArtVector(x: 1, y: -1), ArtVector(x: -1, y: 1)] {
                checkNodeRules(WhyChildArt.child(cast, look: look, isReaching: false), "\(cast.childFeatures)")
                checkNodeRules(WhyChildArt.child(cast, look: look, isReaching: true), "\(cast.childFeatures)")
            }
            checkNodeRules(WhyChildArt.reaching(cast, to: ArtVector(x: 60, y: -20)), "arm")
        }
    }

    @Test("Given a child that reaches the table, when drawn, then it has two arms and not three")
    func twoArms() {
        let cast = Self.casts[0]
        let lying = parts(of: WhyChildArt.child(cast, look: .zero, isReaching: false))
        let reaching = parts(of: WhyChildArt.child(cast, look: .zero, isReaching: true))
        #expect(lying.count { $0.hasPrefix("hand") } == 2)
        #expect(reaching.count { $0.hasPrefix("hand") } == 1)
    }

    @Test("Given a hand near or far on the table, when the child reaches it, then its cuff touches the hand")
    func cuffOnTheHand() throws {
        for hand in [ArtVector(x: 20, y: 4), ArtVector(x: 60, y: -20), ArtVector(x: 110, y: -35)] {
            let arm = WhyChildArt.reaching(Self.casts[0], to: hand)
            let cuff = try #require(arm.child("cuff")).offset
            let gap = ((cuff.x - hand.x) * (cuff.x - hand.x) + (cuff.y - hand.y) * (cuff.y - hand.y)).squareRoot()
            #expect(gap < 8, "\(hand)")
        }
    }

    @Test("Given a teddy that turns to the light, when drawn, then its face goes to that side, in the same order")
    func teddyTurns() throws {
        func across(_ turned: Double) -> [Double] {
            let teddy = GameTeddyArt.teddy(GameTeddyPose(sit: 1, turned: turned))
            checkNodeRules(teddy, "turned \(turned)")
            return ["eye.left", "nose", "eye.right"].compactMap { teddy.node(at: ["hung", "head", $0])?.offset.x }
        }
        // The Harbour's teddy faces us, as it always has.
        #expect(across(0) == [-10.5, 0, 10.5])
        let turned = across(1)
        try #require(turned.count == 3)
        #expect(zip(across(0), turned).allSatisfy { $0 < $1 } && turned[0] < turned[1] && turned[1] < turned[2])
    }

    /// ADR-0144 §1: a child may copy what it sees.
    @Test("Given the nearest anything stands to the owl, when it is the widest thing, then it doesn't touch the light")
    func nothingOnTheLight() {
        let widest = WhyThings.bucketReach * WhyThings.coverSize
        #expect(WhyRoom.nearest + widest < WhyRoom.owl.x - WhyThings.owlReach)
    }

    @Test("Given a stage of any shape, when a finger is on a place of the room, then that place is found again")
    func fingersPlace() {
        for size in [CGSize(width: 390, height: 420), CGSize(width: 700, height: 340), CGSize(width: 300, height: 700)] {
            let scale = GameStage.width(in: size) / WhyRoom.width
            let owl = CGPoint(
                x: size.width / 2 + (WhyRoom.owl.x - WhyRoom.width / 2) * scale,
                y: size.height + (WhyRoom.owl.y - WhyRoom.height) * scale
            )
            let place = WhyRoom.place(of: owl, in: size)
            #expect(abs(place.x - WhyRoom.owl.x) < 0.001 && abs(place.y - WhyRoom.owl.y) < 0.001)
        }
        #expect(WhyRoom.place(of: CGPoint(x: 10, y: 10), in: .zero) == .zero)
    }
}
