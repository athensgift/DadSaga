import Domain
import Foundation
import Observation

/// What a game says now. Its id changes with every line, so the same words twice are still news.
public struct NarratedLine: Equatable, Identifiable, Sendable {
    public let id: Int
    public let text: String
}

/// Says a game's lines, one at a time (ADR-0136 §1): one of a pool, never the same twice running while there is another,
/// and each for long enough to read. When to speak, and from which pool, is the game's.
///
/// No clock here: the game says how much time passed. Only the line is observed, so time passing redraws nothing.
@MainActor
@Observable
final class GameNarrator {
    /// A line about what just happened stays this long before the next one's.
    private static let readingSeconds = 2.5
    /// Longer than that for a long one, where words are read to the end: the pace of a film's subtitles.
    private static let readPerSecond = 17.0
    /// A voice is slower than an eye.
    private static let heardPerSecond = 12.0
    /// With nothing happening, a new line about this often.
    private static let quietSeconds = 9.0

    private(set) var line: NarratedLine?
    /// VoiceOver reads the lines to him.
    @ObservationIgnored var isHeard = false

    @ObservationIgnored private let locale: Locale
    /// Every line stays until it can be read, however long it is, and not only one that `holds`.
    @ObservationIgnored private let readsToTheEnd: Bool
    /// A number from 0 up to, not including, the one given.
    @ObservationIgnored private let random: (Int) -> Int
    @ObservationIgnored private var lineAge = 0.0
    @ObservationIgnored private var holdsLine = false
    @ObservationIgnored private var isSayingGently = false
    /// The line "gently" took the place of, where words are read to the end: it comes back.
    @ObservationIgnored private var cutText: String?
    @ObservationIgnored private var waitingPool: [GameLine]?

    init(locale: Locale, readsToTheEnd: Bool = false, random: @escaping (Int) -> Int) {
        self.locale = locale
        self.readsToTheEnd = readsToTheEnd
        self.random = random
    }

    /// A line waits for the one on screen to be read.
    var isWaiting: Bool { waitingPool != nil }

    /// The line on screen has been there long enough to read.
    var isRead: Bool {
        guard readsToTheEnd, let line else { return lineAge >= Self.readingSeconds }
        let perSecond = isHeard ? Self.heardPerSecond : Self.readPerSecond
        return lineAge >= max(Self.readingSeconds, Double(line.text.count) / perSecond)
    }

    /// `seconds` passed with the line on screen.
    func pass(seconds: Double) { lineAge += seconds }

    /// Says one of the pool's lines now. One that `holds` is read to its end before a line that follows it.
    func say(_ pool: [GameLine], holds: Bool = false) {
        let texts = pool.map { $0.text.resolved(for: locale) }
        let others = texts.filter { $0 != line?.text }
        let choices = others.isEmpty ? texts : others
        guard !choices.isEmpty else { return }
        show(choices[random(choices.count)], holds: holds)
    }

    private func show(_ text: String, holds: Bool) {
        line = NarratedLine(id: (line?.id ?? 0) + 1, text: text)
        lineAge = 0
        holdsLine = holds
        isSayingGently = false
        cutText = nil
    }

    /// Says it now, and whatever waited to be said no longer matters.
    func interrupt(with pool: [GameLine]) {
        waitingPool = nil
        say(pool)
    }

    /// Says it now, or as soon as a held line has been there long enough to read. Of several that wait, only the last is
    /// said: the words keep up with his hands.
    func follow(with pool: [GameLine]) {
        if cutText != nil || ((holdsLine || readsToTheEnd) && !isRead) {
            waitingPool = pool
        } else {
            say(pool, holds: true)
        }
    }

    /// After an abrupt move: it gives way once he is calm again.
    func sayGently(_ pool: [GameLine]) {
        let cut = isSayingGently ? cutText : readsToTheEnd && !isRead ? line?.text : nil
        say(pool)
        isSayingGently = true
        cutText = cut
    }

    /// With nothing new happening: the line "gently" cut; or the one that was waiting; or, calm again after "gently",
    /// one of `now`, what he is doing; or, after a quiet while, one of `quiet`, where `nil` adds nothing.
    func speakUp(isAbrupt: Bool, now: [GameLine], quiet: [GameLine]?) {
        if let cutText {
            // What waits behind it can't wait for a hand that never calms.
            guard isRead, !isAbrupt || isWaiting else { return }
            show(cutText, holds: true)
        } else if let pool = waitingPool {
            guard isRead else { return }
            waitingPool = nil
            say(pool, holds: true)
        } else if isSayingGently {
            guard isRead, !isAbrupt else { return }
            say(now)
        } else if let quiet, lineAge >= Self.quietSeconds {
            say(quiet)
        }
    }
}
