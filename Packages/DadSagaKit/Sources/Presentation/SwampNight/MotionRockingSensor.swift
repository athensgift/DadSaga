#if os(iOS)
import CoreMotion
import Domain
import Foundation
import UIKit

/// Reads the phone's tilt with Core Motion (ADR-0133 §5). It is polled, with no handler, so no closure runs off the main
/// actor. Make one for the whole app, as Apple asks. Nothing it reads is kept.
@MainActor
public final class MotionRockingSensor: RockingSensing {
    private let manager = CMMotionManager()
    private var orientation: UIInterfaceOrientation?

    public init() {}

    public var isAvailable: Bool { manager.isDeviceMotionAvailable }

    public func start() {
        guard isAvailable, !manager.isDeviceMotionActive else { return }
        orientation = nil
        manager.deviceMotionUpdateInterval = 1 / 30
        manager.startDeviceMotionUpdates()
    }

    public func stop() {
        manager.stopDeviceMotionUpdates()
    }

    public func sample() -> RockingSample? {
        guard let motion = manager.deviceMotion, let now = Self.interfaceOrientation else { return nil }
        // The axes swap as the screen turns: the jump between them isn't a move of his.
        guard now == orientation else {
            orientation = now
            return nil
        }
        let gravity = motion.gravity
        let sideways = switch now {
        case .landscapeLeft: gravity.y
        case .landscapeRight: -gravity.y
        case .portraitUpsideDown: -gravity.x
        default: gravity.x
        }
        let moved = motion.userAcceleration
        return RockingSample(
            tilt: asin(min(1, max(-1, sideways))) * 180 / .pi,
            jolt: (moved.x * moved.x + moved.y * moved.y + moved.z * moved.z).squareRoot()
        )
    }

    private static var interfaceOrientation: UIInterfaceOrientation? {
        UIApplication.shared.connectedScenes.lazy
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }?
            .effectiveGeometry.interfaceOrientation
    }
}
#endif
