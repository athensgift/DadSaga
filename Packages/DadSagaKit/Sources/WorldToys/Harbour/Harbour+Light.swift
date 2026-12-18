import Foundation

// His light: the water gives under it, and what it comes near wakes. The more is awake, the deeper the evening.

extension Harbour {
    /// The water under his finger: it gives, it rings while he rests on it, and it parts in front of him as he goes.
    func stir(_ seconds: Double) {
        finger.power += ((finger.isDown ? 1 : 0) - finger.power) * (1 - exp(-seconds * (finger.isDown ? 9 : 1.5)))
        let start = finger.last, end = finger.light
        let way = CGVector(dx: end.x - start.x, dy: end.y - start.y), long = hypot(way.dx, way.dy)
        finger.last = end
        guard finger.isDown else { return }
        finger.held += seconds
        let ease = 1 - exp(-seconds * 24)
        finger.velocity.dx += (way.dx / seconds - finger.velocity.dx) * ease
        finger.velocity.dy += (way.dy / seconds - finger.velocity.dy) * ease
        finger.sinceTap += long
        guard map.isWater(end) else { return }
        let unit = map.unit
        if finger.sinceTap > 30 * unit {
            finger.sinceTap = 0
            tap(.soft(min(0.6, 0.2 + long / seconds / 2600)))
        }
        part(from: start, along: way, in: seconds)
        sea.shine(at: end, radius: 26 * unit, seconds * 1.4)
        // Resting, he breathes with the sea.
        let pace = min(1300, long / seconds)
        sea.press(
            at: end, radius: 23 * unit, kick: cos(finger.held * 7.2) * 420 * seconds * max(0.25, 1 - pace / 260)
        )
    }

    /// In small steps along his way, so a quick stroke is one wake and not a row of dots.
    func part(from start: CGPoint, along way: CGVector, in seconds: Double) {
        let unit = map.unit, long = hypot(way.dx, way.dy), pace = min(1300, long / seconds)
        let steps = max(1, min(24, Int(long / (7 * unit)) + 1))
        for index in 1...steps {
            let part = Double(index) / Double(steps)
            let point = CGPoint(x: start.x + way.dx * part, y: start.y + way.dy * part)
            guard map.isWater(point) else { continue }
            sea.press(
                at: point, radius: (17 + min(9, pace / 110)) * unit,
                lift: -min(2.3, pace * seconds * 0.32) / Double(steps).squareRoot()
            )
            sea.shine(at: point, radius: 21 * unit, (long > 0.4 ? 0.2 : 0) * min(1, long / Double(steps) / 4 + 0.3))
        }
    }

    // MARK: What wakes

    func glow(_ seconds: Double) {
        if finger.isDown { wakeWhatIsNear(seconds) }
        for index in lanterns.indices { lanterns[index].ember.tick(seconds) }
        for index in boats.indices { boats[index].ember.tick(seconds) }
        for index in windows.indices { windows[index].ember.tick(seconds) }
        for index in stars.indices {
            if evening.isFestive, stars[index].rank < evening.festive / 9 { _ = stars[index].ember.wake(for: 4) }
            stars[index].ember.tick(seconds)
        }
        evening.tower.tick(seconds)
        voyage.boat.ember.tick(seconds)
    }

    func wakeWhatIsNear(_ seconds: Double) {
        let unit = map.unit, light = finger.light
        for index in lanterns.indices {
            let near = min(away(map.lampPlace(lanterns[index]), light), away(lanterns[index].foot, light))
            let reach = (34 + 34 * lanterns[index].size) * unit
            guard near < reach else { continue }
            wake(lantern: index)
            // His hand stirs the air by it.
            lanterns[index].speed += max(-9, min(9, finger.velocity.dx / 110)) * seconds * (1 - near / reach) * 5
        }
        for index in boats.indices {
            let place = boats[index].place
            if away(place, light, y: -10 * unit) < 62 * map.depth(place.y) * unit + 12 { wake(boat: index) }
        }
        wakeWindows(seconds)
        if light.y < map.horizon {
            for index in stars.indices where away(stars[index].place, light) < 46 * unit {
                if stars[index].ember.wake(for: 22 + stars[index].phase * 14) { tap(.soft(0.3)) }
            }
        }
        if away(map.lamp, light) < 30 * unit { _ = evening.tower.wake(for: 26) }
        if away(gull.place, light, y: -20 * unit) < 72 * unit { gull.notice() }
    }

    /// One after another, the nearest first.
    private func wakeWindows(_ seconds: Double) {
        let unit = map.unit, reach = (finger.isSlow ? 60 : 44) * unit
        for index in windows.indices {
            let far = away(windows[index].place, finger.light)
            guard far < reach else { continue }
            guard !windows[index].ember.isAwake else {
                _ = windows[index].ember.wake(for: 30)
                continue
            }
            guard chance(index + Int(time * 60), 7) < (1 - far / (70 * unit)) * seconds * 14 else { continue }
            _ = windows[index].ember.wake(for: 26 + chance(index, 8) * 20)
            tap(.light(0.35))
        }
    }

    func wake(lantern index: Int) {
        guard lanterns[index].ember.wake(for: 34 + Double(index) * 5) else { return }
        lanterns[index].speed += finger.velocity.dx >= 0 ? 1.5 : -1.5
        tap(.light(0.9))
    }

    func wake(boat index: Int) {
        guard boats[index].ember.wake(for: 40 + Double(index) * 6) else { return }
        // It lifts itself out of its sleep.
        boats[index].heave.speed += 42
        boats[index].roll.speed += index.isMultiple(of: 2) ? 1.1 : -1.1
        sea.press(at: boats[index].place, radius: 30 * map.unit, kick: -110)
        tap(.medium(0.5))
    }

    // MARK: The evening

    func darken(_ seconds: Double) {
        func part(_ embers: [Ember]) -> Double { embers.map(\.level).reduce(0, +) / Double(max(1, embers.count)) }
        evening.share = part(lanterns.map(\.ember)) * 0.4 + part(boats.map(\.ember)) * 0.4
            + part(windows.map(\.ember)) * 0.2
        if evening.share > 0.62, !evening.isFestive {
            evening.isFestive = true
            evening.festive = 0
            tap(.soft(1))
        } else if evening.share < 0.3 {
            evening.isFestive = false
            voyage.hasCome = false
        }
        evening.festive += seconds
        evening.night += (min(1, 0.12 + evening.share * 1.15) - evening.night) * (1 - exp(-seconds * 0.42))
        let shine = max(evening.isFestive ? 1 : 0, evening.tower.isAwake ? 0.85 : 0)
        evening.lamp += (shine - evening.lamp) * (1 - exp(-seconds * (shine > evening.lamp ? 0.9 : 0.35)))
        // Once round in about fourteen seconds, and it starts and stops as slowly as a tired man turns over.
        if !isCalm { turnBeam(seconds) }
        // Once for every evening, and again if he goes on playing in a long one.
        if evening.isFestive, evening.festive > 2.2, voyage.teddy == .away,
           !voyage.hasCome || (voyage.sinceTeddy > 20 && finger.idle < 3) {
            voyage.hasCome = true
            voyage.isOwnDoing = true
            voyage.teddy = .sailing(isIn: true)
        }
    }

    private func turnBeam(_ seconds: Double) {
        evening.turn = (evening.turn + seconds * 0.45 * min(1, evening.lamp * 1.4)).truncatingRemainder(dividingBy: 2 * .pi)
    }

    func swing(_ seconds: Double) {
        for index in lanterns.indices {
            var lantern = lanterns[index]
            let air = sin(breeze * 0.9 + Double(index) * 1.3) * 0.16 + sin(breeze * 0.37 + Double(index)) * 0.1
            lantern.speed += (-19 * lantern.swing - 0.85 * lantern.speed + (isCalm ? 0 : air)) * seconds
            lantern.swing = max(-0.9, min(0.9, lantern.swing + lantern.speed * seconds))
            lanterns[index] = lantern
        }
    }
}
