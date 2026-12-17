import CoreGraphics
import Foundation
import HeroArt

extension Night {
    /// Left alone, a light shows the way: from side to side, down to the cot, up from it, or on the water.
    func call(_ step: Double) {
        guard idle > 3, finger == nil else {
            if let call = scene.call {
                let shown = call.shown - step * 4
                scene.call = shown > 0 ? (call.point, shown) : nil
            }
            calling = 0
            return
        }
        calling += step
        let turn = calling.truncatingRemainder(dividingBy: 4.2)
        let shown = SwampEase.smooth(min(1, turn / 0.5)) * (1 - SwampEase.smooth(max(0, (turn - 3.3) / 0.8)))
        // Without motion it only comes and goes, halfway.
        guard !isCalm else {
            (scene.call, scene.callTail) = ((signPoint(1.6), shown), [])
            return
        }
        scene.call = (signPoint(turn), shown)
        scene.callTail = (1...7).map { signPoint(max(0, turn - Double($0) * 0.075)) }
        if scene.isInCot, scene.sleep >= 0.6, turn > 1, turn - step <= 1 { ring(CGPoint(x: 232, y: 514), 0.9) }
    }

    private func signPoint(_ time: Double) -> CGPoint {
        let part = SwampEase.smooth(min(1, max(0, (time - 0.5) / 2.2)))
        if scene.isInCot {
            return scene.sleep < 0.6
                ? CGPoint(x: 275 - 70 * part, y: 352 - 112 * part)
                : CGPoint(x: 232 + 16 * sin(time * 2.2), y: 512 + 5 * cos(time * 2.2))
        }
        // Down from his chest towards the cot, steeply enough to be the pull that lays it down (`Night+Bedtime.swift`).
        if scene.sleep > 0.9 { return CGPoint(x: dadX + 10 + 30 * part, y: 330 + 90 * part) }
        let across = sin((time - 0.3) * 2.0)
        return CGPoint(x: dadX + 74 * across, y: 388 - 20 * across * across)
    }
}
