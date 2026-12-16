import Observation
import QuartzCore
import SwiftUI

/// Runs a night on the screen's clock.
@MainActor @Observable
final class Game {
    /// Goes up once a frame: the picture reads it and draws again.
    private(set) var frame = 0
    private(set) var line: String?
    private(set) var isOver = false
    var tuning = Tuning() { didSet { night?.tuning = tuning } }
    var isPaused = false

    @ObservationIgnored private(set) var night: Night?
    @ObservationIgnored private let haptics = Haptics()
    @ObservationIgnored private var link: CADisplayLink?
    @ObservationIgnored private var lastTime: CFTimeInterval?
    @ObservationIgnored private var size = CGSize.zero

    /// Where the stars and the figures are: below the words, above the home bar.
    static func window(_ size: CGSize) -> CGRect {
        let top = max(150, size.height * 0.2)
        return CGRect(x: 10, y: top, width: size.width - 20, height: size.height - top - 30)
    }

    func start(in size: CGSize) {
        guard size.width > 0, size != self.size || night == nil else { return }
        self.size = size
        newNight()
        guard link == nil else { return }
        let link = CADisplayLink(target: self, selector: #selector(tick))
        link.preferredFrameRateRange = CAFrameRateRange(minimum: 60, maximum: 120, preferred: 120)
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    func newNight() {
        // Fixed only to see the same sky twice, from the simulator.
        let environment = ProcessInfo.processInfo.environment
        let fixed = environment["WHY_SEED"].flatMap(UInt64.init)
        let night = Night(size: size, window: Game.window(size), tuning: tuning, seed: fixed ?? .random(in: 1...UInt64.max))
        night.onFeel = { [weak self] feel in self?.haptics.play(feel) }
        self.night = night
        line = nil
        isOver = false
        haptics.prepare()
    }

    @objc private func tick(_ link: CADisplayLink) {
        defer { lastTime = link.timestamp }
        guard let lastTime, let night, !isPaused else { return }
        let dt = min(link.timestamp - lastTime, 1.0 / 20)
        guard dt > 0 else { return }
        night.step(dt)
        if line != night.line { line = night.line }
        // First a look at the whole sky.
        if !isOver, let over = night.overAt, night.time - over > 3.5 { isOver = true }
        frame &+= 1
    }
}
