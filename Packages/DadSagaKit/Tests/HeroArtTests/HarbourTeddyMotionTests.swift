import CoreGraphics
import Testing
@testable import HeroArt

@Suite("The teddy in his hand")
struct HarbourTeddyMotionTests {
    private static let ground = HarbourTeddyMotion.Support.ground(y: 250, sides: 40...350)
    private let start = CGPoint(x: 100, y: 120)

    /// Carried from side to side, the finger as a function of time.
    private func carry(
        _ motion: inout HarbourTeddyMotion, seconds: Double, frames: Double = 60, each: (HarbourTeddyMotion) -> Void = { _ in },
        _ support: (Double) -> HarbourTeddyMotion.Support
    ) {
        for frame in 0..<Int(seconds * frames) {
            motion.advance(seconds: 1 / frames, support(Double(frame) / frames))
            each(motion)
        }
    }

    /// Goes from x 100 to x 260 in a quarter of a second, then stays.
    private func flick(_ time: Double) -> HarbourTeddyMotion.Support {
        .finger(CGPoint(x: 100 + 160 * min(1, time / 0.25), y: 80))
    }

    @Test("Given a still finger, when it is held, then it hangs under the finger, at rest")
    func hangs() {
        var motion = HarbourTeddyMotion(sittingAt: start)
        carry(&motion, seconds: 8) { _ in .finger(CGPoint(x: 180, y: 60)) }
        #expect(abs(motion.place.x - 180) < 0.5)
        #expect((60...90).contains(motion.place.y), "under the finger, so its face shows")
        #expect(abs(motion.pose.body) < 1 && abs(motion.pose.legs.left) < 1 && motion.pose.sit < 0.01)
        #expect(!motion.isDown)
    }

    @Test("Given a quick move, when it is carried, then the body trails it and the legs follow later than the body")
    func lateLimbs() {
        var motion = HarbourTeddyMotion(sittingAt: start)
        carry(&motion, seconds: 3) { _ in .finger(CGPoint(x: 100, y: 80)) }
        var body: [Double] = [], legs: [Double] = []
        carry(&motion, seconds: 1.5, each: { body.append($0.pose.body); legs.append($0.pose.legs.left) }, flick)
        let widest = body.map(abs).max() ?? 0
        #expect(widest > 15, "it swings: \(widest)")
        // Going right, what hangs is left behind: clockwise.
        let bodyPeak = body.firstIndex(of: body.max() ?? 0) ?? 0, legsPeak = legs.firstIndex(of: legs.max() ?? 0) ?? 0
        #expect(body.prefix(12).allSatisfy { $0 > -0.5 })
        #expect(legsPeak > bodyPeak, "legs \(legsPeak), body \(bodyPeak)")
    }

    @Test("Given a finger that goes wild, when it is carried, then nothing turns all the way round")
    func limits() {
        var motion = HarbourTeddyMotion(sittingAt: start)
        carry(&motion, seconds: 6, each: { motion in
            #expect(abs(motion.pose.body) <= 68)
            #expect(abs(motion.pose.legs.left) < 130 && abs(motion.pose.arms.right) < 130)
            #expect(abs(motion.pose.stretch) <= 0.2 && motion.pose.lift <= 1)
            #expect(motion.place.x.isFinite && motion.place.y.isFinite)
        }, { time in .finger(CGPoint(x: Int(time * 8).isMultiple(of: 2) ? 10 : 380, y: 60)) })
    }

    @Test("Given screens of 60 and 120 frames a second, when it is carried the same way, then it moves the same")
    func sameOnEveryScreen() {
        var slow = HarbourTeddyMotion(sittingAt: start), fast = slow
        carry(&slow, seconds: 1, frames: 60, flick)
        carry(&fast, seconds: 1, frames: 120, flick)
        #expect(abs(slow.place.x - fast.place.x) < 2)
        #expect(abs(slow.pose.body - fast.pose.body) < 4)
    }

    @Test("Given it is let go, when it drops, then it lands sitting on the ground, between its sides, and stays there")
    func lands() {
        var motion = HarbourTeddyMotion(sittingAt: start)
        carry(&motion, seconds: 0.3, flick)
        #expect(!motion.isDown)
        carry(&motion, seconds: 4) { _ in Self.ground }
        #expect(motion.isDown)
        #expect(abs(motion.place.y + HarbourTeddyMotion.sittingHeight - 250) < 0.5)
        #expect((39.5...350.5).contains(motion.place.x))
        #expect(motion.pose.sit > 0.99 && abs(motion.pose.body) < 1)
        let there = motion.place
        carry(&motion, seconds: 1) { _ in Self.ground }
        #expect(abs(motion.place.x - there.x) < 0.5)
    }

    @Test("Given it is let go lower than it can sit, when it settles, then it comes up to its seat without a jump")
    func letGoLow() {
        var motion = HarbourTeddyMotion(sittingAt: start)
        carry(&motion, seconds: 3) { _ in .finger(CGPoint(x: 180, y: 240)) }
        var last = motion.place.y
        carry(&motion, seconds: 3, each: { now in
            #expect(abs(now.place.y - last) < 18, "a jump of \(now.place.y - last)")
            last = now.place.y
        }, { _ in Self.ground })
        #expect(motion.isDown && abs(motion.place.y + HarbourTeddyMotion.sittingHeight - 250) < 0.5)
    }

    @Test("Given it is let go past a side, when it falls, then it drifts back in without a jump")
    func letGoPastASide() {
        for finger in [5.0, 385] {
            var motion = HarbourTeddyMotion(sittingAt: start)
            carry(&motion, seconds: 3) { _ in .finger(CGPoint(x: finger, y: 60)) }
            var last = motion.place.x
            carry(&motion, seconds: 4, each: { now in
                #expect(abs(now.place.x - last) < 8, "a jump of \(now.place.x - last)")
                last = now.place.x
            }, { _ in Self.ground })
            #expect((39.5...350.5).contains(motion.place.x) && motion.isDown)
        }
    }

    @Test("Given the taxi's seat, when it is put there, then it is down only once it sits in it")
    func seat() {
        var motion = HarbourTeddyMotion(hangingFrom: HarbourStage.overTheSeat)
        motion.advance(seconds: 1.0 / 60, .seat(HarbourStage.seat))
        #expect(!motion.isDown)
        carry(&motion, seconds: 3) { _ in .seat(HarbourStage.seat) }
        #expect(motion.isDown)
        #expect(abs(motion.place.x - HarbourStage.seat.x) < 0.5 && abs(motion.place.y - HarbourStage.seat.y) < 0.5)
    }

    @Test("Given Reduce Motion, when it is carried and let go, then it is there at once and nothing swings")
    func reduceMotion() {
        var motion = HarbourTeddyMotion(sittingAt: start)
        motion.advance(seconds: 1.0 / 60, .finger(CGPoint(x: 300, y: 80)), isResting: true)
        #expect(motion.place.x == 300 && motion.pose == .hanging && !motion.isDown)
        motion.advance(seconds: 1.0 / 60, Self.ground, isResting: true)
        #expect(motion.place == CGPoint(x: 300, y: 250 - HarbourTeddyMotion.sittingHeight))
        #expect(motion.pose == .sitting && motion.isDown)
    }

    @Test("Given the app was away, when the time comes back in one piece, then it goes on from where it was")
    func longPause() {
        var motion = HarbourTeddyMotion(sittingAt: start)
        motion.advance(seconds: 3600, Self.ground)
        #expect(motion.place.y.isFinite && motion.place.y <= 250)
        let before = motion
        motion.advance(seconds: -5, Self.ground)
        #expect(motion == before)
    }
}
