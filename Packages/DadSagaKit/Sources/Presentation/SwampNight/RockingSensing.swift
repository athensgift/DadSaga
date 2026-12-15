import Domain

/// The phone's own movement while the dad rocks the baby (ADR-0133 §5). The view model holds this protocol, so it needs
/// no Core Motion; `MotionRockingSensor` is the implementation.
@MainActor
public protocol RockingSensing: AnyObject {
    /// Whether this device can feel it is being rocked. Without it the dad drags or taps.
    var isAvailable: Bool { get }
    func start()
    func stop()
    /// The phone as it is now; `nil` while stopped, before the first reading and as the screen turns.
    func sample() -> RockingSample?
}
