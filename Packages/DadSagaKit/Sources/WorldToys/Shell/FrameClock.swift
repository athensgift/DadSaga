#if os(iOS)
import QuartzCore

/// Feeds a toy once for every frame the screen draws.
@MainActor
final class FrameClock {
    private var link: CADisplayLink?
    private var last: CFTimeInterval?
    private var tick: (Double) -> Void = { _ in }

    func start(_ tick: @escaping (Double) -> Void) {
        stop()
        self.tick = tick
        let link = CADisplayLink(target: self, selector: #selector(frame))
        link.preferredFrameRateRange = CAFrameRateRange(minimum: 60, maximum: 120, preferred: 120)
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    func stop() {
        link?.invalidate()
        link = nil
        last = nil
        tick = { _ in }
    }

    @objc private func frame(_ link: CADisplayLink) {
        if let last { tick(link.targetTimestamp - last) }
        last = link.targetTimestamp
    }
}
#endif
