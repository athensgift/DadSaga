import Foundation

// What the picture is told, and the small light that shows him the water.

extension Harbour {
    // MARK: Left alone

    /// A small light is drawn over the water towards something that sleeps, as a finger would draw it, and goes out; then
    /// another, somewhere else. It never stays where it was.
    func call(_ seconds: Double) {
        guard finger.idle > 3, !finger.isDown else {
            hint.power *= exp(-seconds * 9)
            hint.turn = 0
            return
        }
        let before = hint.turn, every = 4.4, long = 2.5
        hint.turn += seconds
        if before == 0 || Int(before / every) != Int(hint.turn / every) { aimHint() }
        let part = min(1, hint.turn.truncatingRemainder(dividingBy: every) / long), eased = part * part * (3 - 2 * part)
        hint.place = CGPoint(
            x: hint.start.x + (hint.end.x - hint.start.x) * eased, y: hint.start.y + (hint.end.y - hint.start.y) * eased
        )
        let rise = sin(part * .pi)
        hint.power = rise * rise
        if isCalm {
            // It comes and goes where it is, and leaves the water alone.
            hint.place = hint.end
        } else if part < 1 {
            sea.press(at: hint.place, radius: 18 * map.unit, kick: -240 * rise * seconds)
        }
    }

    private func aimHint() {
        let unit = map.unit
        let sleeping = boats.filter { !$0.ember.isAwake }
            .map { CGPoint(x: $0.place.x, y: $0.place.y + 26 * map.depth($0.place.y) * unit) }
        let goal = sleeping.isEmpty ? CGPoint(x: map.size.width * 0.72, y: map.horizon + map.deep * 0.66)
            : sleeping[hint.count % sleeping.count]
        hint.count += 1
        let isPierLeft = map.isPier(CGPoint(x: goal.x - 70 * unit, y: goal.y + 30 * unit))
        let side = goal.x > map.size.width * 0.6 || isPierLeft ? 1.0 : -1
        let start = CGPoint(x: goal.x + side * 70 * unit, y: goal.y + 34 * unit)
        let isInPicture = map.isWater(start) && start.x < map.size.width
        hint.start = isInPicture ? start : CGPoint(x: goal.x - side * 50 * unit, y: goal.y + 40 * unit)
        hint.end = goal
        hint.power = 0
    }

    // MARK: The gull's places

    func perch(_ perch: Gull.Perch) -> Gull.Spot {
        let unit = map.unit, post = Gull.Spot(place: map.post, size: 1)
        switch perch {
        case .post: return post
        case .dad: return Gull.Spot(place: CGPoint(x: map.dadFeet.x + 5 * unit, y: map.dadFeet.y - 121 * unit), size: 0.8)
        case .lantern:
            guard let lantern = lanterns.first(where: { $0.size < 0.8 }) else { return post }
            return Gull.Spot(place: map.poleTop(lantern), size: 0.56)
        case .boat:
            guard boats.count > 2 else { return post }
            let boat = boats[2], size = map.depth(boat.place.y)
            return Gull.Spot(place: map.point(on: boat, CGPoint(x: -12, y: -35)), size: size * 0.66)
        }
    }

    // MARK: For the sea's shader

    var seaLook: SeaLook {
        var look = SeaLook()
        look.size = [Float(map.size.width), Float(map.size.height)]
        look.horizon = Float(map.horizon)
        look.time = Float(breeze)
        look.night = Float(evening.night)
        look.unit = Float(map.unit)
        look.cell = Float(sea.cell)
        let light = finger.light, onWater = map.isWater(light) || light.y < map.horizon ? 1 : 0.35
        let power = finger.power * onWater * (1 + 0.05 * sin(breeze * 2.1))
        look.finger = [Float(light.x), Float(light.y), Float(power), 0]
        look.hint = [Float(hint.place.x), Float(hint.place.y), Float(hint.power * 0.62), 0]
        look.beam = [Float(map.lamp.x), Float(map.lamp.y), Float(evening.lamp), 0]
        look.turn = Float(evening.turn)
        return look
    }

    static let mostLights = 60

    var lights: [SeaLight] {
        let unit = map.unit
        var all: [SeaLight] = []
        for (index, lantern) in lanterns.enumerated() where lantern.ember.level > 0 {
            let flicker = 1 + 0.05 * sin(breeze * 2.3 + Double(index) * 2)
            all.append(SeaLight(
                map.lampPlace(lantern), foot: lantern.foot.y + 2, reach: 78 * lantern.size * unit,
                level: lantern.ember.level * flicker
            ))
        }
        for boat in boats where boat.ember.level > 0 {
            let size = map.depth(boat.place.y) * unit
            all.append(SeaLight(
                map.lampPlace(boat), foot: boat.place.y + 5 * size, reach: 62 * size, level: boat.ember.level * 0.95
            ))
        }
        if voyage.teddy != .away {
            let place = voyage.boat.place, size = map.depth(place.y) * unit
            all.append(SeaLight(
                map.lampPlace(voyage.boat, isTeddys: true), foot: place.y + 9 * size, reach: 80 * size,
                level: min(1, max(0, (map.teddyStart.x - 4 * unit - place.x) / (34 * unit)))
            ))
        }
        for window in windows where window.ember.level > 0 {
            all.append(SeaLight(
                window.place, foot: map.horizon + 1, reach: 27 * unit, color: [1, 0.68, 0.32],
                level: window.ember.level * 0.8
            ))
        }
        all.append(SeaLight(
            map.lamp, foot: map.horizon + 2, reach: 50 * unit, color: [1, 0.87, 0.58], level: 0.16 + evening.lamp * 0.8
        ))
        return Array(all.prefix(Self.mostLights))
    }
}
