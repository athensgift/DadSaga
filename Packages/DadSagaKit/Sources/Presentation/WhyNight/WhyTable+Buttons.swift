import CoreGraphics
import Domain
import HeroArt

/// What a button does for a dad without gestures: the same as his finger would, slowly, where he can watch it.
struct WhyErrand {
    /// The finger's way, and the seconds to each place from the one before.
    let way: [(place: CGPoint, seconds: Double)]
    var leg = 0
    var passed = 0.0
}

extension WhyTable {
    /// Carries `thing` from the rug to the light.
    mutating func take(_ thing: WhyThing) {
        guard errand == nil, night.open?.answer(with: thing) != nil, night.rug.contains(thing) else { return }
        letGo()
        guard !isResting else {
            items[thing]?.goal = CGPoint(x: 318, y: WhyRoom.back)
            if let move = night.stand(thing) { stand(thing, move) }
            return
        }
        let from = middle(thing)
        errand = WhyErrand(way: [(from, 0), (CGPoint(x: 250, y: 196), 0.8), (CGPoint(x: 318, y: 226), 0.6)])
    }

    /// Does what the last thing at the light asks: turns, knocks or pushes.
    mutating func work() {
        guard errand == nil, let work = night.pending else { return }
        letGo()
        guard !isResting else { return workAtOnce(work) }
        switch work {
        case .turnHandle:
            // Once round, and a little: the handle follows a moment late.
            let steps = (0...26).map { step in
                let angle = Double(step) / 24 * 2 * .pi
                return (place: axle.moved(26 * cos(angle), 26 * sin(angle)), seconds: step == 0 ? 0 : 0.09)
            }
            errand = WhyErrand(way: steps + [(steps[steps.count - 1].place, 0.3)])
        case .knock:
            // Where it is going to stand, if it is just coming off the teddy's head.
            let top = (items[.bucket]?.goal ?? .zero).moved(0, -43)
            errand = strokes(over: top.moved(0, -30), down: top.moved(0, 14), times: work.times)
        case .pushHandle:
            errand = strokes(over: axle.moved(-6, -46), down: axle.moved(-2, -12), times: work.times)
        }
    }

    /// Under Reduce Motion the handle is turned and the bucket has been knocked on, with nothing going to and fro.
    private mutating func workAtOnce(_ work: WhyMove.Work) {
        if work != .knock { handleGoal += 2 * .pi }
        touches.append(work == .knock ? .firm : .soft)
        night.doWork(times: work.times)
    }

    /// The stick's end goes down and up again.
    private func strokes(over: CGPoint, down: CGPoint, times: Int) -> WhyErrand {
        // From the stick's end to the finger that holds it.
        func finger(_ tip: CGPoint) -> CGPoint { tip.moved(21, 22) }
        let stroke = [(place: finger(down), seconds: 0.22), (place: finger(over), seconds: 0.3)]
        return WhyErrand(way: [(middle(.stick), 0), (finger(over), 0.7)] + Array(repeating: stroke, count: times).flatMap(\.self))
    }

    mutating func runErrand(_ seconds: Double) {
        guard var errand else { return }
        errand.passed += seconds
        while errand.leg < errand.way.count, errand.passed >= errand.way[errand.leg].seconds {
            errand.passed -= errand.way[errand.leg].seconds
            hold(at: errand.way[errand.leg].place)
            errand.leg += 1
        }
        guard errand.leg < errand.way.count else {
            self.errand = nil
            return letGo()
        }
        let next = errand.way[errand.leg], last = errand.way[errand.leg - 1].place
        let part = (errand.passed / next.seconds).eased
        hold(at: CGPoint(x: last.x.native.towards(next.place.x, by: part), y: last.y.native.towards(next.place.y, by: part)))
        self.errand = errand
    }
}
