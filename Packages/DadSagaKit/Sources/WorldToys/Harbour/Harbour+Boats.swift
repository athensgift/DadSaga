import Foundation

extension Harbour {
    func float(_ seconds: Double) {
        for index in boats.indices {
            var boat = boats[index]
            let water = sea.surface(at: boat.place), force = force(on: index, water)
            let drag = exp(-seconds * 0.95)
            boat.speed.dx = (boat.speed.dx + force.dx * seconds) * drag
            boat.speed.dy = (boat.speed.dy + force.dy * seconds) * drag
            boat.place.x += boat.speed.dx * seconds
            boat.place.y += boat.speed.dy * seconds
            keepIn(&boat, seconds, size: map.depth(boats[index].place.y) * map.unit)
            ride(&boat, water, seconds)
            if abs(boat.speed.dx) > 7 { boat.facing.goal = boat.speed.dx > 0 ? 1 : -1 }
            boat.facing.tick(seconds, pace: 3.4)
            boats[index] = boat
        }
    }

    /// What pulls it: its home, his light, the others' room, and the waves.
    private func force(on index: Int, _ water: Sea.Surface) -> CGVector {
        let unit = map.unit, boat = boats[index], light = finger.light, size = map.depth(boat.place.y) * unit
        var force = CGVector(dx: (boat.home.x - boat.place.x) * 0.035, dy: (boat.home.y - boat.place.y) * 0.035)
        if boat.ember.isAwake, finger.power > 0.25, light.y > map.horizon - 10 {
            // Awake, it comes slowly to the light, and stops beside it.
            let wayX = light.x - boat.place.x, wayY = light.y - boat.place.y, far = max(1, hypot(wayX, wayY * 1.6))
            let pull = max(-1.4, min(1, (far - 74 * unit) / (60 * unit))) * 25 * unit * finger.power
                * exp(-far / (420 * unit))
            force.dx += wayX / far * pull
            force.dy += wayY / far * pull * 0.6
        }
        for other in boats.indices where other != index {
            let wayX = boat.place.x - boats[other].place.x, wayY = (boat.place.y - boats[other].place.y) * 1.9
            let far = max(1, hypot(wayX, wayY)), room = 64 * (size + map.depth(boats[other].place.y) * unit) / 1.7
            guard far < room else { continue }
            force.dx += wayX / far * (room - far) * 1.5
            force.dy += wayY / far * (room - far) * 0.8
        }
        if voyage.teddy != .away {
            let wayX = boat.place.x - voyage.boat.place.x, wayY = (boat.place.y - voyage.boat.place.y) * 1.5
            let far = max(1, hypot(wayX, wayY)), room = 100 * unit
            if far < room {
                force.dx += wayX / far * (room - far) * 1.6
                force.dy += wayY / far * (room - far)
            }
        }
        // The waves carry it a little way with them.
        force.dx -= water.across * 260 * unit
        force.dy -= water.down * 150 * unit
        return force
    }

    /// Back from the pier, the shore and the edges of the picture.
    private func keepIn(_ boat: inout HarbourBoat, _ seconds: Double, size: Double) {
        let isBehind = map.isBehindPier(boat.home)
        let left = isBehind ? 34 * size : map.pierEdge(at: boat.place.y) + 40 * size
        let right = isBehind ? map.pierBack(at: boat.place.y) - 36 * size : map.size.width - 26 * size
        if boat.place.x < left { boat.speed.dx += (left - boat.place.x) * 9 * seconds }
        if boat.place.x > right { boat.speed.dx -= (boat.place.x - right) * 9 * seconds }
        let top = map.horizon + 0.07 * map.deep, low = map.horizon + 0.66 * map.deep
        if boat.place.y < top { boat.speed.dy += (top - boat.place.y) * 9 * seconds }
        if boat.place.y > low { boat.speed.dy -= (boat.place.y - low) * 9 * seconds }
        // However hard the waves throw it, it stays on the water and in the picture.
        boat.place.x = min(map.size.width, max(0, boat.place.x))
        boat.place.y = min(map.size.height, max(map.horizon + 0.03 * map.deep, boat.place.y))
    }

    func ride(_ boat: inout HarbourBoat, _ water: Sea.Surface, _ seconds: Double) {
        let lull = sin(breeze * 1.1 + boat.home.x) * 0.9 + sin(breeze * 0.67 + boat.home.y) * 0.6
        let lean = sin(breeze * 0.83 + boat.home.y) * 0.025
        boat.heave.goal = water.height * 1.25 + (isCalm ? 0 : lull)
        boat.heave.tick(seconds, pace: 13, damping: 0.42)
        boat.roll.goal = max(-0.42, min(0.42, water.across * 1.25)) + (isCalm ? 0 : lean)
        boat.roll.tick(seconds, pace: 7, damping: 0.2)
        boat.roll.value = max(-0.5, min(0.5, boat.roll.value))
    }
}
