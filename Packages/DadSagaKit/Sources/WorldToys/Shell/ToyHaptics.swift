#if os(iOS)
import UIKit

/// A toy's taps on the phone, only with the app's setting on.
@MainActor
final class ToyHaptics {
    var isOn = true
    private let soft = UIImpactFeedbackGenerator(style: .soft), light = UIImpactFeedbackGenerator(style: .light)
    private let medium = UIImpactFeedbackGenerator(style: .medium), heavy = UIImpactFeedbackGenerator(style: .heavy)

    func play(_ tap: Tap) {
        guard isOn else { return }
        let (one, much) = switch tap {
        case .soft(let much): (soft, much)
        case .light(let much): (light, much)
        case .medium(let much): (medium, much)
        case .heavy(let much): (heavy, much)
        }
        one.impactOccurred(intensity: min(1, max(0, much)))
        one.prepare()
    }
}
#endif
