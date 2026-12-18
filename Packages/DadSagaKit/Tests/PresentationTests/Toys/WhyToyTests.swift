import CoreGraphics
import Testing
@testable import WorldToys

@MainActor
@Suite("The Kingdom of Why's toy: the shadow theatre")
struct WhyToyTests {
    /// An iPhone upright, and the open iPhone Duo on its side.
    private static let rooms = [Room(CGSize(width: 402, height: 874)), Room(CGSize(width: 920, height: 620))]

    // MARK: Every touch counts

    @Test("Given a toy let go quickly, then it lands where the finger let go, not where the toy was", arguments: Prop.allCases)
    func quickThrow(_ prop: Prop) {
        for room in Self.rooms {
            for frames in [0, 1, 3] {
                let sut = theatre(room), foot = CGPoint(x: (room.farthest(prop) + room.nearest(prop)) / 2, y: 500)
                pass(0.5, sut)
                sut.touch(at: grip(prop, sut))
                sut.touch(at: foot.moved(0, -30))
                for _ in 0..<frames { sut.tick(1.0 / 60) }
                sut.lift()
                sut.lose()
                pass(4, sut)
                #expect(far(sut.scene.pieces[prop.rawValue].place, foot) < 1, "\(prop), \(frames) frames")
                #expect(isAlive(prop, sut))
            }
        }
    }

    @Test("Given a toy on the rug, when tapped, then it goes to the light and comes alive", arguments: Prop.allCases)
    func tapOnTheRug(_ prop: Prop) {
        let sut = theatre(Self.rooms[0])
        press(prop, sut)
        pass(4, sut)
        #expect(isAlive(prop, sut))
    }

    @Test("Given a shadow in the middle of its trick, when touched again, then it does it once more")
    func touchDuringTrick() {
        let sut = theatre(Self.rooms[0])
        press(.teddy, sut)
        pass(4, sut)
        func touchShadow() {
            let piece = sut.scene.pieces[Prop.teddy.rawValue]
            sut.touch(at: piece.shadow.moved(0, -30 * piece.size))
            sut.lift()
        }
        touchShadow()
        pass(0.4, sut)
        touchShadow()
        // One trick takes 0.8 of a second.
        pass(0.6, sut)
        #expect(sut.scene.pieces[Prop.teddy.rawValue].figure.trick > 0)
        pass(1, sut)
        #expect(sut.scene.pieces[Prop.teddy.rawValue].figure.trick == 0)
    }

    @Test("Given a toy in the air, when touched, then it is in his hand")
    func caught() {
        let sut = theatre(Self.rooms[0])
        press(.ball, sut)
        pass(0.2, sut)
        #expect(sut.scene.pieces[Prop.ball.rawValue].lift > 20)
        sut.touch(at: grip(.ball, sut))
        sut.tick(1.0 / 60)
        #expect(sut.scene.pieces[Prop.ball.rawValue].isHeld)
    }

    // MARK: A touch the system takes away

    @Test("Given a toy in his hand, when the system takes the touch away, then it goes back where he took it from")
    func lostToy() {
        let sut = theatre(Self.rooms[0]), light = CGPoint(x: 250, y: 470)
        pass(0.5, sut)
        sut.touch(at: grip(.box, sut))
        sut.touch(at: light)
        pass(0.5, sut)
        sut.lose()
        pass(3, sut) { #expect($0.pieces[Prop.box.rawValue].figure.life == 0) }
        #expect(far(sut.scene.pieces[Prop.box.rawValue].place, sut.room.homes(.box)) < 1)

        press(.ball, sut)
        pass(4, sut)
        let place = sut.scene.pieces[Prop.ball.rawValue].place
        sut.touch(at: grip(.ball, sut))
        sut.touch(at: CGPoint(x: 60, y: 640))
        pass(0.5, sut)
        sut.lose()
        pass(3, sut)
        #expect(far(sut.scene.pieces[Prop.ball.rawValue].place, place) < 1)
    }

    @Test("Given his bird on the wall, when the system takes the touch away, then it flies off, and nothing is felt")
    func lostBird() {
        let sut = theatre(Self.rooms[0])
        press(.stick, sut)
        pass(4, sut)
        sut.touch(at: CGPoint(x: 380, y: 100))
        pass(0.5, sut)
        #expect(sut.scene.birds.count == 1)
        var taps = 0
        sut.tap = { _ in taps += 1 }
        sut.lose()
        #expect(taps == 0)
        pass(6, sut)
        #expect(sut.scene.birds.isEmpty)
    }

    @Test("Given no finger on it, when the system tells of a lost touch, then nothing changes")
    func lostNothing() {
        let sut = theatre(Self.rooms[0]), other = theatre(Self.rooms[0])
        sut.lose()
        pass(1, sut)
        pass(1, other)
        #expect(sut.scene.pieces.map(\.place) == other.scene.pieces.map(\.place) && sut.scene.birds.isEmpty)
    }

    // MARK: Safe, whatever he does

    @Test("The light is a hand's breadth from every toy, and farther from cloth")
    func distance() {
        for room in Self.rooms {
            for prop in Prop.allCases {
                let gap = room.owl.x - 30 - (room.nearest(prop) + Room.half(prop))
                #expect(abs(gap - (prop == .teddy ? 30 : 10)) < 0.001)
            }
        }
    }

    @Test("Given a frantic finger, then nothing is on, over or against the light, and the child stays in bed", arguments: [1, 2])
    func frantic(_ seed: UInt64) {
        for room in Self.rooms {
            let sut = theatre(room), dice = Dice(seed: seed)
            for _ in 0..<60 * 60 {
                play(sut, dice)
                sut.tick(1.0 / 60)
                check(sut.scene, room)
            }
            sut.lift()
            pass(6, sut)
            #expect(sut.shadowsAlone <= Theatre.most)
        }
    }

    @Test("Given a toy let go high by the light, when it falls home to the rug, then it never passes in front of the light")
    func fallsHome() {
        for room in Self.rooms {
            for prop in Prop.allCases {
                let sut = theatre(room)
                sut.touch(at: grip(prop, sut))
                sut.touch(at: CGPoint(x: room.owl.x, y: 150))
                pass(1, sut) { check($0, room) }
                sut.touch(at: CGPoint(x: room.owl.x, y: 650))
                sut.lift()
                pass(3, sut) { check($0, room) }
                #expect(far(sut.scene.pieces[prop.rawValue].place, room.homes(prop)) < 1, "\(prop)")
            }
        }
    }

    private func check(_ scene: Theatre.Scene, _ room: Room) {
        let owl = CGRect(x: room.owl.x - 28, y: room.owl.y - 42, width: 56, height: 75)
        for piece in scene.pieces {
            let half = Room.half(piece.prop), tall = Room.tall(piece.prop), place = piece.place
            if place.y <= Room.rug { #expect(place.x <= room.nearest(piece.prop) + 0.001, "\(piece.prop) \(place)") }
            let body = CGRect(x: place.x - half, y: place.y - piece.lift - tall, width: half * 2, height: tall)
            #expect(!body.intersects(owl), "\(piece.prop) \(place) \(piece.lift)")
            #expect(place.x.isFinite && piece.shadow.x.isFinite && piece.size < 4 && abs(piece.give) <= 0.28)
        }
        #expect(abs(scene.child.tilt) < 25 && (0...1).contains(scene.child.joy))
        #expect(scene.marks.count <= 26)
    }

    private func play(_ theatre: Theatre, _ dice: Dice) {
        let room = theatre.room, roll = dice.roll()
        switch roll {
        case ..<0.06: theatre.lift()
        case ..<0.07: theatre.lose()
        case ..<0.14: theatre.touch(at: grip(Prop.allCases[Int(dice.roll() * 5)], theatre))
        case ..<0.3:
            let down = mix(room.top, Room.height, dice.roll())
            theatre.touch(at: CGPoint(x: dice.roll() * room.width, y: down))
        case ..<0.32:
            theatre.lift()
            theatre.touch(at: room.seat.moved(0, -60))
            theatre.lift()
        default: break
        }
    }

    @Test("Given an hour of touches, some of them lost, then a touch still answers")
    func anHour() async {
        let sut = theatre(Self.rooms[0]), dice = Dice(seed: 5)
        for _ in 0..<60 * 60 * 20 {
            play(sut, dice)
            sut.tick(1.0 / 20)
            // The main actor is given up between frames, so that the package's other tests on it keep their time limits.
            await Task.yield()
        }
        sut.lose()
        pass(8, sut)
        for prop in Prop.allCases {
            sut.touch(at: grip(prop, sut))
            sut.tick(1.0 / 60)
            #expect(sut.scene.pieces[prop.rawValue].isHeld, "\(prop)")
            sut.lose()
            pass(3, sut)
        }
        #expect(sut.scene.birds.count <= 3)
    }

    // MARK: The screen

    @Test("Given toys in the light, when the screen folds or turns, then they stay there, alive")
    func anotherSize() {
        let sut = theatre(Self.rooms[0])
        for prop in [Prop.ball, .stick] {
            press(prop, sut)
            pass(3, sut)
        }
        for room in Self.rooms.reversed() {
            sut.room = room
            pass(3, sut)
            #expect(isAlive(.ball, sut) && isAlive(.stick, sut) && !isAlive(.teddy, sut))
        }
    }

    @Test("Given a frame with no time in it, or a long gap, then the toy goes on from where it was")
    func oddFrames() {
        let sut = theatre(Self.rooms[0])
        press(.ball, sut)
        sut.tick(0)
        sut.tick(600)
        #expect(sut.scene.time == 0.05 && sut.scene.pieces.allSatisfy { $0.place.x.isFinite && $0.turn.isFinite })
    }

    // MARK: Reduce Motion

    @Test("Given Reduce Motion, when he touches nothing, then the toys, their shadows and the child's hands are still")
    func calm() throws {
        let sut = theatre(Self.rooms[0], isCalm: true)
        for prop in [Prop.ball, .stick, .box] {
            press(prop, sut)
            pass(3, sut)
        }
        #expect(isAlive(.ball, sut) && isAlive(.stick, sut) && isAlive(.box, sut))
        pass(12, sut)
        let before = sut.scene
        pass(9, sut) { scene in
            #expect(scene.airTime == before.airTime && scene.beat == before.beat && scene.marks.isEmpty)
            for (now, then) in zip(scene.pieces, before.pieces) {
                #expect(far(now.place, then.place) < 0.01 && far(now.shadow, then.shadow) < 0.01, "\(now.prop)")
                #expect(now.figure.time == then.figure.time && now.figure.ownTime == 0 && abs(now.turn - then.turn) < 0.01)
            }
            #expect(far(scene.child.right, before.child.right) < 0.01 && abs(scene.child.tilt - before.child.tilt) < 0.01)
            #expect(scene.hint?.isStill != false)
        }
        #expect(sut.scene.hint != nil)
    }

    @Test("Given Reduce Motion, when his hand rests on the wall, then the bird's wings rest too, and they beat as it moves")
    func calmBird() throws {
        let sut = theatre(Self.rooms[0], isCalm: true)
        sut.touch(at: CGPoint(x: 200, y: 100))
        pass(2, sut)
        let wings = try #require(sut.scene.birds.first).bend
        pass(1, sut) { #expect(abs(($0.birds.first?.bend ?? 9) - wings) < 0.01) }
        sut.touch(at: CGPoint(x: 330, y: 100))
        pass(0.2, sut)
        #expect(abs(try #require(sut.scene.birds.first).bend - wings) > 0.05)
    }
}

extension WhyToyTests {
    private func theatre(_ room: Room, isCalm: Bool = false) -> Theatre {
        let dice = Dice(seed: 7), theatre = Theatre(chance: { dice.roll() })
        theatre.room = room
        theatre.isCalm = isCalm
        return theatre
    }

    private func pass(_ seconds: Double, _ theatre: Theatre, each check: (Theatre.Scene) -> Void = { _ in }) {
        for _ in 0..<Int(seconds * 60) {
            theatre.tick(1.0 / 60)
            check(theatre.scene)
        }
    }

    /// Where he takes a toy.
    private func grip(_ prop: Prop, _ theatre: Theatre) -> CGPoint {
        let piece = theatre.scene.pieces[prop.rawValue]
        return piece.place.moved(0, -30 - piece.lift)
    }

    private func press(_ prop: Prop, _ theatre: Theatre) {
        theatre.touch(at: grip(prop, theatre))
        theatre.lift()
    }

    private func isAlive(_ prop: Prop, _ theatre: Theatre) -> Bool { theatre.scene.pieces[prop.rawValue].figure.life >= 1 }
}

/// The same chance every time.
private final class Dice {
    private var state: UInt64

    init(seed: UInt64) { state = seed }

    /// From 0 up to 1.
    func roll() -> Double {
        state = state &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
        return Double((state >> 33) % 1_000_000) / 1_000_000
    }
}
