import CoreGraphics
import HeroArt

extension Night {
    /// What draws the sway: to where, how strongly, and how soon it settles.
    private struct Pull { var goal = 0.0, stiff = 5.0, soft = 0.95 }

    /// A weight on a spring. However fast the finger goes, its push and its speed have a limit: never a shake.
    func sway(_ step: Double) {
        let pull = pull()
        rocking.speed += SwampEase.within(13, (pull.goal - scene.sway) * pull.stiff - rocking.speed * pull.soft) * step
        rocking.speed = SwampEase.within(2.3, rocking.speed)
        scene.sway = SwampEase.within(1.05, scene.sway + rocking.speed * step)
        rocking.lagSpeed += SwampEase.within(16, (scene.sway - scene.lag) * 34 - rocking.lagSpeed * 6) * step
        rocking.lagSpeed = SwampEase.within(2.8, rocking.lagSpeed)
        scene.lag = SwampEase.within(1.25, scene.lag + rocking.lagSpeed * step)
        // At the knees: with each end of the sway a little, and as far as he is pulled while the baby isn't sleepy.
        var dip = abs(scene.sway) * 0.16
        if let finger, finger.grip == .carrying, !scene.isInCot, !isDrowsy {
            let down = max(0, finger.point.y - finger.anchor.y)
            dip += down / (down + 70) * 1.25
        }
        rocking.dipSpeed += SwampEase.within(14, (dip - scene.dip) * 90 - rocking.dipSpeed * 12) * step
        rocking.dipSpeed = SwampEase.within(8, rocking.dipSpeed)
        scene.dip = max(-0.5, min(1.8, scene.dip + rocking.dipSpeed * step))
    }

    private func pull() -> Pull {
        var pull = Pull()
        if var finger, finger.grip == .swaying {
            let wish = finger.sway + (finger.point.x - finger.anchor.x) / 88
            pull = Pull(goal: SwampEase.within(1, wish), stiff: 46, soft: 11.5)
            // Past the end the hold slides along, so that turning back is felt at once.
            if wish != pull.goal {
                finger.anchor.x = finger.point.x - (pull.goal - finger.sway) * 88
                self.finger = finger
            }
        } else if tilt.moving > 0.02 {
            pull.goal = tilt.lean * tilt.moving
            pull.stiff += 34 * tilt.moving
            pull.soft += 9 * tilt.moving
        }
        if scene.near > 0.05 {
            pull.goal *= 1 - scene.near
            pull.stiff += 30 * scene.near
            pull.soft += 9 * scene.near
        }
        return pull
    }

    /// Each end of a sway is felt, the frogs that are awake keep time with it, and the raft stirs the water.
    func feelTurns() {
        let farthest = rocking.farthest
        if abs(scene.sway) > abs(farthest), scene.sway * farthest >= 0 {
            rocking.farthest = scene.sway
            return
        }
        guard abs(farthest) > 0.28, abs(farthest) - abs(scene.sway) > 0.07 || scene.sway * farthest < 0 else { return }
        let side = farthest > 0 ? 1.0 : -1
        if isHolding || finger != nil { tap(.soft(0.32 + 0.35 * abs(farthest) - 0.18 * scene.sleep)) }
        ring(CGPoint(x: 195 + side * 158, y: 490), 0.6)
        rocking.farthest = 0
        let awake = frogs.indices.filter { isFrogAwake($0) && frogs[$0].hop == nil }
        guard !awake.isEmpty else { return }
        singer += 1
        frogs[awake[singer % awake.count]].sings = 0
    }
}
