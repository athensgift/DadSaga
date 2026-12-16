import CoreGraphics
import Domain
import Foundation
@testable import Presentation

/// A dad with one finger: he carries a thing to the light, turns the handle round and knocks with the stick, at a hand's
/// pace, with his finger as far off as `offset`.
@MainActor
final class WhyFinger {
    static let frame = 1.0 / 60
    let sut: WhyNightViewModel
    var offset = CGPoint(x: 6, y: -8)
    /// He reads the line and then the hint, and only then moves his hand.
    var readsFirst = false
    private(set) var seconds = 0.0
    private var readHints: Set<String> = []

    init(_ sut: WhyNightViewModel) { self.sut = sut }

    var night: WhyNight { sut.table?.night ?? .next(after: nil, from: []) { _ in 0 } }

    /// Time goes on, as the screen tells it: each frame to the toys, every other one to the words.
    func wait(_ time: Double, until isDone: () -> Bool = { false }) {
        for count in 0..<Int((time / Self.frame).rounded(.up)) where !isDone() {
            sut.frame(seconds: Self.frame)
            if count.isMultiple(of: 2) { sut.tick(seconds: 2 * Self.frame) }
            seconds += Self.frame
        }
    }

    func drag(_ from: CGPoint, _ goal: CGPoint, _ time: Double) {
        let steps = Int(time / Self.frame)
        for step in 0...steps {
            let part = Double(step) / Double(steps)
            sut.touch(at: CGPoint(x: from.x + (goal.x - from.x) * part, y: from.y + (goal.y - from.y) * part))
            wait(Self.frame)
        }
    }

    /// Picks `thing` up from the rug and lets it go at the light.
    func carry(_ thing: WhyThing, to goal: CGPoint = CGPoint(x: 305, y: 222)) {
        guard let table = sut.table else { return }
        drag(table.middle(thing).moved(offset.x, offset.y), goal, 0.8)
        sut.touchEnded()
    }

    /// What the last thing asks of his hand.
    func work() {
        guard let work = night.pending, let table = sut.table else { return }
        switch work {
        case .turnHandle:
            for step in 0...60 {
                let angle = Double(step) / 54 * 2 * Double.pi
                sut.touch(at: table.axle.moved(26 * cos(angle), 26 * sin(angle)))
                wait(Self.frame)
            }
            wait(0.4)
        case .knock: strokes(over: table.place(of: .bucket).moved(0, -43), down: 14)
        case .pushHandle: strokes(over: table.axle.moved(0, -14), down: 8)
        }
        sut.touchEnded()
    }

    /// The seconds a line is on screen at least (ADR-0138 §1).
    func reading(_ text: String) -> Double { max(4, 1 + Double(text.count) / 12) }

    private func read() {
        wait(1)
        guard readsFirst, let line = sut.line, case .playing(let scene) = sut.state else { return }
        wait(reading(line.text) - 1)
        if let hint = scene.help?.hint, readHints.insert(hint).inserted { wait(reading(hint)) }
    }

    private func strokes(over top: CGPoint, down: Double) {
        guard let table = sut.table else { return }
        // From the stick's end to the finger that holds it.
        let raised = top.moved(21, 22 - 28), low = top.moved(21, 22 + down)
        drag(table.middle(.stick), raised, 0.5)
        for _ in 0..<8 where night.pending != nil {
            drag(raised, low, 0.2)
            drag(low, raised, 0.2)
        }
    }

    /// The whole night along `way`: he moves his hand as soon as there is something to do, and reads at the words' pace.
    func play(_ way: [WhyThing]) {
        for (index, thing) in way.enumerated() {
            wait(60) { night.step == .why(index) && night.rug.compactMap(\.self).count == 2 }
            read()
            carry(thing)
            read()
            work()
        }
        wait(60) { night.step == .tale(2) }
        read()
        sut.askBack()
        wait(60) { night.step == .pillow }
    }
}
