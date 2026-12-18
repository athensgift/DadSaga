#if os(iOS)
import CoreMotion
import UIKit
#endif

/// How the phone is tipped from side to side, read once a frame. Nothing is kept.
@MainActor
final class Tilt {
    #if os(iOS)
    /// Core Motion wants one for the whole app.
    private static let sensor = CMMotionManager()
    #endif
    private var rest: Double?
    private var last = 0.0
    /// -1 to 1: how far from where he has been holding it.
    private(set) var lean = 0.0
    /// How surely it is being rocked, 0 to 1.
    private(set) var moving = 0.0
    /// How abruptly, 0 to 1.
    private(set) var rough = 0.0

    func read(_ step: Double) {
        #if os(iOS)
        let sensor = Self.sensor
        guard sensor.isDeviceMotionAvailable else { return }
        if !sensor.isDeviceMotionActive {
            sensor.deviceMotionUpdateInterval = 1 / 60
            sensor.startDeviceMotionUpdates()
            rest = nil
        }
        guard let motion = sensor.deviceMotion else { return }
        let push = motion.userAcceleration, jolt = (push.x * push.x + push.y * push.y + push.z * push.z).squareRoot()
        feel(side: side(of: motion.gravity), jolt: jolt, step)
        #endif
    }

    /// `side`: how far it is tipped, -1 to 1. `jolt`: how strongly it is pushed, in g.
    func feel(side: Double, jolt: Double, _ step: Double) {
        let resting = rest ?? side
        // Where he holds it becomes the middle again, slowly.
        rest = resting + (side - resting) * min(1, step / 4)
        if rest == resting { last = side }
        let speed = abs(side - last) / max(step, 0.004)
        last = side
        lean = min(1, max(-1, (side - resting) / 0.2))
        let wish = min(1, max(0, (speed - 0.06) / 0.15))
        moving += (wish - moving) * min(1, step * (wish > moving ? 6 : 0.7))
        let much = min(1, max(0, (jolt - 0.55) / 0.5))
        rough += (much - rough) * min(1, step * (much > rough ? 12 : 2))
    }

    func stop() {
        #if os(iOS)
        Self.sensor.stopDeviceMotionUpdates()
        #endif
        (rest, lean, moving, rough) = (nil, 0, 0, 0)
    }

    #if os(iOS)
    private func side(of gravity: CMAcceleration) -> Double {
        let scene = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first
        return switch scene?.effectiveGeometry.interfaceOrientation {
        case .landscapeLeft: gravity.y
        case .landscapeRight: -gravity.y
        case .portraitUpsideDown: -gravity.x
        default: gravity.x
        }
    }
    #endif
}
