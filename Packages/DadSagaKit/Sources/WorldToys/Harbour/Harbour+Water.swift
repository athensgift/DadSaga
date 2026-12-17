import Foundation

// What comes out of the water: waves on the pier, drops, and the fish.

extension Harbour {
    // MARK: The pier

    /// A wave that gets there breaks on its posts and sets the lanterns swinging.
    func breakOnPier() {
        guard sinceWave > 0.8 else { return }
        let unit = map.unit
        for part in [0.12, 0.28, 0.45, 0.62, 0.8] {
            let y = map.pierFar.y + (map.size.height - map.pierFar.y) * (1 - part)
            let point = CGPoint(x: map.pierEdge(at: y) + 9 * unit, y: y)
            let high = sea.surface(at: point).height
            guard high > 3 else { continue }
            sinceWave = 0
            let much = min(1, (high - 1.6) / 6)
            splash(at: CGPoint(x: point.x - 3 * unit, y: y), much: much, lean: 26)
            for index in lanterns.indices {
                lanterns[index].speed += 1.9 * much * exp(-abs(lanterns[index].foot.y - y) / (110 * unit))
                    * (index.isMultiple(of: 2) ? -1 : 1)
            }
            tap(.medium(0.4 + 0.6 * much))
            return
        }
    }

    static let mostDrops = 90

    private func splash(at point: CGPoint, much: Double, lean: Double = 0) {
        let size = map.depth(point.y) * map.unit
        for index in 0..<Int(7 + 11 * much) {
            let one = chance(index + frame, 11), two = chance(index + frame, 12)
            drops.append(HarbourDrop(
                place: CGPoint(x: point.x + (one - 0.5) * 20 * size, y: point.y),
                speed: CGVector(
                    dx: ((one - 0.5) * 120 + lean) * size, dy: -(70 + 150 * two) * (0.55 + 0.6 * much) * size
                ),
                size: (1.2 + 2 * two) * size, floor: point.y + (two - 0.3) * 8 * size
            ))
        }
        if drops.count > Self.mostDrops { drops.removeFirst(drops.count - Self.mostDrops) }
    }

    func rain(_ seconds: Double) {
        for index in drops.indices {
            drops[index].age += seconds
            drops[index].speed.dy += 430 * map.unit * seconds
            drops[index].place.x += drops[index].speed.dx * seconds
            drops[index].place.y += drops[index].speed.dy * seconds
        }
        drops.removeAll { $0.speed.dy > 0 && $0.place.y > $0.floor }
    }

    // MARK: The fish

    static let mostFish = 5

    /// They come to a light that rests, go round under it, and follow it.
    func swim(_ seconds: Double) {
        let unit = map.unit, light = finger.light
        let isCalling = finger.isDown && finger.held > 0.5 && map.isWater(light) && finger.isSlow
        if isCalling, shoal.count < Self.mostFish, shoal.isEmpty || chance(frame, 21) < seconds * 2.2 {
            let side = chance(frame, 22) * 2 * .pi
            let place = CGPoint(x: light.x + cos(side) * 150 * unit, y: light.y + sin(side) * 85 * unit)
            if map.isWater(place) { shoal.append(HarbourFish(place: place, phase: side)) }
        }
        for index in shoal.indices {
            if shoal[index].leap == nil { circle(index, seconds) } else { goOnLeaping(index, seconds) }
        }
        shoal.removeAll { fish in
            fish.leap == nil
                && (finger.power < 0.05 || !map.isWater(fish.place) && away(fish.place, light) > 130 * unit)
        }
        if isCalling, finger.held > 2.4, sinceLeap > 4.2, shoal.count > 2 { leap(near: light) }
    }

    private func circle(_ index: Int, _ seconds: Double) {
        var fish = shoal[index]
        fish.phase += seconds * (1.5 + Double(index) * 0.13)
        let ring = (34 + Double(index) * 9) * map.unit
        let goal = CGPoint(
            x: finger.light.x + cos(fish.phase) * ring, y: finger.light.y + sin(fish.phase) * ring * 0.55
        )
        let wayX = goal.x - fish.place.x, wayY = goal.y - fish.place.y
        let scare = finger.power < 0.25 ? -0.5 : 1
        fish.speed.dx += (wayX * 5 * scare - fish.speed.dx * 3.4) * seconds
        fish.speed.dy += (wayY * 5 * scare - fish.speed.dy * 3.4) * seconds
        let pace = hypot(fish.speed.dx, fish.speed.dy), most = 230 * map.unit
        if pace > most { fish.speed = CGVector(dx: fish.speed.dx / pace * most, dy: fish.speed.dy / pace * most) }
        fish.place.x += fish.speed.dx * seconds
        fish.place.y += fish.speed.dy * seconds
        shoal[index] = fish
    }

    private func goOnLeaping(_ index: Int, _ seconds: Double) {
        guard var leap = shoal[index].leap else { return }
        let unit = map.unit, before = leap.time
        leap.time += seconds
        shoal[index].leap = leap
        if before <= 0, leap.time > 0 {
            sea.press(at: leap.start, radius: 20 * unit, kick: -260)
            splash(at: leap.start, much: 0.15)
            tap(.light(0.9))
        }
        guard leap.time >= leap.seconds else { return }
        shoal[index].place = leap.end
        shoal[index].speed = CGVector(dx: (leap.end.x - leap.start.x) * 0.7, dy: 20)
        shoal[index].leap = nil
        sea.press(at: leap.end, radius: 30 * unit, kick: -330)
        splash(at: leap.end, much: 0.5)
        tap(.medium(0.7))
    }

    func leap(near point: CGPoint) {
        let unit = map.unit
        let ready = shoal.indices.filter { shoal[$0].leap == nil && map.isWater(shoal[$0].place) }
        for (order, index) in ready.prefix(finger.isDown ? 1 : 3).enumerated() {
            let start = shoal[index].place, late = Double(order)
            var across = (point.x - start.x) * 2
            if abs(across) < 66 * unit { across = (across < 0 ? -1 : 1) * 66 * unit }
            let edge = map.pierEdge(at: start.y) + 24 * unit
            shoal[index].leap = HarbourLeap(
                start: start,
                end: CGPoint(
                    x: min(map.size.width - 14 * unit, max(edge, start.x + across)), y: start.y + late * 7 * unit
                ),
                height: (62 + late * 12) * unit * map.depth(start.y), seconds: 0.82 + 0.06 * late, time: -0.17 * late
            )
            sinceLeap = 0
        }
    }
}
