import CoreGraphics
import Foundation
import HeroArt

/// The fireflies, the moon and the stars.
extension Night {
    /// Where a firefly goes, how strongly, and how soon it settles.
    private struct Course { var goal: CGPoint, pull: Double, drag: Double }

    func nearestFly(to point: CGPoint, within reach: Double) -> Int? {
        nearest(scene.flies.map { hypot($0.x - point.x, $0.y - point.y) }, within: reach)
    }

    func glow(_ step: Double) {
        let called = playingFinger()
        for index in flies.indices { fly(index, after: called, step) }
        sky.heart = max(0, sky.heart - step)
        sky.sinceHeart += step
        // Enough of them awake: for a moment they draw something for him.
        if flies.count(where: { $0.lit > 0.35 }) >= 7, !isCalm, sky.heart == 0, sky.sinceHeart > 16 {
            sky.heart = 6.5
            sky.sinceHeart = 0
            tap(.medium(0.6))
        }
        sky.sinceMoon += step
        let isTouched = sky.sinceMoon < 1.2
        scene.moonGlow = SwampEase.toward(scene.moonGlow, isTouched ? 1 : 0, isTouched ? 5 : 1.2, step)
    }

    /// His finger, while it plays where they are.
    private func playingFinger() -> CGPoint? {
        guard let finger else { return nil }
        let isPlaying = isHolding
            ? finger.point.y < 300 && !isOnDad(finger.point) : finger.grip == .stroking || finger.held > 0.2
        return isPlaying ? finger.point : nil
    }

    private func fly(_ index: Int, after called: CGPoint?, _ step: Double) {
        let hush = scene.sleep, shift = Double(index) * 1.9
        let course = course(index, after: called, shift)
        var fly = flies[index], drawn = scene.flies[index]
        fly.speed.dx += ((course.goal.x - drawn.x) * course.pull - fly.speed.dx * course.drag) * step
        fly.speed.dy += ((course.goal.y - drawn.y) * course.pull - fly.speed.dy * course.drag) * step
        let pace = hypot(fly.speed.dx, fly.speed.dy), top = 260.0
        if pace > top { fly.speed = CGVector(dx: fly.speed.dx / pace * top, dy: fly.speed.dy / pace * top) }
        drawn.x += fly.speed.dx * step
        drawn.y += fly.speed.dy * step
        fly.lit = max(0, flies[index].lit - step * 0.11)
        let breath = 0.75 + 0.25 * sin(scene.drift * (1.5 - 0.7 * hush) + shift)
        let glow = (0.62 - 0.36 * hush + 0.5 * scene.alert) * breath + fly.lit
        drawn.glow = SwampEase.toward(drawn.glow, glow, 7, step)
        flies[index] = fly
        scene.flies[index] = drawn
    }

    private func course(_ index: Int, after called: CGPoint?, _ shift: Double) -> Course {
        let home = flies[index].home, drawn = scene.flies[index], time = scene.drift
        // With Reduce Motion each stays at its home.
        let wander = isCalm ? 0.0 : 1
        var course = Course(
            goal: CGPoint(
                x: home.x + 24 * wander * sin(time * 0.31 + shift), y: home.y + 15 * wander * sin(time * 0.43 + shift * 1.7)
            ),
            pull: 1.1 * (1 - 0.6 * scene.sleep + 0.8 * scene.alert), drag: 1.6
        )
        if let called, hypot(called.x - drawn.x, called.y - drawn.y) < 120 {
            // They come after his finger, each at its own side of it, and light up.
            let round = shift * 2.1 + time * 1.3
            course = Course(
                goal: CGPoint(x: called.x + 24 * sin(round), y: called.y - 12 + 20 * cos(round)), pull: 26, drag: 7
            )
            if flies[index].lit < 0.6, hypot(course.goal.x - drawn.x, course.goal.y - drawn.y) < 34 {
                flies[index].lit = 1.15
                tap(.light(0.35))
            }
        }
        if sky.heart > 0 {
            let turn = Double(index) / Double(flies.count) * 2 * .pi
            let across = 16 * pow(sin(turn), 3)
            let high = 13 * cos(turn) - 5 * cos(2 * turn) - 2 * cos(3 * turn) - cos(4 * turn)
            course = Course(goal: CGPoint(x: 196 + across * 2.7, y: 92 - high * 2.7), pull: 9, drag: 5)
            flies[index].lit = max(flies[index].lit, min(1, sky.heart / 1.5) * 0.9)
        }
        return course
    }

    func touchSky(_ point: CGPoint) {
        mark(&scene.stars, point, chance(0.85...1.25))
        tap(.light(0.4))
        guard !isCalm, sky.sinceFalling > 5, scene.falling == nil, scene.stars.count >= 3 else { return }
        sky.sinceFalling = 0
        scene.falling = .init(
            id: nextID(), x: min(visible.maxX - 20, point.x + 120), y: max(visible.minY + 20, point.y - 50)
        )
        faces.sight = .init(point: point, left: 2)
        tap(.soft(0.8))
    }
}
