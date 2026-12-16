import Domain
import Foundation
@testable import Presentation
import Testing

@MainActor
@Suite("What a game says")
struct GameNarratorTests {
    /// Says each pool's first line that isn't on screen.
    private let sut = GameNarrator(locale: Locale(identifier: "en_US")) { _ in 0 }

    private func pool(_ names: String...) -> [GameLine] {
        names.map { GameLine(text: LocalizedText(el: "\($0) (el)", en: $0)) }
    }

    private func speakUp(isAbrupt: Bool = false, quiet: [GameLine]? = nil) {
        sut.speakUp(isAbrupt: isAbrupt, now: pool("now"), quiet: quiet)
    }

    @Test("Given a held line, when another follows it, then it waits until the first has been read")
    func follows() {
        sut.say(pool("tried"), holds: true)
        sut.pass(seconds: 2.4)
        sut.follow(with: pool("answer"))
        speakUp()
        #expect(sut.line?.text == "tried")

        sut.pass(seconds: 0.2)
        speakUp()
        #expect(sut.line?.text == "answer")
    }

    @Test("Given a line that isn't held, or one long read, when another follows it, then it is said at once")
    func followsAtOnce() {
        sut.say(pool("opening"))
        sut.follow(with: pool("first"))
        #expect(sut.line?.text == "first")
        sut.pass(seconds: 2.5)
        sut.follow(with: pool("second"))
        #expect(sut.line?.text == "second")
    }

    @Test("Given a line that waits, when the game interrupts, then the waiting one is never said")
    func interrupts() {
        sut.say(pool("tried"), holds: true)
        sut.follow(with: pool("answer"))
        sut.interrupt(with: pool("another"))
        sut.pass(seconds: 60)
        speakUp()
        #expect(sut.line?.text == "another")
    }

    @Test("Given \"gently\", when he goes on abruptly, then it stays, and gives way only once he is calm")
    func gently() {
        sut.sayGently(pool("gently"))
        sut.pass(seconds: 2)
        speakUp()
        #expect(sut.line?.text == "gently")
        sut.pass(seconds: 2)
        speakUp(isAbrupt: true)
        #expect(sut.line?.text == "gently")
        speakUp()
        #expect(sut.line?.text == "now")
    }

    @Test("Given a quiet while, when there is something to add, then a new line comes, and with nothing to add none does")
    func quiet() {
        sut.say(pool("opening"))
        sut.pass(seconds: 8.9)
        speakUp(quiet: pool("quiet"))
        #expect(sut.line?.text == "opening")
        sut.pass(seconds: 0.2)
        speakUp(quiet: nil)
        #expect(sut.line?.text == "opening")
        speakUp(quiet: pool("quiet"))
        #expect(sut.line?.text == "quiet")
    }

    @Test("Given a pool said again, when it has another line, then that comes, and when it hasn't, the same is still news")
    func sameWords() {
        sut.say(pool("one", "two"))
        sut.say(pool("one", "two"))
        #expect(sut.line?.text == "two")
        let before = sut.line
        sut.say(pool("two"))
        #expect(sut.line?.text == "two")
        #expect(sut.line != before)
    }

    @Test("Given words read to the end, when gently cuts one while another waits, then the same one comes back, then the other")
    func cutLineReturns() {
        let sut = GameNarrator(locale: Locale(identifier: "en_US"), readsToTheEnd: true) { $0 - 1 }
        func passes() {
            sut.pass(seconds: 2.6)
            sut.speakUp(isAbrupt: false, now: [], quiet: nil)
        }
        sut.interrupt(with: pool("cut sibling", "cut"))
        sut.pass(seconds: 1)
        sut.follow(with: pool("waits"))
        sut.sayGently(pool("gently"))
        #expect(sut.line?.text == "gently")
        passes()
        #expect(sut.line?.text == "cut")
        passes()
        #expect(sut.line?.text == "waits")
    }

    @Test("Given gently that was read, when a line follows before the cut one came back, then the cut one still comes first")
    func cutLineBeforeTheNext() {
        let sut = GameNarrator(locale: Locale(identifier: "en_US"), readsToTheEnd: true) { _ in 0 }
        sut.interrupt(with: pool("cut"))
        sut.sayGently(pool("gently"))
        sut.pass(seconds: 2.6)
        sut.follow(with: pool("next"))
        for expected in ["cut", "next"] {
            sut.speakUp(isAbrupt: true, now: [], quiet: nil)
            #expect(sut.line?.text == expected)
            sut.pass(seconds: 2.6)
        }
    }

    @Test("Given words read to the end, when a voice reads them, then a line has longer than it has for the eye")
    func heard() {
        let sut = GameNarrator(locale: Locale(identifier: "en_US"), readsToTheEnd: true) { _ in 0 }
        sut.say(pool(String(repeating: "a", count: 60)))
        sut.pass(seconds: 4)
        #expect(sut.isRead)
        sut.isHeard = true
        #expect(!sut.isRead)
        sut.pass(seconds: 1)
        #expect(sut.isRead)
    }

    @Test("Given an empty pool, when it is said, then the line stays and chance isn't asked")
    func empty() {
        var asked: [Int] = []
        let sut = GameNarrator(locale: Locale(identifier: "el_GR")) { count in
            asked.append(count)
            return count - 1
        }
        sut.say(pool("one", "two"))
        sut.say([])
        #expect(sut.line?.text == "two (el)")
        #expect(asked == [2])
    }
}
