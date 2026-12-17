import CoreGraphics
import Foundation
import HeroArt

extension Night {
    func touchWater(_ point: CGPoint) {
        ring(point, 1)
        tap(.soft(0.5))
        // An empty leaf calls the nearest frog.
        let pad = scene.pads.firstIndex { hypot(($0.x - point.x) / 34, ($0.y - point.y) / 15) < $0.size }
        guard let pad else { return }
        padSpeeds[pad] += 60
        callFrog(to: pad)
    }

    func ring(_ point: CGPoint, _ size: Double) {
        mark(&scene.rings, point, point.y < 400 ? size * 0.6 : size)
        if scene.rings.count > 14 { scene.rings.removeFirst() }
        for index in scene.pads.indices {
            let far = hypot(scene.pads[index].x - point.x, (scene.pads[index].y - point.y) * 2)
            if far < 90 { padSpeeds[index] += 22 * size * (1 - far / 90) }
        }
    }

    /// The fish goes its own way, and comes to a finger that rests on the water.
    func swim(_ step: Double) {
        var drawn = scene.fish
        let pace = fishPace()
        let across = fish.goal.x - drawn.x, down = fish.goal.y - drawn.y, far = max(1, hypot(across, down))
        fish.speed.dx = SwampEase.toward(fish.speed.dx, across / far * pace, 2.4, step)
        fish.speed.dy = SwampEase.toward(fish.speed.dy, down / far * pace, 2.4, step)
        drawn.x += fish.speed.dx * step
        drawn.y += fish.speed.dy * step
        var left = atan2(fish.speed.dy, fish.speed.dx) * 180 / .pi - drawn.angle
        left -= (left / 360).rounded() * 360
        let swum = hypot(fish.speed.dx, fish.speed.dy)
        if swum > 0.01 { drawn.angle += left * min(1, step * 5) }
        fish.tail += step * ((isCalm ? 0 : 3) + swum * 0.14)
        drawn.tail = sin(fish.tail) * 0.8
        let isNear = pace > 22 || finger?.point.y ?? 0 > 482
        drawn.shown = SwampEase.toward(drawn.shown, isNear ? 0.95 : 0.4, 2, step)
        scene.fish = drawn
    }

    /// How fast it goes, and a new goal as it gets to the last one.
    private func fishPace() -> Double {
        if let finger, finger.point.y > 482, finger.held > 0.35 {
            fish.goal = CGPoint(x: finger.point.x, y: finger.point.y + 10)
            return isFishThere(26) ? 14 : 120
        }
        guard !isCalm else { return 0 }
        if isFishThere(24) {
            fish.goal = CGPoint(x: chance(20...370), y: chance(500...max(530, min(680, visible.maxY - 16))))
        }
        return 22
    }

    private func isFishThere(_ reach: Double) -> Bool {
        hypot(fish.goal.x - scene.fish.x, fish.goal.y - scene.fish.y) < reach
    }
}
