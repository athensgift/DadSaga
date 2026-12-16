import Domain
import Foundation
import Observation

/// What a game says now. Its id changes with every line, so the same words twice are still news.
public struct NarratedLine: Equatable, Identifiable, Sendable {
    public let id: Int
    public let text: String
}

/// Says a game's lines, one at a time (ADR-0136 §1): one of a pool, never the same twice running while there is another,
/// and each for long enough to read (ADR-0138 §1). When to speak, and from which pool, is the game's.
///
/// The hint under the line is words to read too (ADR-0139 §2): the first time in a game, what would take it away waits for
/// it, after the line.
///
/// No clock here: the game says how much time passed. Only the line is observed, so time passing redraws nothing.
@MainActor
@Observable
final class GameNarrator {
    /// A line's time is counted slowly (ADR-0138 §1): never less than this,
    private static let leastSeconds = 4.0
    /// and for a long one, a second to find it and then so many characters in each.
    private static let readPerSecond = 12.0

    private(set) var line: NarratedLine?

    @ObservationIgnored private let locale: Locale
    /// A number from 0 up to, not including, the one given.
    @ObservationIgnored private let random: (Int) -> Int
    @ObservationIgnored private var lineAge = 0.0
    @ObservationIgnored private var waitingPool: [GameLine]?
    @ObservationIgnored private var hint: String?
    @ObservationIgnored private var hintAge = 0.0
    /// The hints he has had the time to read in this game.
    @ObservationIgnored private var readHints: Set<String> = []

    init(locale: Locale, random: @escaping (Int) -> Int) {
        self.locale = locale
        self.random = random
    }

    /// Nothing waits to be said, and all on screen has been read: what comes next can come.
    var isSettled: Bool { isLineSettled && isHintRead }

    /// The same for the line alone, for what leaves the hint where it is.
    var isLineSettled: Bool { waitingPool == nil && isLineRead }

    var isHintRead: Bool { hint.map(readHints.contains) ?? true }

    /// A line waits for the one on screen to be read.
    var isWaiting: Bool { waitingPool != nil }

    private var isLineRead: Bool {
        guard let line else { return true }
        return lineAge >= Self.seconds(toRead: line.text)
    }

    private static func seconds(toRead text: String) -> Double {
        max(leastSeconds, 1 + Double(text.count) / readPerSecond)
    }

    /// He has read what is on screen already.
    func hasRead() {
        lineAge = .infinity
        if let hint { readHints.insert(hint) }
    }

    /// `seconds` passed with the words on screen. He reads the line, and then the hint.
    func pass(seconds: Double) {
        if isLineRead, let hint {
            hintAge += seconds
            if hintAge >= Self.seconds(toRead: hint) { readHints.insert(hint) }
        }
        lineAge += seconds
    }

    /// The hint that stands under the line now, or `nil`.
    func show(hint: String?) {
        guard hint != self.hint else { return }
        self.hint = hint
        hintAge = 0
    }

    /// A new game: its first line, and every hint is new again.
    func begin(with pool: [GameLine]) {
        readHints = []
        hintAge = 0
        interrupt(with: pool)
    }

    /// Says one of the pool's lines now.
    func say(_ pool: [GameLine]) {
        let texts = pool.map { $0.text.resolved(for: locale) }
        let others = texts.filter { $0 != line?.text }
        let choices = others.isEmpty ? texts : others
        guard !choices.isEmpty else { return }
        line = NarratedLine(id: (line?.id ?? 0) + 1, text: choices[random(choices.count)])
        lineAge = 0
    }

    /// Says it now, and whatever waited to be said no longer matters.
    func interrupt(with pool: [GameLine]) {
        waitingPool = nil
        say(pool)
    }

    /// Says it as soon as the words on screen have been there long enough to read.
    func follow(with pool: [GameLine]) {
        waitingPool = pool
        speakUp()
    }

    /// Says the line that was waiting, once the words on screen have been read.
    func speakUp() {
        guard let pool = waitingPool, isLineRead, isHintRead else { return }
        waitingPool = nil
        say(pool)
    }
}
