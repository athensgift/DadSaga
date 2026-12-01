import SwiftUI

/// Things the hero has earned and carries. Each lives in its own slot, chosen so it never clashes with what a dad
/// archetype already wears or holds.
public enum HeroItem: CaseIterable, Sendable {
    case burpCloth, burpClothGold
    case mug, thermos
    case duck, blocks
    case diaperBag, megaBag

    enum Slot: Sendable {
        /// Over the left shoulder.
        case shoulder
        /// In the left hand (the right hand holds the archetype's own item).
        case leftHand
        /// On the ground, at the dad's feet.
        case ground
        /// Worn crossbody: strap from the right shoulder, bag on the left hip.
        case hip
    }

    /// Each skill has a first item and an upgrade. Upgrades read as special from their shape and a gold glow,
    /// not from colour alone.
    public enum Tier: Sendable {
        case standard, legendary
    }

    public var tier: Tier {
        switch self {
        case .burpCloth, .mug, .duck, .diaperBag: .standard
        case .burpClothGold, .thermos, .blocks, .megaBag: .legendary
        }
    }

    var slot: Slot {
        switch self {
        case .burpCloth, .burpClothGold: .shoulder
        case .mug, .thermos: .leftHand
        case .duck, .blocks: .ground
        case .diaperBag, .megaBag: .hip
        }
    }
}

/// What the hero carries: one item per slot at most, and up to four boss medals.
struct HeroEquipment: Equatable, Sendable {
    var items: [HeroItem] = []
    var medals = 0

    /// The last item of the slot: the one worn.
    func item(in slot: HeroItem.Slot) -> HeroItem? {
        items.last { $0.slot == slot }
    }
}

/// The large, detailed item for lists such as the wardrobe. Legendary items glow and sparkle here too.
public struct HeroItemIcon: View {
    let item: HeroItem
    let size: CGFloat

    public init(item: HeroItem, size: CGFloat = 56) {
        self.item = item
        self.size = size
    }

    public var body: some View {
        let canvas = HeroItemArt.canvas
        ArtView(node: HeroItemArt.icon(item))
            .frame(width: canvas.width, height: canvas.height)
            .scaleEffect(size / canvas.width)
            .frame(width: size, height: size)
            .accessibilityHidden(true)
    }
}

// MARK: - Slots (coordinates in the figure's design canvas)

extension HeroFigureArt {
    /// An item as the avatar wears it: simplified, with a cartoon outline (four hard ink shadows) and, for a legendary
    /// one, a gold glow pulsing with `glow`, and a sparkle. The steam is drawn apart, so the outline doesn't turn it
    /// into solid bars.
    static func wornItem(_ item: HeroItem, glow: Double) -> ArtNode {
        HeroItemArt.worn(item, glow: glow, outline: 0.7, sparkleAt: sparkle(of: item))
    }

    private static func sparkle(of item: HeroItem) -> ArtVector {
        switch item {
        case .burpClothGold: ArtVector(x: 8, y: -7)
        case .thermos: ArtVector(x: 7, y: -12)
        case .blocks: ArtVector(x: 7, y: -8)
        case .megaBag: ArtVector(x: 11, y: -9)
        default: .zero
        }
    }

    static func shoulderItem(_ item: HeroItem, glow: Double) -> ArtNode {
        var node = wornItem(item, glow: glow).placed("shoulderItem", x: -23, y: 9)
        node.rotation = .degrees(-28)
        return node
    }

    /// Drawn on the left hand, upright whatever the arm does. The mug is held by the handle, so the cup sits outside
    /// the hand and reads at a glance.
    static func leftHandItem(_ item: HeroItem, glow: Double) -> ArtNode {
        wornItem(item, glow: glow).placed("leftHandItem", x: item == .mug ? -8 : -7, y: item == .mug ? 2 : 0)
    }

    static func groundItem(_ item: HeroItem, glow: Double) -> ArtNode {
        wornItem(item, glow: glow).placed("groundItem", x: -45, y: item == .duck ? 60 : 58)
    }

    /// A crossbody bag: the strap runs across the chest from the right shoulder, the bag hangs on the left hip,
    /// clear of the right hand's archetype item.
    static func hipItem(_ item: HeroItem, glow: Double) -> ArtNode {
        .group("hipItem", [
            .group("strap", [
                .shape("strap", .capsule, 3, 44, .solid(.ink(.cloth))),
                .shape("strap.edge", .capsule, 3, 44, .strokeBorder(.ink(.ink, 0.3), ArtStroke(width: 0.6)))
            ], x: 3, y: 17, rotation: .degrees(47)),
            wornItem(item, glow: glow).placed("bag", x: -13, y: item == .megaBag ? 38 : 37)
        ])
    }

    /// One medal per boss defeated, in a column on the left of the chest; four at most.
    static func medals(count: Int) -> ArtNode {
        let colors: [HeroInk] = [.gold, .steel, .orange, .blue]
        return .group("medals", colors.prefix(max(0, count)).enumerated().map { index, color in
            .group("medal.\(index)", [
                .shape("ribbon", .capsule, 3, 4, .solid(.ink(.teal)), y: -3),
                .shape("disc", .circle, 5, 5, .solid(.ink(color))),
                .shape("rim", .circle, 5, 5, .strokeBorder(.ink(.ink, 0.25), ArtStroke(width: 0.6)))
            ], x: -14.5, y: 2 + Double(index) * 7)
        })
    }
}
