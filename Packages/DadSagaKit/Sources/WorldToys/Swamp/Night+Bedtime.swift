import CoreGraphics
import HeroArt

/// The baby: down, and up.
extension Night {
    var isDrowsy: Bool { scene.sleep > 0.66 }

    func letGo(_ finger: Finger) {
        if scene.isInCot {
            // Pulled far enough, he takes it up by himself; else he lets it be.
            bedtime.isWanted = finger.anchor.y - finger.point.y > 46
            bedtime.isLeaving = !bedtime.isWanted
            bedtime.wish = 0
        } else {
            // Pulled past the rail it goes on down, as gently after a quick pull; before it, back to his chest.
            let rail = finger.carriedFrom > 0.5 ? 0.75 : finger.hasSwayed ? 0.5 : 0.25
            bedtime.wish = isDrowsy && wish(of: finger) > rail ? 1 : 0
            bedtime.isLeaving = bedtime.wish == 1
        }
    }

    /// How far down his finger has pulled it by now, with no tick needed in between.
    private func wish(of finger: Finger) -> Double {
        max(0, min(1, finger.carriedFrom + (finger.point.y - finger.anchor.y) / 165))
    }

    func carry(_ step: Double) {
        if let finger, finger.grip == .carrying {
            if scene.isInCot {
                bedtime.isWanted = finger.point.y - finger.anchor.y < -10
            } else if finger.carriedFrom > 0.5 || isDrowsy || scene.carried > 0.02 {
                bedtime.wish = wish(of: finger)
            }
        }
        if scene.isInCot { reach(step) } else { lower(step) }
        let moved = abs(scene.near - bedtime.lastNear)
        scene.steps += moved * 5
        scene.stride = SwampEase.toward(scene.stride, min(1, moved / step * 1.4), 10, step)
        bedtime.lastNear = scene.near
    }

    /// It lies in the cot: he comes as he is pulled, and takes it up.
    private func reach(_ step: Double) {
        bedtime.lying += step
        let goes = bedtime.isWanted || (isCarrying && !bedtime.isLeaving)
        scene.near = SwampEase.approach(scene.near, goes || scene.hands > 0.3 ? 1 : 0, top: 1.7, step)
        scene.hands = SwampEase.approach(scene.hands, goes && scene.near > 0.55 ? 1 : 0, top: 2.6, step)
        guard bedtime.isWanted, scene.hands > 0.995, scene.near > 0.995 else { return }
        // In his hands: it comes up as far as he has pulled.
        scene.isInCot = false
        scene.carried = 1
        if var finger, finger.grip == .carrying {
            finger.carriedFrom = 1
            finger.anchor = CGPoint(x: finger.point.x, y: min(finger.anchor.y, finger.point.y + 120))
            self.finger = finger
        } else {
            bedtime.wish = 0
        }
        bedtime.isWanted = false
        tap(.soft(0.7))
    }

    /// In his arms, or on its way between them and the cot.
    private func lower(_ step: Double) {
        scene.hands = 1
        // Woken on its way down, it comes back to his chest.
        if !isCarrying, !isDrowsy { bedtime.wish = 0 }
        scene.carried = SwampEase.approach(scene.carried, bedtime.wish, top: 0.95, step)
        scene.near = SwampEase.approach(scene.near, min(1, scene.carried * 1.3), top: 2.4, step)
        guard scene.carried > 0.998, bedtime.wish > 0.99, isDrowsy else {
            bedtime.lying = 0
            return
        }
        if bedtime.lying == 0 { tap(.soft(0.75)) }
        bedtime.lying += step
        // Down on the sheet: his hands wait for his finger.
        guard finger == nil || bedtime.lying > 0.7 else { return }
        scene.isInCot = true
        bedtime.isLeaving = true
        bedtime.lying = 0
        faces.waking = 0
    }

    /// Touched, or after a while: it opens its eyes by itself. Nothing is wrong.
    func stir() {
        faces.waking = 1
        faces.yawn = 0
        tap(.soft(0.5))
    }

    func sleep(_ step: Double) {
        let isStroking = finger?.grip == .stroking
        let abrupt = max(tilt.rough, min(1, max(0, (fingerSpeed - 950) / 700)) * (isStroking ? 0 : 1))
        scene.alert = SwampEase.toward(scene.alert, abrupt > 0.15 ? 1 : 0, abrupt > 0.15 ? 9 : 0.55, step)
        rocking.activity = SwampEase.toward(
            rocking.activity, abs(rocking.speed) + abs(rocking.dipSpeed) * 0.5, 1.1, step
        )
        if faces.waking > 0 {
            scene.sleep = SwampEase.toward(scene.sleep, 0.12, 1.1, step)
            if scene.sleep < 0.2 { faces.waking = 0 }
        } else if abrupt > 0.15 {
            scene.sleep = max(0, scene.sleep - step * 0.3 * abrupt)
        } else if scene.alert < 0.45, !scene.isInCot || scene.sleep < 1 {
            // Even, gentle swaying: a quarter of a minute and it is asleep. Once nearly there it goes by itself.
            let rocked = min(1, rocking.activity / 0.55)
            let rate = scene.sleep > 0.9 || (scene.isInCot && scene.sleep > 0.6) ? max(0.4, rocked) : rocked
            scene.sleep = min(1, scene.sleep + step / 16 * rate)
        }
        if scene.isInCot, scene.sleep >= 1, bedtime.lying > 48, !isCarrying { stir() }
        faces.giggle = max(0, faces.giggle - step * 0.8)
        for (index, asleep) in [0.4, 0.7].enumerated() where scene.sleep > asleep && faces.yawned == index {
            faces.yawned = index + 1
            faces.yawn = 0
        }
        if scene.sleep < 0.25 { faces.yawned = 0 }
    }
}
