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

    init(locale: Locale, random: @escaping (Int) -> Int) {
        self.locale = locale
        self.random = random
    }

    /// Nothing waits to be said, and the line on screen has been read: what comes next can come.
    var isSettled: Bool { waitingPool == nil && isRead }

    /// A line waits for the one on screen to be read.
    var isWaiting: Bool { waitingPool != nil }

    private var isRead: Bool {
        guard let line else { return true }
        return lineAge >= max(Self.leastSeconds, 1 + Double(line.text.count) / Self.readPerSecond)
    }

    /// He has read the line already.
    func hasRead() { lineAge = .infinity }

    /// `seconds` passed with the line on screen.
    func pass(seconds: Double) { lineAge += seconds }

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

    /// Says it as soon as the line on screen has been there long enough to read.
    func follow(with pool: [GameLine]) {
        if isRead { say(pool) } else { waitingPool = pool }
    }

    /// Says the line that was waiting, once the one on screen has been read.
    func speakUp() {
        guard let pool = waitingPool, isRead else { return }
        waitingPool = nil
        say(pool)
    }
}
