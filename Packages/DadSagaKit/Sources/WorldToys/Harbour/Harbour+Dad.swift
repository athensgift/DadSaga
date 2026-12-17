import Foundation
import HeroArt

extension Harbour {
    /// He looks where the light is; nothing else of him moves unless he is touched.
    func feel(_ seconds: Double) {
        mood.waving += seconds
        mood.hugging += seconds
        let isHeld = voyage.teddy == .held, isCatching = if case .leaping = voyage.teddy { true } else { false }
        var isOpening = false, isHopping = false
        if case .hopping(let time) = voyage.teddy {
            isOpening = time < Self.openSeconds
            isHopping = true
        }
        if finger.power > 0.2 {
            mood.look.goal = max(-1, min(1, (finger.light.x - map.dadFeet.x) / (170 * map.unit)))
        } else {
            mood.look.goal = voyage.teddy == .away ? 0.25 : isHeld ? 0 : 0.7
        }
        mood.look.tick(seconds, pace: 8)
        mood.wave.goal = mood.waving < 2.1 ? 1 : 0
        mood.wave.tick(seconds, pace: mood.wave.goal > 0 ? 12 : 8, damping: 0.75)
        // Wide open to catch it, and closed round it only when it is there.
        mood.hold.goal = isHeld ? 1 : isCatching || isOpening ? 0.22 : 0
        mood.hold.tick(seconds, pace: isOpening ? 15 : 11, damping: 0.85)
        mood.hug.goal = isHeld && mood.hugging < 2.4 ? 1 : 0
        mood.hug.tick(seconds, pace: 9, damping: 0.8)
        let isGlad = mood.waving < 2.6 || mood.hugging < 3.2 || isCatching || isHopping
        mood.smile.goal = isGlad ? 1 : isHeld ? 0.45 : 0.15 + 0.3 * evening.lamp
        mood.smile.tick(seconds, pace: 8)
        mood.dangle.tick(seconds, pace: 6, damping: 0.13)
        dad = pose(isHeld: isHeld, isOpening: isOpening)
        let light = lightOnDad
        if light != dadLight { dadLight = light }
    }

    private func pose(isHeld: Bool, isOpening: Bool) -> HarbourWaitingDad.Pose {
        var pose = HarbourWaitingDad.Pose()
        pose.look = mood.look.value
        pose.smile = mood.smile.value
        pose.breath = sin(breeze * 1.7)
        pose.sway = sin(breeze * 1.15)
        let isBlinking = time.truncatingRemainder(dividingBy: 4.3) < 0.13
        pose.hasClosedEyes = mood.hugging < 2.2 && isHeld && mood.hug.value > 0.4 || isBlinking
        pose.wave = min(1.04, max(0, mood.wave.value))
        pose.swing = sin(mood.waving * 9.5) * min(1, mood.waving * 3)
        pose.hold = min(1.05, max(0, mood.hold.value))
        pose.hug = min(1.05, max(0, mood.hug.value))
        pose.hasTeddy = isHeld || isOpening
        pose.dangle = mood.dangle.value + sin(breeze * 1.3) * 3
        return pose
    }

    /// In fiftieths, so that his drawing changes with it only as often as anyone can see.
    private var lightOnDad: Double {
        var lit = 0.0
        for lantern in lanterns {
            lit += lantern.ember.level * exp(-away(lantern.foot, map.dadFeet) / (120 * map.unit)) * 0.85
        }
        if case .moored = voyage.teddy { lit += 0.15 }
        lit += finger.power * exp(-away(finger.light, map.dadFeet, y: -80 * map.unit) / (120 * map.unit)) * 0.8
        return (min(1, lit) * 50).rounded() / 50
    }
}
