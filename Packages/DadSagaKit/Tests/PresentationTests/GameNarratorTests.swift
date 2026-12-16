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

    @Test("Given a line that waits, when the game interrupts, then the waiting one is never said")
    func interrupts() {
        sut.say(pool("tried"))
        sut.follow(with: pool("answer"))
        sut.interrupt(with: pool("another"))
        sut.pass(seconds: 60)
        sut.speakUp()
        #expect(sut.line?.text == "another")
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

    @Test("Given a line, when another follows it, then it waits a slow read, never under four seconds")
    func readsToTheEnd() {
        for (count, seconds) in [(20, 4.0), (36, 4.0), (95, 1 + 95.0 / 12)] {
            let sut = GameNarrator(locale: Locale(identifier: "en_US")) { _ in 0 }
            sut.say(pool(String(repeating: "a", count: count)))
            sut.follow(with: pool("next"))
            sut.pass(seconds: seconds - 0.1)
            sut.speakUp()
            #expect(sut.isWaiting && sut.line?.text.count == count)
            sut.pass(seconds: 0.2)
            sut.speakUp()
            #expect(sut.line?.text == "next")
            #expect(!sut.isWaiting && !sut.isSettled, "this one has its own time")
        }
    }

    @Test("Given nothing on screen, or a line already read, when one follows, then it is said at once")
    func followsAtOnce() {
        sut.follow(with: pool("first"))
        #expect(sut.line?.text == "first")
        sut.pass(seconds: 4)
        sut.follow(with: pool("second"))
        #expect(sut.line?.text == "second")
    }

    @Test("Given a line, when he says he has read it, then the next comes at once, and only that")
    func hasRead() {
        let sut = GameNarrator(locale: Locale(identifier: "en_US")) { _ in 0 }
        sut.say(pool("first"))
        #expect(!sut.isSettled)
        sut.follow(with: pool("next"))
        sut.hasRead()
        sut.speakUp()
        #expect(sut.line?.text == "next")
        #expect(!sut.isSettled)
        sut.hasRead()
        #expect(sut.isSettled)
    }

    // MARK: The hint under the line

    /// 60 characters: six seconds.
    private let hint = String(repeating: "h", count: 60)

    @Test("Given a new hint, when the line has been read, then it has its own time after it, and the next line waits")
    func readsTheHint() {
        sut.begin(with: pool("first"))
        sut.show(hint: hint)
        sut.follow(with: pool("next"))
        sut.pass(seconds: 4)
        sut.pass(seconds: 5.9)
        sut.speakUp()
        #expect(sut.line?.text == "first" && !sut.isHintRead)
        sut.pass(seconds: 0.2)
        sut.speakUp()
        #expect(sut.line?.text == "next" && sut.isHintRead)
    }

    @Test("Given a hint he has read, when it is back in the same game, then it holds nothing; in another game it is new")
    func readsAHintOnce() {
        sut.begin(with: pool("first"))
        sut.show(hint: hint)
        sut.hasRead()
        #expect(sut.isSettled, "a tap reads both")
        sut.show(hint: nil)
        sut.show(hint: hint)
        #expect(sut.isSettled)
        sut.begin(with: pool("another"))
        sut.show(hint: hint)
        sut.pass(seconds: 4)
        #expect(sut.isLineSettled && !sut.isSettled)
    }

    @Test("Given a hint he didn't have the time for, when his own choice takes it away, then it holds nothing")
    func dropsAHint() {
        sut.begin(with: pool("first"))
        sut.show(hint: hint)
        sut.pass(seconds: 4)
        sut.show(hint: nil)
        #expect(sut.isSettled)
    }
}
