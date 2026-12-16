import Observation
import QuartzCore
import SwiftUI

/// Runs a night on the screen's clock.
@MainActor @Observable
final class Game {
    /// Goes up once a frame: the picture reads it and draws again.
    private(set) var frame = 0
    private(set) var line: String?
    private(set) var hint: String?
    private(set) var canAsk = false
    private(set) var canGoOn = false
    private(set) var isOver = false
    private(set) var nights = 0

    @ObservationIgnored private(set) var night = Night()
    @ObservationIgnored private let haptics = Haptics()
    @ObservationIgnored private var link: CADisplayLink?
    @ObservationIgnored private var lastTime: CFTimeInterval?

    func start() {
        guard link == nil else { return }
        newNight()
        let link = CADisplayLink(target: self, selector: #selector(tick))
        link.preferredFrameRateRange = CAFrameRateRange(minimum: 60, maximum: 120, preferred: 120)
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    func newNight() {
        nights += 1
        night = Night()
        night.onFeel = { [weak self] feel in self?.haptics.play(feel) }
        haptics.prepare()
        publish()
    }

    @objc private func tick(_ link: CADisplayLink) {
        defer { lastTime = link.timestamp }
        guard let lastTime else { return }
        let dt = min(link.timestamp - lastTime, 1.0 / 20)
        guard dt > 0 else { return }
        night.step(dt)
        publish()
        frame &+= 1
    }

    /// Only what has changed, or the words would be laid out again every frame.
    private func publish() {
        if line != night.line { line = night.line }
        if hint != night.hint { hint = night.hint }
        if canAsk != night.canAsk { canAsk = night.canAsk }
        if canGoOn != night.canGoOn { canGoOn = night.canGoOn }
        if isOver != (night.stage == .over) { isOver = night.stage == .over }
    }
}
