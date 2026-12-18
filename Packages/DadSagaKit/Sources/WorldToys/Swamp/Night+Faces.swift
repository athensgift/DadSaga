import CoreGraphics
import Foundation
import HeroArt

extension Night {
    func moveFaces(_ step: Double) {
        let sleep = scene.sleep, yawning = yawn(step)
        openEyes(step, yawning: yawning)
        scene.yawn = SwampEase.toward(scene.yawn, max(yawning, scene.alert * 0.22), 14, step)
        let smile = max(0.15, 0.55 - 0.35 * sleep + 0.5 * faces.giggle - scene.alert * 0.4)
        scene.smile = SwampEase.toward(scene.smile, smile, 6, step)
        let awake = SwampEase.smooth(1 - min(1, sleep * 1.5)) * (scene.isInCot ? 1 : 0.75)
        let byItself = isCalm ? 0 : max(awake, yawning * 0.5)
        let lively = max(faces.giggle * (1 - 0.6 * sleep), scene.alert, byItself)
        scene.kick = SwampEase.toward(scene.kick, lively, 3.5, step)
        scene.wave += step * (0.35 + 0.65 * scene.kick)
        scene.breath = isCalm ? 0 : sin(scene.time * (2.4 - 0.9 * sleep))
        look(step)
    }

    private func yawn(_ step: Double) -> Double {
        let yawn = faces.yawn
        faces.yawn += step
        guard yawn < 1.9 else { return 0 }
        return SwampEase.smooth(min(1, yawn / 0.6)) * (1 - SwampEase.smooth(max(0, (yawn - 1.1) / 0.8)))
    }

    private func openEyes(_ step: Double, yawning: Double) {
        let sleep = scene.sleep
        faces.baby.time += step
        faces.baby.next -= step
        let long = 0.16 + 1.5 * sleep * sleep
        if faces.baby.next < 0, sleep < 0.97 {
            faces.baby = .init(next: long + 2.6 - 1.3 * sleep + chance(0...1.4), time: 0)
        }
        // Down, shut for a moment, and up again: the sleepier, the slower.
        let part = faces.baby.time / long
        let shut = part < 1
            ? SwampEase.smooth(min(1, part / 0.35)) * (1 - SwampEase.smooth(max(0, (part - 0.55) / 0.45))) : 0
        var open = 1 - 0.62 * SwampEase.smooth(max(0, (sleep - 0.15) / 0.75)) + 0.15 * scene.alert
            + 0.1 * faces.giggle * (1 - sleep)
        open *= 1 - SwampEase.smooth(max(0, (sleep - 0.86) / 0.12))
        open = max(open, scene.alert * 0.9) * (1 - shut) * (1 - 0.8 * yawning)
        scene.eyes = SwampEase.toward(scene.eyes, open, 16, step)

        faces.dad.time += step
        faces.dad.next -= step
        if faces.dad.next < 0 { faces.dad = .init(next: chance(2.6...5), time: 0) }
        scene.dadEyes = 1 - 0.9 * max(0, 1 - abs(faces.dad.time - 0.09) / 0.09)
    }

    /// The baby's eyes go after what moves; his go to the baby, and for a moment to where he is touched.
    private func look(_ step: Double) {
        if faces.sight != nil { faces.sight?.left -= step }
        if let left = faces.sight?.left, left < 0 { faces.sight = nil }
        let baby = scene.isInCot ? SwampLullaby.pillowless : CGPoint(x: dadX - 44, y: 324)
        let sight = faces.sight?.point
        let turn = sight.map { SwampEase.within(1, (baby.y - 40 - $0.y) / 130 + ($0.x - baby.x) / 400) }
            ?? sin(scene.drift * 0.55) * 0.5
        scene.gaze = SwampEase.toward(scene.gaze, turn * (1 - scene.sleep), 5, step)
        let seen = scene.alert > 0.3 || isCarrying ? baby : sight ?? baby
        scene.dadLook.dx = SwampEase.toward(scene.dadLook.dx, SwampEase.within(1, (seen.x - dadX) / 90), 5, step)
        scene.dadLook.dy = SwampEase.toward(scene.dadLook.dy, SwampEase.within(1, (seen.y - 240) / 120), 5, step)
    }
}
