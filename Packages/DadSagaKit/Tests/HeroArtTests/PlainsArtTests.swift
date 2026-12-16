import CoreGraphics
import Testing
@testable import HeroArt

@Suite("The Plains' morning, drawn")
struct PlainsArtTests {
    private typealias Spot = PlainsLawn.Spot

    private static let stances: [PlainsChildArt.Stance] = [
        .sitting, .allFours(stride: nil), .allFours(stride: 0.4), .standing(stride: nil), .standing(stride: 1.3), .held
    ]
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
            for act in PlainsActs.acts {
                for (way, hand) in PlainsStage.Way.allCases.flatMap({ way in PlainsActs.hands.map { (way, $0) } }) {
                    let play = PlainsActs.play(cast, act, way: way, hand: hand)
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

    // MARK: What they find

    @Test("Given the grass check, when he brushes, then one bottle top turns up, goes between his fingers and ends in his pocket")
    func bottleTop() throws {
        let cast = try #require(PlainsCases.casts.first)
        for part in PlainsActs.whole {
            for hand in PlainsActs.hands {
                let play = PlainsActs.play(cast, .grass(part), way: nil, hand: hand)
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
        #expect(PlainsActs.play(cast, .grass(1), way: nil).pocketed != nil)
    }

    @Test("Given the stick, when it changes hands, then it is far from any mouth, given twice, and ends in his pocket")
    func stick() throws {
        // Clearly longer than the child's hand.
        #expect(PlainsThings.stickLength > 9 * 3)
        let given = PlainsActs.whole.map(PlainsPlay.stickGiven)
        #expect(given.first == 0 && given.last == 1)
        #expect(zip(given, given.dropFirst()).contains { $0 > $1 }, "it wants it back")
        for cast in PlainsCases.families {
            for part in PlainsActs.whole {
                for hand in PlainsActs.hands {
                    let play = PlainsActs.play(cast, .stick(part), hand: hand)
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
            for hand in PlainsActs.hands + [Spot(x: 0.5, y: 0.5), Spot(x: 0.3, y: 0)] {
                for part in PlainsActs.whole {
                    let play = PlainsActs.play(cast, .ant(part), hand: hand)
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
        func steps(_ act: (Double) -> PlainsStage.Act) -> Int { Set(PlainsActs.whole.map { act($0).settled.step }).count }
        #expect(steps { .grass($0) } == 3)
        #expect(steps { .stick($0) } == 5)
        #expect(steps { .ant($0) } == 5)
        #expect(steps { .onceRound($0, around: PlainsActs.middle) } == 1)
        #expect(steps { .drum($0) } == 1)
        #expect(steps { .goingOff($0) } == 2)
        #expect(steps { .holdingOutHand(taken: $0) } == 2)
        #expect(steps { .lift($0) } == 2)
        for act in [PlainsStage.Act.shadow, .bench] {
            let moments = [nil, 0.1, 0.9].map { hedgehog in
                PlainsMoment(
                    act: act, way: .twoFeet, start: PlainsActs.child, child: Spot(x: 0.45, y: 0.48), hand: nil, heading: 1,
                    dew: PlainsDew(), hedgehog: hedgehog
                ).settled
            }
            #expect(moments[0].step != moments[1].step && moments[1] == moments[2], "the hedgehog fades in and out")
        }
        var seen: [Int: PlainsStage.Act] = [:]
        for act in PlainsActs.acts.map(\.settled) {
            if case .sitting = act { continue }
            if let other = seen[act.step] { #expect(other == act) }
            seen[act.step] = act
        }
    }
}
