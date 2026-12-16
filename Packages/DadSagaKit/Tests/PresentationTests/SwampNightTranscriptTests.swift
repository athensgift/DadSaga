import Foundation
@testable import Presentation
import Testing

/// Two whole nights, word for word: which line comes when, and what chance is asked for. What the games share
/// (ADR-0136) can change under the Swamp, and its nights still play the same.
extension SwampNightViewModelTests {
    @Test("Given the same dad and the same chance, when two nights are played, then each line comes as it always has")
    func transcript() async {
        var log: [String] = []
        var asked = 0
        let sut = await makeSUT { count in
            asked += 1
            let picked = (asked * 7) % count
            log.append("\(picked) of \(count)")
            return picked
        }
        var tick = 0
        var lineID = 0
        func note() {
            guard let line = sut.line, line.id != lineID else { return }
            lineID = line.id
            log.append("\(tick) \(line.text)")
        }
        func pass(_ ticks: Int, dragging step: Double? = nil) {
            for index in 0..<ticks {
                if let step { sut.touch(x: 0.3 + step * Double(index % 20), y: 0.5) }
                sut.tick(seconds: 1 / 30)
                tick += 1
                note()
            }
            if step != nil { sut.touchEnded() }
        }
        func choose(_ comfort: SwampComfort, then ticks: Int, dragging step: Double? = nil) {
            sut.choose(comfort)
            note()
            pass(ticks, dragging: step)
        }
        note()

        // The first night: everything once, a move too quick, a change of mind, and the cot by his own hand.
        pass(300)
        for comfort in [SwampComfort.feed, .nappy, .sing, .hug] { choose(comfort, then: 60) }
        choose(.rock, then: 40, dragging: 0.4)
        pass(120)
        for _ in 0..<60 where !sut.isDrowsy {
            sut.rockOnce()
            pass(60)
        }
        pass(30)
        sut.layDown()
        note()

        // The second: he only holds the baby, but for one song.
        log.append("another night")
        sut.anotherNight()
        note()
        pass(1650)
        choose(.nappy, then: 900)
        choose(.sing, then: 1500)

        #expect(log == Self.transcriptOfTwoNights, "\(log.map { "\"\($0)\"" }.joined(separator: ",\n"))")
    }

    private static let transcriptOfTwoNights = [
        "2 of 5", "0 of 2", "0 opening 1", "1 of 2", "271 holding 2", "0 of 2", "300 feed.during 1", "1 of 2",
        "360 nappy.during 2", "0 of 2", "420 song.during 1", "1 of 2", "480 hug.during 2", "0 of 2",
        "540 rocking.during 1", "1 of 2", "543 gently 2", "0 of 2", "618 rocking.during 1", "1 of 2",
        "895 rocking.answer 2", "0 of 2", "1166 awake 1", "0 of 1", "1437 awake 2", "0 of 2", "1646 drowsy 1", "1 of 2",
        "1690 foundEndings 2", "another night", "0 of 4", "1 of 2", "1690 opening 2", "0 of 2", "1961 holding 1",
        "0 of 1", "2232 holding 2", "0 of 1", "2503 holding 1", "0 of 1", "2774 holding 2", "0 of 1", "3045 holding 1",
        "0 of 1", "3316 holding 2", "0 of 2", "3340 nappy.during 1", "1 of 2", "4090 nappy.tried 2", "0 of 2",
        "4165 awake 1", "1 of 2", "4240 song.during 2", "0 of 2", "4691 drowsy 1", "1 of 2", "4992 unfoundEndings 2"
    ]
}

private extension SwampNightViewModel {
    var isDrowsy: Bool {
        if case .playing(let scene) = state { scene.layDown != nil } else { false }
    }
}
