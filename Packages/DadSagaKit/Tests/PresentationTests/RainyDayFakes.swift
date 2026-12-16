import Application
import CoreGraphics
import Domain
import Foundation
@testable import Presentation

/// A script whose lines are named after what happened, and as long as the real ones.
struct StubRainyDay: GetRainyDayUseCase {
    func execute() async throws -> RainScript {
        func pool(_ name: String) -> [GameLine] {
            (1...2).map { number in
                let text = "\(name) \(number) ".padding(toLength: 48, withPad: "- ", startingAt: 0)
                return GameLine(text: LocalizedText(el: text, en: text))
            }
        }
        return RainScript(
            opening: pool("opening"),
            refusals: Dictionary(uniqueKeysWithValues: RainRefusal.allCases.map { ($0, pool($0.rawValue)) }),
            keptFeet: pool("keptFeet"),
            chose: Dictionary(uniqueKeysWithValues: BootsAnswer.allCases.map { ($0, pool($0.rawValue)) }),
            bootsOn: pool("bootsOn"), refusedHats: pool("refusedHats"), bucketOn: pool("bucketOn"),
            firstSplash: pool("firstSplash"), goatWet: pool("goatWet"), together: pool("together"),
            preferredAnother: pool("preferredAnother"), goatsTurn: pool("goatsTurn"), closing: pool("closing")
        )
    }
}

/// A dad with one finger, at the pace of a hand: he drags each piece for a second and a half, and taps the rest.
@MainActor
struct RainHandAtWork {
    static let frame = 1.0 / 30
    let sut: RainyDayViewModel
    /// First he pushes a piece onto the child, as in every dress-up game.
    var pushes = false
    private(set) var seconds = 0.0
    /// When their feet were in the first puddle.
    private(set) var firstPuddle: Double?

    init(_ sut: RainyDayViewModel, pushes: Bool = false) {
        self.sut = sut
        self.pushes = pushes
    }

    mutating func wait(_ time: Double, until isDone: () -> Bool = { false }) {
        for _ in 0..<Int((time / Self.frame).rounded()) where !isDone() {
            sut.tick(seconds: Self.frame)
            seconds += Self.frame
            if firstPuddle == nil, sut.clicks > 0 { firstPuddle = seconds }
        }
    }

    mutating func drag(from start: CGPoint, to end: CGPoint, for time: Double = 1.5) {
        let steps = Int(time / Self.frame)
        for step in 0...steps {
            let part = Double(step) / Double(steps)
            sut.touch(at: CGPoint(x: start.x + (end.x - start.x) * part, y: start.y + (end.y - start.y) * part))
            wait(Self.frame)
        }
        sut.touchEnded()
    }

    mutating func tap(_ point: CGPoint) {
        sut.touch(at: point)
        wait(0.1)
        sut.touchEnded()
    }

    /// Where `piece` is now.
    func place(of piece: RainPiece) -> CGPoint {
        if sut.day.onHisArm == piece { return sut.places.arm }
        if let hand = RainHand.allCases.first(where: { sut.day.offered[$0] == piece }) { return sut.places.hand(hand) }
        return sut.places.home(piece, sut.order(of: piece))
    }

    /// Where a place in the yard is on the picture.
    func point(of spot: LawnSpot) -> CGPoint {
        var best = CGPoint.zero, nearest = Double.infinity
        for x in stride(from: 10.0, through: 380, by: 5) {
            for y in stride(from: 186.0, through: 284, by: 4) {
                let distance = sut.places.spot(CGPoint(x: x, y: y)).distance(to: spot)
                if distance < nearest { (best, nearest) = (CGPoint(x: x, y: y), distance) }
            }
        }
        return best
    }

    /// Does the next thing there is to do, or lets a moment pass.
    mutating func move() {
        let day = sut.day
        if let piece = day.toOffer.first(where: { !day.offered.values.contains($0) }) {
            let start = place(of: piece)
            if pushes {
                pushes = false
                drag(from: start, to: sut.places.child, for: 1)
            } else {
                drag(from: start, to: sut.places.hand(day.offered[.left] == nil ? .left : .right))
            }
        } else if day.step == .puttingOn, day.bootsOn < 2 {
            drag(from: sut.places.hand(sut.handOfNextBoot), to: sut.places.feet, for: 0.8)
        } else if day.step == .bucket, !day.hasBucket {
            drag(from: place(of: .bucket), to: sut.places.child, for: 1)
        } else if day.step == .yard, let puddle = day.puddles.first(where: { $0.water > 0 }) {
            tap(point(of: puddle.place))
            wait(1)
        } else {
            wait(Self.frame)
        }
    }

    mutating func play(until isDone: () -> Bool = { false }) {
        while sut.day.step != .porch, seconds < 400, !isDone() { move() }
    }
}
