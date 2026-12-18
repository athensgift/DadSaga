import CoreGraphics
import Observation

/// A toy being played, whatever the toy: his finger, the time that passes, and whether the phone may lock by itself.
@MainActor @Observable
final class ToySession {
    /// Left alone for so many seconds, the phone may lock as usual.
    static let untouchedSeconds = 120.0

    /// Whether the phone must not lock by itself now.
    private(set) var keepsScreenOn = false
    @ObservationIgnored private var isDown = false
    @ObservationIgnored private var untouched = 0.0

    func begin() {
        untouched = 0
        keepsScreenOn = true
    }

    /// The app left the screen, or the toy is closing: the finger is let go, and nothing comes of it.
    func end(_ toy: some Toy) {
        lose(toy)
        keepsScreenOn = false
    }

    func touch(_ toy: some Toy, at point: CGPoint) {
        isDown = true
        untouched = 0
        if !keepsScreenOn { keepsScreenOn = true }
        toy.touch(at: point)
    }

    /// A quick pull counts where he let go, though no move was told there.
    func lift(_ toy: some Toy, at point: CGPoint) {
        touch(toy, at: point)
        isDown = false
        toy.lift()
    }

    func lose(_ toy: some Toy) {
        isDown = false
        toy.lose()
    }

    func tick(_ toy: some Toy, _ seconds: Double) {
        untouched = isDown ? 0 : untouched + seconds
        if keepsScreenOn, untouched >= Self.untouchedSeconds { keepsScreenOn = false }
        toy.tick(seconds)
    }
}
