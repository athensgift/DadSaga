import CoreGraphics
import Testing
@testable import HeroArt

@Suite("The Plains' morning: his hand and the child's")
struct PlainsHandTests {
    private typealias Spot = PlainsLawn.Spot

    @Test("Given his finger in its hand, or its hand held out, then that hand is under its shoulder and by his finger's tip")
    func heldHand() throws {
        for cast in PlainsCases.families {
            for act in [
                PlainsStage.Act.walking(isTogether: true, moves: true), .walking(isTogether: true, moves: false), .lookingBack,
                .holdingOutHand(taken: 1), .holdingOutHand(taken: 0)
            ] {
                for hand in [Spot(x: 0.64, y: 0.3), Spot(x: 0.36, y: 0.3)] {
                    let play = PlainsActs.play(cast, act, hand: hand)
                    let given = try #require(hand.x < PlainsActs.child.x ? play.childPose.left : play.childPose.right)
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

    @Test("Given no finger, when an act begins or is over, then no hand of his is there and the child waits without it")
    func noFingerNoHand() throws {
        let cast = try #require(PlainsCases.casts.first)
        let ends: [PlainsStage.Act] = [0.0, 1].flatMap { part -> [PlainsStage.Act] in
            [.grass(part), .onceRound(part, around: PlainsActs.middle), .drum(part), .stick(part), .ant(part), .goingOff(part),
             .holdingOutHand(taken: part), .lift(part)]
        } + PlainsActs.acts.suffix(6)
        for way in PlainsStage.Way.allCases {
            for act in ends {
                let play = PlainsActs.play(cast, act, way: way)
                #expect(play.hands.isEmpty, "\(act) \(way)")
                if case .walking = act { #expect(play.childPose.stance == play.stance(moves: false), "\(act) \(way)") }
            }
        }
    }

    @Test("Given a walk that has arrived, when his finger is still there, then the child stands still and holds on")
    func arrived() throws {
        let cast = try #require(PlainsCases.casts.first), hand = Spot(x: 0.66, y: 0.3)
        let arrived = PlainsActs.play(cast, .walking(isTogether: true, moves: false), hand: hand)
        #expect(arrived.childPose.stance == .standing(stride: nil) && arrived.childPose.right != nil)
        let going = PlainsActs.play(cast, .walking(isTogether: true, moves: true), hand: hand)
        #expect(going.childPose.stance != .standing(stride: nil))
    }

    @Test("Given the stick, when nothing of it has gone on, then his palm is where his finger is, and beside the child after")
    func palmFollows() throws {
        let cast = try #require(PlainsCases.casts.first), far = Spot(x: 0.9, y: 0)
        let finger = PlainsLawn.point(of: far)
        let waiting = PlainsActs.play(cast, .stick(0), hand: far), given = PlainsActs.play(cast, .stick(0.3), hand: far)
        let palm = try #require(waiting.hands.first), under = try #require(given.hands.first)
        #expect(abs(palm.point.x - finger.x) < 1 && abs(palm.point.y - finger.y) < 20)
        #expect(abs(under.point.x - given.palmTip.x) < 1 && abs(under.point.y - given.palmTip.y) < 1)
    }

    /// The lawn goes on under the picture, behind the words: there it must not end.
    @Test("Given his hand anywhere on the lawn, when his arm is drawn, then its end is far below the picture and the words")
    func armLeavesTheScreen() {
        for place in [Spot(x: 0.1, y: 0), Spot(x: 0.5, y: 0.5), Spot(x: 0.9, y: 1)] {
            let play = PlainsActs.play(PlainsCases.families[0], .walking(isTogether: false, moves: true), hand: place)
            for hand in play.hands {
                let down = PlainsHandArt.sleeveEnd * hand.scale * cos(hand.degrees * .pi / 180)
                #expect(hand.point.y + down > 300 * 4, "\(place)")
            }
            #expect(!play.hands.isEmpty)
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

    @Test("Given his finger anywhere, when the child goes once round, then it comes back, on the lawn, and his hand stays one")
    func onceRound() throws {
        let cast = try #require(PlainsCases.casts.first)
        // Where the second walk's surprise finds it, on each route.
        for start in [Spot(x: 0.42, y: 0.375), Spot(x: 0.565, y: 0.37), Spot(x: 0.51, y: 0.385)] {
            let hands: [Spot?] = [nil, start] + [-0.25, -0.1, 0, 0.1, 0.25].flatMap { x in
                [-0.25, -0.1, 0.1, 0.25].map { Spot(x: start.x + x, y: start.y + $0) }
            }
            for hand in hands {
                let middle = PlainsLawn.roundAbout(from: start, hand: hand)
                for part in PlainsActs.whole {
                    let spot = PlainsLawn.onceRound(middle, from: start, progress: part)
                    if part == 0 || part > 0.999 { #expect(abs(spot.x - start.x) < 0.0001 && abs(spot.y - start.y) < 0.0001) }
                    #expect((0.1...0.9).contains(spot.x) && (0...0.68).contains(spot.y), "\(String(describing: hand)) \(part)")
                    let far = distance(ArtVector(x: spot.x, y: spot.y), ArtVector(x: middle.x, y: middle.y))
                    #expect((0.1...0.17).contains(far), "\(String(describing: hand)): \(far)")
                }
                let sides = PlainsActs.whole.flatMap { part in
                    PlainsPlay(cast: cast, moment: PlainsMoment(
                        act: .onceRound(part, around: middle), way: .twoFeet, start: Spot(x: 0.47, y: 0), child: start,
                        hand: hand, heading: 1, dew: PlainsDew(), hedgehog: nil
                    ), time: nil).hands.map(\.isLeft)
                }
                #expect(Set(sides).count == (hand == nil ? 0 : 1))
            }
        }
    }
}
