import Application
import CoreGraphics
import Domain
import Foundation
@testable import Presentation

/// A script whose lines are named after what happened, and as long as the real ones.
struct StubPlainsMorning: GetPlainsMorningUseCase {
    func execute() async throws -> PlainsScript {
        func pool(_ name: String) -> [GameLine] {
            (1...2).map { number in
                let text = "\(name) \(number) ".padding(toLength: 55, withPad: "- ", startingAt: 0)
                return GameLine(text: LocalizedText(el: text, en: text))
            }
        }
        func pools<Key: CaseIterable & RawRepresentable & Hashable>(_: Key.Type) -> [Key: [GameLine]]
        where Key.RawValue == String {
            Dictionary(uniqueKeysWithValues: Key.allCases.map { ($0, pool($0.rawValue)) })
        }
        return PlainsScript(
            opening: pool("opening"), ways: pools(PlainsWay.self), finds: pools(PlainsFind.self),
            surprises: pools(PlainsSurprise.self), sat: pool("sat"), hand: pool("hand"), closing: pool("closing")
        )
    }
}

/// A dad with one finger: it brushes the grass, stays on the child, and is lifted for a moment at every stop.
@MainActor
struct PlainsFinger {
    static let frame = 1.0 / 30
    let sut: PlainsMorningViewModel
    let way: PlainsWay
    /// Seconds he needs to say how they set off, and to lift his finger.
    var choosing = 2.0, lifting = 0.4
    /// How far up from its feet he touches the child, in the stage's units at the front.
    var height = 45.0
    private(set) var seconds = 0.0
    private var step = PlainsMorning.Step.grass, stepSeconds = 0.0

    init(_ sut: PlainsMorningViewModel, way: PlainsWay) {
        self.sut = sut
        self.way = way
    }

    /// The child's body, as it is drawn.
    var child: CGPoint {
        let feet = sut.places.point(sut.trail.child)
        return CGPoint(x: feet.x + 4, y: feet.y - height * (1 - sut.trail.child.y * 0.5))
    }

    mutating func play(until isDone: () -> Bool = { false }) {
        let end = seconds + 400
        while sut.morning.step != .bench, seconds < end, !isDone() { moment() }
    }

    mutating func moment() {
        stepSeconds = sut.morning.step == step ? stepSeconds + Self.frame : 0
        step = sut.morning.step
        switch step {
        case .grass:
            sut.touch(at: CGPoint(x: 195 + 150 * sin(stepSeconds * 3), y: 230))
        case .choosing:
            sut.touchEnded()
            if stepSeconds >= choosing { sut.setOff(way) }
        case .walk, .goingOff: sut.touch(at: child)
        case .find, .holdingOutHand, .lift, .bench:
            if stepSeconds < lifting { sut.touchEnded() } else { sut.touch(at: child) }
        }
        sut.tick(seconds: Self.frame)
        seconds += Self.frame
    }
}
