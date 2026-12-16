import Testing
@testable import Domain

/// What changes from one morning to the next.
@Suite("PlainsMorning, from one to the next")
struct PlainsMorningChanceTests {
    @Test("Given any chance, when one morning follows another, then its pair, its surprise and its route are others")
    func neverTheSame() {
        let chances: [(Int) -> Int] = [{ _ in 0 }, { $0 - 1 }, { $0 / 2 }] + (1...50).map { seed in
            // The same draws every run, so a failure can be seen again.
            { (seed * 7919 + $0 * 104_729) % 1009 % $0 }
        }
        for random in chances {
            var last: PlainsMorning?
            for _ in 0..<6 {
                let morning = PlainsMorning.next(after: last, random: random)
                #expect(Set(morning.finds).count == 2 && morning.finds.count == 2)
                if let last {
                    #expect(Set(morning.finds) != Set(last.finds))
                    #expect(morning.surprise != last.surprise && morning.route != last.route)
                }
                last = morning
            }
        }
    }

    @Test("Given every draw, when choosing a first morning, then each pair can come in both orders")
    func everyPair() {
        var drawn: Set<[PlainsFind]> = []
        for pair in 0..<6 {
            var asked = 0
            drawn.insert(PlainsMorning.next(after: nil) { _ in
                defer { asked += 1 }
                return asked == 0 ? pair : 0
            }.finds)
        }
        #expect(drawn.count == 6)
    }

    @Test("Given any route, when looking at the lawn, then only the second walk heads the bench's way, and stops short",
          arguments: PlainsRoute.allCases)
    func routes(route: PlainsRoute) {
        #expect(route.secondStop.distance(to: PlainsRoute.bench) < route.firstStop.distance(to: PlainsRoute.bench) - 0.1)
        // A whole reach short, so that no finger left there could bring the child to it.
        #expect(route.secondStop.distance(to: PlainsRoute.bench) > PlainsMorning.Reach.slipping)
        // The others point well aside from it.
        for (from, next) in [(route.start, route.turn), (route.turn, route.firstStop), (route.secondStop, route.aside)] {
            let way = (x: next.x - from.x, y: next.y - from.y)
            let bench = (x: PlainsRoute.bench.x - from.x, y: PlainsRoute.bench.y - from.y)
            let lengths = from.distance(to: next) * from.distance(to: PlainsRoute.bench)
            #expect((way.x * bench.x + way.y * bench.y) / lengths < 0.75, "from \(from) to \(next)")
        }
        for spot in [route.start, route.turn, route.firstStop, route.secondStop, route.aside] {
            #expect((0.1...0.9).contains(spot.x) && (0...PlainsRoute.bench.y).contains(spot.y))
        }
    }
}
