import UIKit

enum Feel {
    /// A star caught his finger. The first of a line is softer, an old line gone over again softer still.
    case star(first: Bool), again
    /// The figure has filled out on his lines.
    case grown
    case poke
    /// What a figure does, felt only when his finger asked for it.
    case capDown, snore, satUp, puffed
}

/// What the dad feels. Soft taps only.
@MainActor
final class Haptics {
    private let soft = UIImpactFeedbackGenerator(style: .soft)
    private let light = UIImpactFeedbackGenerator(style: .light)

    func prepare() {
        soft.prepare()
        light.prepare()
    }

    func play(_ feel: Feel) {
        switch feel {
        case .star(let first): soft.impactOccurred(intensity: first ? 0.6 : 0.85)
        case .again: soft.impactOccurred(intensity: 0.4)
        case .grown: soft.impactOccurred(intensity: 0.7)
        case .poke: soft.impactOccurred(intensity: 1)
        case .capDown: light.impactOccurred(intensity: 0.45)
        case .snore: soft.impactOccurred(intensity: 0.35)
        case .satUp: light.impactOccurred(intensity: 0.8)
        case .puffed: light.impactOccurred(intensity: 0.55)
        }
        prepare()
    }
}
