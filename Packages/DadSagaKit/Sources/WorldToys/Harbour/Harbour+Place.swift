import Foundation

extension Harbour {
    /// The screen's size, at first and whenever it changes: the evening goes on in its new shape.
    func fit(_ size: CGSize) {
        guard size.width > 10, size != map.size else { return }
        let old = map
        map = HarbourMap(size: size)
        sea.fill(size, from: map.horizon) { [map] in map.isPier($0) }
        build()
        if old.size.width > 10 {
            for index in boats.indices {
                let place = moved(boats[index].place, from: old)
                let stays = !map.isPier(place) && map.isBehindPier(place) == map.isBehindPier(boats[index].home)
                boats[index].place = stays ? place : boats[index].home
            }
            voyage.boat.place = map.course(voyage.value)
            gull.settle(on: gull.perch, at: perch(gull.perch))
        } else {
            voyage.boat.place = map.teddyStart
            gull.settle(on: .post, at: perch(.post))
        }
        finger.light = CGPoint(x: size.width * 0.6, y: size.height * 0.6)
        finger.last = finger.light
        hint = HarbourHint()
        shoal = []
        drops = []
    }

    private func moved(_ point: CGPoint, from old: HarbourMap) -> CGPoint {
        CGPoint(
            x: point.x / old.size.width * map.size.width,
            y: map.horizon + (point.y - old.horizon) / (old.size.height - old.horizon) * (map.size.height - map.horizon)
        )
    }

    private func build() {
        lanterns = map.lanterns.enumerated().map { index, spot in
            var lantern = HarbourLantern(foot: spot.foot, size: spot.size)
            if lanterns.indices.contains(index) { lantern.ember = lanterns[index].ember }
            return lantern
        }
        let before = windows
        houses = []
        windows = []
        for (index, range) in map.villages.enumerated() { buildVillage(in: range, seed: 1 + index * 3) }
        for (index, window) in before.enumerated() where index < windows.count { windows[index].ember = window.ember }
        stars = (0..<70).map { index in
            let x = chance(index, 1), y = pow(chance(index, 2), 1.25)
            return HarbourStar(
                place: CGPoint(x: x * map.size.width, y: (0.03 + y * 0.72) * map.horizon),
                size: (index % 7 == 0 ? 2.1 : 1.1 + chance(index, 3) * 0.6) * map.unit,
                rank: chance(index, 4), phase: chance(index, 5),
                ember: stars.isEmpty ? Ember() : stars[index].ember
            )
        }
        launchBoats()
    }

    private func buildVillage(in range: ClosedRange<Double>, seed: Int) {
        let unit = map.unit
        var x = range.lowerBound, index = seed
        while x < range.upperBound - 13 * unit {
            let width = (15 + Double(index * 7 % 11)) * unit, height = (9 + Double(index * 5 % 9)) * unit
            houses.append(HarbourHouse(
                x: x, width: width, height: height, isSteep: index % 3 != 0, hasChimney: index % 2 == 0
            ))
            let count = width > 20 * unit ? 2 : 1
            for part in 0..<count {
                let middle = x + width * (Double(part) + 0.5) / Double(count)
                windows.append(HarbourWindow(
                    place: CGPoint(x: middle, y: map.horizon - height * 0.5), size: 3.4 * unit
                ))
            }
            x += width + (index % 4 == 1 ? 15 : 2.5) * unit
            index += 1
        }
    }

    /// Those there are keep their place. A wide screen has one more, on the other side of the pier.
    private func launchBoats() {
        let homes = map.homes, isFirst = boats.isEmpty
        if isFirst { _ = voyage.boat.ember.wake(for: 1e9) }
        while boats.count > homes.count { boats.removeLast() }
        for index in boats.indices { boats[index].home = homes[index] }
        for index in boats.count..<homes.count {
            boats.append(HarbourBoat(
                kind: HarbourBoat.Kind.allCases[index], home: homes[index],
                facing: isFirst && index.isMultiple(of: 2) ? -1 : 1
            ))
        }
    }
}
