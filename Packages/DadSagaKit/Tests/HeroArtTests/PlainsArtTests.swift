import CoreGraphics
import Testing
@testable import HeroArt

@Suite("The Plains' morning, drawn")
struct PlainsArtTests {
    private typealias Spot = PlainsLawn.Spot

    private static let stances: [PlainsChildArt.Stance] = [
        .sitting, .allFours(stride: nil), .allFours(stride: 0.4), .standing(stride: nil), .standing(stride: 1.3), .held
    ]
    private static let whole = stride(from: 0.0, through: 1, by: 0.05)
    private static let child = Spot(x: 0.5, y: 0.3)
    private static let hands: [Spot?] = [nil, Spot(x: 0.66, y: 0.3), Spot(x: 0.34, y: 0.35), Spot(x: 0.52, y: 0.2)]

    private static let acts: [PlainsStage.Act] = whole.flatMap { part -> [PlainsStage.Act] in
        [
            .grass(part), .onceRound(part), .drum(part), .stick(part), .ant(part), .goingOff(part),
            .holdingOutHand(taken: part), .lift(part)
        ]
    } + PlainsStage.Sit.allCases.map { .sitting($0) }
        + [.walking(isTogether: true), .walking(isTogether: false), .lookingBack, .shadow, .bench]

    private func play(
        _ cast: PlainsCast, _ act: PlainsStage.Act, way: PlainsStage.Way? = .twoFeet, hand: Spot? = nil, heading: Double = 1
    ) -> PlainsPlay {
        PlainsPlay(cast: cast, moment: PlainsMoment(
            act: act, way: way, start: Spot(x: 0.47, y: 0), child: Self.child, hand: hand, heading: heading, dew: PlainsDew(),
            hedgehog: nil
        ), time: nil)
    }

    // MARK: The child

    @Test("Given every child's look, when the Plains take its head, then each part they rely on is there")
    func childsParts() {
        for cast in PlainsCases.families {
            let figure = ChildFigureArt.figure(
                stage: cast.childStage, gender: cast.childGender, skin: cast.childSkin, traits: .smile,
                features: cast.childFeatures, pose: .rest, isCheering: false
            )
            for part in PlainsChildArt.reliedOnHead { #expect(figure.node(at: ["child", part]) != nil, "\(part)") }
            for part in PlainsChildArt.reliedOnFace { #expect(figure.node(at: ["child", "face", part]) != nil, "\(part)") }
        }
    }

    @Test("Given every child, however it goes, then its head is whole, its feet are bare and nothing is in its mouth or hands")
    func wholeChild() {
        for cast in PlainsCases.families {
            let hasHairBehind = ChildFigureArt.figure(
                stage: cast.childStage, gender: cast.childGender, skin: cast.childSkin, traits: .smile,
                features: cast.childFeatures, pose: .rest, isCheering: false
            ).node(at: ["child", "hairBehind"]) != nil
            for stance in Self.stances {
                let child = PlainsChildArt.child(cast, PlainsChildArt.Pose(stance: stance))
                let drawn = parts(of: child)
                for part in PlainsChildArt.reliedOnHead + ["torso"] { #expect(child.child(part) != nil, "\(stance): \(part)") }
                #expect((child.child("hairBehind") != nil) == hasHairBehind)
                #expect(drawn.count { $0.hasPrefix("foot.") } == 2 && drawn.count { $0.hasPrefix("hand.") } == 2, "\(stance)")
                for part in ["dummy", "teddy", "partyHat", "shoe.left"] { #expect(!drawn.contains(part), "\(part)") }
                checkNodeRules(child, "\(stance)")
            }
        }
    }

    @Test("Given the head's parts, when the child looks around, then hair, head and face keep one centre, but for the glance")
    func headStaysTogether() throws {
        for cast in PlainsCases.families {
            for stance in Self.stances {
                for look in [ArtVector(x: -1, y: -1), .zero, ArtVector(x: 1, y: 1)] {
                    let child = PlainsChildArt.child(cast, PlainsChildArt.Pose(stance: stance, look: look))
                    let head = try #require(child.child("head")).offset, face = try #require(child.child("face")).offset
                    #expect(try #require(child.child("hair")).offset == head)
                    if let behind = child.child("hairBehind") { #expect(behind.offset == head) }
                    #expect(distance(head, face) < 6.5)
                }
            }
        }
    }

    @Test("Given any act, when the child reaches for something, then neither arm is stretched")
    func armsAreNotStretched() {
        for cast in PlainsCases.families.prefix(40) {
            for act in Self.acts {
                for (way, hand) in PlainsStage.Way.allCases.flatMap({ way in Self.hands.map { (way, $0) } }) {
                    let play = play(cast, act, way: way, hand: hand)
                    let child = PlainsChildArt.child(cast, play.childPose)
                    for side in ["left", "right"] {
                        // On all fours its arms stand under it.
                        guard case let .shape(_, size, _)? = child.child("sleeve.\(side)")?.content else { continue }
                        // The sleeve is 0.78 of the way to the hand, and its own width longer.
                        #expect((size.height - size.width) / 0.78 < 34, "\(act) \(way): \(side)")
                    }
                }
            }
        }
    }

    // MARK: His hand and the child's

    @Test("Given his finger in its hand, or its hand held out, then that hand is under its shoulder and by his finger's tip")
    func heldHand() throws {
        for cast in PlainsCases.families {
            for act in [
                PlainsStage.Act.walking(isTogether: true), .lookingBack, .holdingOutHand(taken: 1), .holdingOutHand(taken: 0)
            ] {
                for hand in [Spot(x: 0.64, y: 0.3), Spot(x: 0.36, y: 0.3)] {
                    let play = play(cast, act, hand: hand)
                    let given = try #require(hand.x < Self.child.x ? play.childPose.left : play.childPose.right)
                    #expect(given.y > PlainsChildArt.shoulder(cast, play.childPose.stance), "\(act)")
                    let fist = try #require(play.things?.child("fist"))
                    guard act != .holdingOutHand(taken: 0) else { continue }
                    let finger = try #require(play.hands.first)
                    #expect(finger.shape == .finger)
                    #expect(distance(fist.offset, ArtVector(x: finger.point.x, y: finger.point.y)) < 14)
                }
            }
        }
    }

    @Test("Given every hero, when his hand is drawn in any shape, then it has every finger, and its shadow has no sleeve")
    func hisHand() {
        for dad in GameArtTests.dads {
            for shape in PlainsHandArt.Shape.allCases {
                let hand = PlainsHandArt.hand(dad, shape, isLeft: true, holding: PlainsThings.bottleTop)
                let drawn = parts(of: hand)
                for part in ["finger.0", "finger.1", "finger.2", "finger.3", "thumb", "palm", "cuff", "sleeve", "bottleTop"] {
                    #expect(drawn.contains(part), "\(shape): \(part)")
                }
                checkNodeRules(hand, "\(shape)")
                #expect(!parts(of: PlainsHandArt.hand(dad, shape, hasArm: false)).contains("sleeve"))
            }
        }
    }

    // MARK: What they find

    @Test("Given the grass check, when he brushes, then one bottle top turns up, goes between his fingers and ends in his pocket")
    func bottleTop() throws {
        let cast = try #require(PlainsCases.casts.first)
        for part in Self.whole {
            for hand in Self.hands {
                let play = play(cast, .grass(part), way: nil, hand: hand)
                let places = [
                    play.inTheGrass != nil, play.hands.contains { $0.held?.part == "bottleTop" },
                    play.pocketed?.part == "bottleTop"
                ]
                #expect(places.count { $0 } == (part > 0.3 ? 1 : 0), "\(part)")
                #expect(play.hasLap)
                // No bare feet on grass he hasn't checked.
                #expect(play.sitsOnBlanket)
            }
        }
        #expect(play(cast, .grass(1), way: nil).pocketed != nil)
    }

    @Test("Given the stick, when it changes hands, then it is far from any mouth, given twice, and ends in his pocket")
    func stick() throws {
        // Clearly longer than the child's hand.
        #expect(PlainsThings.stickLength > 9 * 3)
        let given = Self.whole.map(PlainsPlay.stickGiven)
        #expect(given.first == 0 && given.last == 1)
        #expect(zip(given, given.dropFirst()).contains { $0 > $1 }, "it wants it back")
        for cast in PlainsCases.families {
            for part in Self.whole {
                for hand in Self.hands {
                    let play = play(cast, .stick(part), hand: hand)
                    let things = play.things?.child("on.stick")
                    #expect((things != nil) != (play.pocketed?.part == "stick"), "\(part)")
                    guard let things else { continue }
                    let child = PlainsChildArt.child(cast, play.childPose)
                    let mouth = try #require(child.point(at: ["face", "mouth"]))
                    let shown = ArtVector(
                        x: play.childPoint.x + child.placing(mouth).x * play.childScale,
                        y: play.childPoint.y + child.placing(mouth).y * play.childScale
                    )
                    // Its nearer end.
                    #expect(distance(shown, things.offset) - PlainsThings.stickLength / 2 > 15, "\(part)")
                }
            }
        }
    }

    @Test("Given the ant, wherever his hand is, then its bridge is off the child's feet and it gets off before his fingers")
    func ant() throws {
        for cast in PlainsCases.families {
            for hand in Self.hands + [Spot(x: 0.5, y: 0.5), Spot(x: 0.3, y: 0)] {
                for part in Self.whole {
                    let play = play(cast, .ant(part), hand: hand)
                    let ant = try #require(play.ant)
                    #expect(ant.point.y > play.childPoint.y + 4, "on its feet")
                    #expect(abs(ant.point.x - ant.bridge.held.x) > 22, "on his fingers")
                    #expect(play.childPose.left == nil && play.childPose.right == nil, "its hands stay in its lap")
                }
            }
        }
    }

    // MARK: The hedgehog

    @Test("Given the hedgehog, when it walks or glances, then it has its leaf")
    func hedgehog() {
        for glance in [0, 0.4, 1] {
            let hedgehog = PlainsThings.hedgehog(stride: 0.3, glance: glance)
            #expect(hedgehog.child("leaf") != nil)
            checkNodeRules(hedgehog, "\(glance)")
        }
    }

    // MARK: The lawn

    @Test("Given any place on the lawn, when it is drawn and touched, then it is the same place, smaller further back")
    func lawn() {
        for x in stride(from: 0.0, through: 1, by: 0.1) {
            for y in stride(from: 0.0, through: 0.8, by: 0.1) {
                let spot = PlainsLawn.spot(at: PlainsLawn.point(of: Spot(x: x, y: y)))
                #expect(abs(spot.x - x) < 0.0001 && abs(spot.y - y) < 0.0001)
            }
        }
        #expect(PlainsLawn.scale(at: 0.76) < PlainsLawn.scale(at: 0.3) && PlainsLawn.scale(at: 0) == 1)
        // Over the hedge it is still the lawn's back edge.
        #expect(abs(PlainsLawn.spot(at: CGPoint(x: 195, y: -300)).y - PlainsLawn.back) < 0.0001)
    }

    @Test("Given once round his hand, then the child comes back to where it was, and is never far from his hand")
    func onceRound() {
        let start = Spot(x: 0.42, y: 0.38), hand = Spot(x: 0.56, y: 0.38)
        for end in [0.0, 1] {
            let spot = PlainsLawn.onceRound(hand, from: start, progress: end)
            #expect(abs(spot.x - start.x) < 0.0001 && abs(spot.y - start.y) < 0.0001)
        }
        for part in Self.whole {
            let spot = PlainsLawn.onceRound(hand, from: start, progress: part)
            let far = distance(ArtVector(x: spot.x, y: spot.y), ArtVector(x: hand.x, y: hand.y))
            #expect((0.13...0.16).contains(far), "\(part): \(far)")
        }
    }

    @Test("Given two places of a line in the dew, then its marks leave no gap")
    func dew() {
        let marks = PlainsDew(child: [Spot(x: 0, y: 0), Spot(x: 1, y: 0.4)]).marks
        for (one, next) in zip(marks, marks.dropFirst()) {
            #expect(distance(ArtVector(x: one.spot.x, y: one.spot.y), ArtVector(x: next.spot.x, y: next.spot.y)) < one.radius)
        }
        #expect(PlainsDew().marks.isEmpty)
    }

    // MARK: Reduce Motion

    @Test("Given Reduce Motion, then each act has a few steps, each with a number of its own")
    func reducedSteps() {
        func steps(_ act: (Double) -> PlainsStage.Act) -> Int { Set(Self.whole.map { act($0).settled.step }).count }
        #expect(steps { .grass($0) } == 3)
        #expect(steps { .stick($0) } == 5)
        #expect(steps { .ant($0) } == 5)
        #expect(steps { .onceRound($0) } == 1)
        #expect(steps { .drum($0) } == 1)
        #expect(steps { .goingOff($0) } == 2)
        #expect(steps { .holdingOutHand(taken: $0) } == 2)
        #expect(steps { .lift($0) } == 2)
        var seen: [Int: PlainsStage.Act] = [:]
        for act in Self.acts.map(\.settled) {
            if case .sitting = act { continue }
            if let other = seen[act.step] { #expect(other == act) }
            seen[act.step] = act
        }
    }
}
