import Foundation
import Testing
@testable import Domain

/// Stories whose lines say where they stand: no words are needed to test the rules.
enum WhyStories {
    static func line(_ name: String) -> GameLine { GameLine(text: LocalizedText(el: name, en: name)) }

    static func answer(_ thing: WhyThing, _ move: WhyMove, _ next: WhyStep? = nil) -> WhyAnswer {
        WhyAnswer(thing: thing, move: move, tale: line("\(move) tale"), next: next)
    }

    static func step(_ first: WhyAnswer, _ second: WhyAnswer) -> WhyStep {
        WhyStep(question: line("why \(first.move) or \(second.move)"), answers: [first, second])
    }

    static func ending(_ name: String) -> WhyEnding {
        WhyEnding(explanation: line("\(name) theirs"), fact: line("\(name) fact"), factSource: URL(filePath: "/"))
    }

    static func story(_ id: String = "night") -> WhyStory {
        WhyStory(
            id: id,
            start: step(
                answer(.bucket, .stand, step(
                    answer(.teddy, .lieDown, step(answer(.musicBox, .play), answer(.stick, .knock))),
                    answer(.musicBox, .windUp, step(answer(.teddy, .holdHandle), answer(.stick, .turnFromAfar)))
                )),
                answer(.teddy, .stand, step(
                    answer(.bucket, .hat, step(answer(.musicBox, .play), answer(.stick, .knock))),
                    answer(.musicBox, .dance, step(answer(.bucket, .cover), answer(.stick, .turnFromAfar)))
                ))
            ),
            endings: [.bucket: ending("bucket"), .teddy: ending("teddy")]
        )
    }

    static let ways = story().ways.map { $0.map(\.thing) }
}

@Suite("WhyNight")
struct WhyNightTests {
    private static func night(isSwapped: Bool = false) -> WhyNight { WhyNight(story: WhyStories.story(), isSwapped: isSwapped) }

    /// Reads every line to its end, for long enough that nothing is left to come by itself.
    private static func read(_ night: inout WhyNight) -> [WhyNight.Event] {
        var events: [WhyNight.Event] = []
        for _ in 0..<40 {
            night.advance(seconds: 1)
            if let event = night.goOn() { events.append(event) }
        }
        return events
    }

    @Test("Given any of the eight ways, when he answers each why and asks, then the night ends",
          arguments: WhyStories.ways)
    func everyWayEnds(way: [WhyThing]) {
        var night = Self.night()
        var events = [night.opening]
        for thing in way {
            #expect(night.rug.compactMap(\.self).count == 2)
            #expect(night.stand(thing) != nil)
            night.doWork(times: 4)
            events += Self.read(&night)
        }
        #expect(night.way.map(\.thing) == way && night.step == .tale(2) && night.told == 3)
        #expect(night.rug == [nil, nil] && night.open == nil)
        events += [night.askBack()].compactMap(\.self) + Self.read(&night)
        #expect(events.count == 9)
        #expect(events.last == .leanedBack && night.step == .pillow)
        #expect(events.contains(.owlSpoke(WhyStories.ending(way[0].rawValue))))
    }

    @Test("Given no finger at all, when an hour passes and every word is read, then the first why still waits")
    func untouched() {
        var night = Self.night()
        for _ in 0..<3600 {
            night.advance(seconds: 1)
            #expect(night.goOn() == nil)
        }
        #expect(night.step == .why(0) && night.way.isEmpty)
    }

    @Test("Given a handle he hasn't turned, when the words are read, then the tale waits for his hand, however long")
    func halfDone() {
        var night = Self.night()
        _ = night.stand(.bucket)
        _ = Self.read(&night)
        #expect(night.stand(.musicBox) == .windUp)
        night.doWork(times: 3)
        for _ in 0..<90 { #expect(Self.read(&night).isEmpty) }
        #expect(night.pending == .turnHandle && night.step == .why(1))
        night.doWork()
        #expect(night.pending == nil)
        #expect(Self.read(&night).first == .told(night.way[1]))
    }

    @Test("Given the second or the third why, when an hour passes and nothing is at the light, then it still waits",
          arguments: [1, 2])
    func laterWhysWait(index: Int) {
        var night = Self.night()
        for thing in [WhyThing.bucket, .teddy].prefix(index) {
            _ = night.stand(thing)
            _ = Self.read(&night)
        }
        for _ in 0..<90 { #expect(Self.read(&night).isEmpty) }
        #expect(night.step == .why(index) && night.way.count == index)
    }

    @Test("Given no more ideas, when an hour passes, then the child waits to be asked")
    func waitsToBeAsked() {
        var night = Self.night()
        for thing in [WhyThing.teddy, .bucket, .stick] {
            _ = night.stand(thing)
            night.doWork(times: 2)
            _ = Self.read(&night)
        }
        for _ in 0..<90 { #expect(Self.read(&night).isEmpty) }
        #expect(night.step == .tale(2) && night.canAskBack)
    }

    @Test("Given the first why, when he asks back, then nothing happens; from the second on it ends the night",
          arguments: [WhyThing.bucket, .teddy])
    func askedAtOnce(first: WhyThing) {
        var night = Self.night()
        #expect(!night.canAskBack && night.askBack() == nil)
        _ = night.stand(first)
        night.advance(seconds: 1)
        #expect(night.goOn() == .told(night.way[0]))
        #expect(night.askBack() == nil)
        #expect(night.goOn() != nil)
        #expect(night.step == .why(1) && night.canAskBack)
        #expect(night.askBack() == .explained(WhyStories.ending(first.rawValue)))
        #expect(night.rug == [nil, nil] && night.told == 1)
        #expect(night.stand(.musicBox) == nil)
        #expect(Self.read(&night).count == 2 && night.step == .pillow)
    }

    @Test("Given a child at its explanation, when he reads fast, then the owl waits for it to finish")
    func explanationIsSeen() {
        var night = Self.night()
        _ = night.stand(.bucket)
        _ = Self.read(&night)
        _ = night.askBack()
        night.advance(seconds: WhyNight.Pace.explaining - 0.5)
        #expect(night.goOn() == nil && night.explanation < 1)
        night.advance(seconds: 0.6)
        #expect(night.goOn() == .owlSpoke(WhyStories.ending("bucket")))
    }

    @Test("Given a thumb that puts a thing at the light over and over, when it isn't on the rug, then it counts once")
    func hammered() {
        var night = Self.night()
        let moves = (0..<50).compactMap { _ in night.stand(.bucket) }
        #expect(moves == [.stand])
        #expect(night.stand(.stick) == nil && night.stand(.musicBox) == nil)
        for _ in 0..<50 { night.doWork(times: 9) }
        #expect(night.way.count == 1)
    }

    @Test("Given a hand that runs ahead of the words, when he reads them, then every why and tale still comes, in order")
    func handRunsAhead() {
        var night = Self.night()
        _ = night.stand(.bucket)
        #expect(night.stand(.teddy) == .lieDown)
        let second = night.way[0].next, third = night.way[1].next
        #expect(Self.read(&night) == [
            .told(night.way[0]), second.map { .asked($0) }, .told(night.way[1]), third.map { .asked($0) }
        ].compactMap(\.self))
        // What was left of the second why stays, with the stick beside it.
        #expect(night.step == .why(2) && Set(night.rug) == [.musicBox, .stick])
    }

    @Test("Given a hand at its third answer before the second tale, when he reads, then no word is skipped and nothing rolls out")
    func handRunsToTheEnd() {
        var night = Self.night()
        _ = night.stand(.bucket)
        _ = Self.read(&night)
        _ = night.stand(.teddy)
        #expect(night.stand(.musicBox) == .play)
        night.doWork(times: 4)
        #expect(Self.read(&night) == [
            .told(night.way[1]), night.way[1].next.map { .asked($0) }, .told(night.way[2])
        ].compactMap(\.self))
        #expect(night.step == .tale(2) && night.rug == [nil, nil])
    }

    @Test("Given an answer whose tale he hasn't read, when he would ask the child, then the tale comes first",
          arguments: [1, 2])
    func asksAfterTheTale(index: Int) {
        var night = Self.night()
        for thing in [WhyThing.bucket, .teddy].prefix(index) {
            _ = night.stand(thing)
            _ = Self.read(&night)
        }
        #expect(night.step == .why(index) && night.canAskBack)
        _ = night.stand(index == 1 ? .teddy : .stick)
        #expect(!night.canAskBack && night.askBack() == nil)
        night.doWork(times: 4)
        #expect(!night.canAskBack)
        night.advance(seconds: 2)
        #expect(night.goOn() == .told(night.way[index]))
        #expect(night.canAskBack && night.told == index + 1)
    }

    @Test("Given a thing that rolls out, when he looks at the rug, then the one he left hasn't moved")
    func rugPlaces() {
        for isSwapped in [false, true] {
            var night = Self.night(isSwapped: isSwapped)
            let place = night.rug.firstIndex(of: .teddy)
            _ = night.stand(.bucket)
            _ = Self.read(&night)
            #expect(night.rug.firstIndex(of: .teddy) == place && night.rug.contains(.musicBox))
        }
    }

    @Test("Given more stories, when a new night starts, then it isn't last night's; with one it is the same")
    func stories() {
        let stories = ["a", "b", "c"].map { WhyStories.story($0) }
        for draw in 0..<6 {
            let last = WhyNight.next(after: nil, from: stories) { draw % $0 }
            for next in 0..<6 {
                #expect(WhyNight.next(after: last, from: stories) { next % $0 }.story != last.story)
            }
            #expect(WhyNight.next(after: last, from: [last.story]) { draw % $0 }.story == last.story)
        }
    }
}

@Suite("WhyScript")
struct WhyScriptTests {
    private static let script = WhyScript(stories: [WhyStories.story()], pillow: [WhyStories.line("pillow")])

    @Test("Given a story, when reading its pools, then it is 25 lines with names of their own, and the pillow")
    func pools() {
        #expect(Self.script.pools.count == 26)
        #expect(Set(Self.script.pools.map(\.name)).count == 26)
        let knock = Self.script.pools.first { $0.name == "night.bucket.teddy.stick.tale" }
        #expect(knock?.lines == [WhyStories.line("knock tale")])
    }

    @Test("Given everything that can happen, when it happens, then it has its own words")
    func linesForEvents() {
        let step = WhyStories.story().start, ending = WhyStories.ending("teddy")
        #expect(Self.script.lines(for: .asked(step)) == [step.question])
        #expect(Self.script.lines(for: .told(step.answers[1])) == [step.answers[1].tale])
        #expect(Self.script.lines(for: .explained(ending)) == [ending.explanation])
        #expect(Self.script.lines(for: .owlSpoke(ending)) == [ending.fact])
        #expect(Self.script.lines(for: .leanedBack) == Self.script.pillow)
    }

    @Test("Given every movement, when reading what it needs, then it isn't the thing itself", arguments: WhyMove.allCases)
    func moves(move: WhyMove) {
        #expect(!move.things.isEmpty)
        #expect(move.needs.map { !move.things.contains($0) } ?? true)
    }
}
