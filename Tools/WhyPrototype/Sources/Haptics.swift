import UIKit

enum Feel {
    case lifted, set, hat
    /// A quarter turn of the handle.
    case tick
    case knock(Double), knockTable
}

/// What the dad feels.
@MainActor
final class Haptics {
    private let soft = UIImpactFeedbackGenerator(style: .soft)
    private let light = UIImpactFeedbackGenerator(style: .light)
    private let rigid = UIImpactFeedbackGenerator(style: .rigid)

    func prepare() { [soft, light, rigid].forEach { $0.prepare() } }

    func play(_ feel: Feel) {
        switch feel {
        case .lifted: soft.impactOccurred(intensity: 0.5)
        case .set: soft.impactOccurred(intensity: 0.9)
        case .hat: rigid.impactOccurred(intensity: 0.7)
        case .tick: light.impactOccurred(intensity: 0.6)
        case .knock(let strength): rigid.impactOccurred(intensity: strength)
        case .knockTable: soft.impactOccurred(intensity: 0.6)
        }
        prepare()
    }
}
