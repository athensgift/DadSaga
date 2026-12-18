import Foundation

// The teddy comes by itself, over the water. Into his arms it goes only as he asks, and back as he asks, or of its own
// accord when he has left it alone: then he only opens his arms. What it does by itself the phone doesn't answer: only a
// touch is felt (ADR-0146 §7).

extension Harbour {
    static let leapSeconds = 0.95
    /// His arms open before it goes.
    static let openSeconds = 0.3

    func carry(_ seconds: Double) {
        voyage.sinceTeddy += seconds
        // Left alone, or with the lights gone down, the boat goes home with the teddy in it.
        let isDark = !evening.isFestive && evening.share < 0.3 && finger.idle > 5
        let isQuiet = !isCalm && !finger.isDown && (finger.idle > 40 || isDark)
        switch voyage.teddy {
        case .away: voyage.boat.facing.goal = -1
        case .sailing(let isIn): sail(isIn: isIn, seconds)
        case .moored:
            if voyage.isAskedBack {
                leapOut()
            } else if isQuiet, voyage.sinceTeddy > 1.6 {
                voyage.isOwnDoing = true
                voyage.teddy = .sailing(isIn: false)
            }
        case .leaping(let time): goOnLeapingOut(time + seconds)
        case .held:
            if voyage.isAskedBack && voyage.sinceTeddy > 0.25 {
                hopBack()
            } else if isQuiet && voyage.sinceTeddy > 2.6 {
                voyage.isOwnDoing = true
                hopBack()
            }
        case .hopping(let time): goOnHoppingBack(from: time, to: time + seconds)
        }
        voyage.boat.place = map.course(voyage.value)
        voyage.boat.facing.tick(seconds, pace: 2.6)
        ride(&voyage.boat, sea.surface(at: voyage.boat.place), seconds)
        voyage.hop.tick(seconds, pace: 15, damping: 0.35)
    }

    private func sail(isIn: Bool, _ seconds: Double) {
        let unit = map.unit, goal = isIn ? 1.0 : 0, left = goal - voyage.value
        let pace = min(0.125, abs(left) * 0.62 + 0.006) * (left < 0 ? -1 : 1)
        voyage.speed += (pace - voyage.speed) * (1 - exp(-seconds * 1.5))
        voyage.value = min(1, max(0, voyage.value + voyage.speed * seconds))
        voyage.boat.facing.goal = isIn ? -1 : 1
        let place = voyage.boat.place, size = map.depth(place.y) * unit
        if Int(time * 5) != Int((time - seconds) * 5), abs(voyage.speed) > 0.02 {
            let bow = place.x + 38 * size * voyage.boat.facing.value
            sea.press(
                at: CGPoint(x: bow, y: place.y + 3 * size), radius: 22 * unit,
                kick: -90 * min(1, abs(voyage.speed) / 0.11)
            )
        }
        guard abs(goal - voyage.value) < 0.0015 else { return }
        voyage.speed = 0
        voyage.sinceTeddy = 0
        voyage.teddy = isIn ? .moored : .away
        guard isIn else { return }
        voyage.hop.speed += 70 * unit
        voyage.boat.roll.speed += 0.7
        feel(.medium(0.7))
    }

    private func goOnLeapingOut(_ time: Double) {
        guard time >= Self.leapSeconds else {
            voyage.teddy = .leaping(time)
            return
        }
        voyage.teddy = .held
        voyage.sinceTeddy = 0
        mood.dangle.speed = 190
        mood.hugging = 0
        tap(.medium(0.9))
    }

    private func goOnHoppingBack(from before: Double, to time: Double) {
        if before < Self.openSeconds, time >= Self.openSeconds { feel(.light(0.8)) }
        guard time >= Self.openSeconds + Self.leapSeconds else {
            voyage.teddy = .hopping(time)
            return
        }
        voyage.teddy = .moored
        voyage.sinceTeddy = 0
        voyage.hop.speed -= 60 * map.unit
        voyage.boat.heave.speed -= 70
        voyage.boat.roll.speed += 1.2
        sea.press(at: voyage.boat.place, radius: 48 * map.unit, kick: -190)
        feel(.medium(0.8))
    }

    private func leapOut() {
        voyage.isAskedBack = false
        voyage.teddy = .leaping(0)
        sea.press(at: voyage.boat.place, radius: 48 * map.unit, kick: -150)
        voyage.boat.roll.speed -= 0.8
        tap(.medium(0.8))
    }

    private func hopBack() {
        voyage.isAskedBack = false
        voyage.teddy = .hopping(0)
        mood.hugging = 9
        mood.dangle.speed -= 90
        feel(.soft(0.8))
    }

    /// A haptic for what his hand began, and none for what the teddy does by itself.
    private func feel(_ felt: Tap) {
        guard !voyage.isOwnDoing else { return }
        tap(felt)
    }

    // MARK: Touched

    func touchTeddysBoat() {
        guard case .sailing = voyage.teddy else {
            toss()
            return
        }
        // On its way it only bounces; on its way out it turns round and comes in again.
        voyage.isOwnDoing = false
        voyage.teddy = .sailing(isIn: true)
        voyage.hop.speed += 130 * map.unit
        voyage.boat.roll.speed += 0.9
        tap(.medium(0.6))
    }

    func touchDad() {
        tap(.soft(0.8))
        switch voyage.teddy {
        case .held, .leaping, .hopping: toss()
        case .away, .sailing, .moored: mood.waving = 0
        }
    }

    /// The teddy was touched, in his arms or in its boat: over to the other side, at once or as soon as it has landed.
    private func toss() {
        voyage.isOwnDoing = false
        switch voyage.teddy {
        case .moored: leapOut()
        case .held: hopBack()
        case .leaping, .hopping:
            voyage.isAskedBack = true
            tap(.soft(0.6))
        case .away, .sailing: break
        }
    }
}
