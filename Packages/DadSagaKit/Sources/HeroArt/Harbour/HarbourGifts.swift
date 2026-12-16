import DesignSystem
import SwiftUI

extension HarbourStage {
    /// The gifts that came for the cot, and don't stay in it (the card `q-w0-sleep-space`). Those further back first.
    public enum Gift: CaseIterable, Hashable, Sendable {
        case bumper, whale, duvet, nest, wedge, pillow, rabbit

        /// Where each of an evening's gifts lies in the cot, in the stage's units: from side to side, whichever they are, so
        /// that no part of it looks as if one were missing.
        public static func places(in gifts: [Gift]) -> [Gift: CGPoint] {
            // The bumper goes round the others. The whale's tail is all on its right.
            let lying = gifts.filter { $0 != .bumper }.sorted { $0.middle.x < $1.middle.x }
            var places: [Gift: CGPoint] = [.bumper: HarbourCot.place(Gift.bumper.middle)]
            for (index, gift) in lying.enumerated() {
                let share = (Double(index) + 0.5) / Double(lying.count)
                let inside = (45 + gift.halfWidth)...(321 - gift.halfWidth - (gift == .whale ? 28 : 0))
                let across = min(inside.upperBound, max(inside.lowerBound, 45 + 276 * share))
                places[gift] = HarbourCot.place(CGPoint(x: across, y: gift.middle.y))
            }
            return places
        }

        /// Where it would lie in a cot with all of them, in the cot's own units.
        private var middle: CGPoint {
            switch self {
            case .bumper: CGPoint(x: 183, y: 152)
            case .whale: CGPoint(x: 178, y: 190)
            case .duvet: CGPoint(x: 247, y: 203)
            case .nest: CGPoint(x: 150, y: 206)
            case .wedge: CGPoint(x: 271, y: 176)
            case .pillow: CGPoint(x: 92, y: 180)
            case .rabbit: CGPoint(x: 112, y: 203)
            }
        }

        private var halfWidth: Double {
            switch self {
            case .bumper: 138
            case .whale: 88
            case .duvet: 60
            case .nest: 54
            case .wedge: 44
            case .pillow: 43
            case .rabbit: 28
            }
        }

        static let loftFloor = 106.0

        /// Its place in the loft, among the others that are up there already: the bumper under them all, the whale on the
        /// duvet, the rabbit on the pillow. The nest never gets there: it goes to the gull, at the foot of the ladder.
        func loft(with others: Set<Gift>) -> CGPoint {
            let floor = Self.loftFloor - (others.contains(.bumper) ? 10 : 0)
            return switch self {
            case .bumper: CGPoint(x: 333, y: Self.loftFloor - 4.5)
            case .whale: CGPoint(x: 311, y: floor - (others.contains(.duvet) ? 41 : 14))
            case .duvet: CGPoint(x: 314, y: floor - 14)
            case .nest: CGPoint(x: HarbourCot.gull.x, y: HarbourCot.gull.y - 11)
            case .wedge: CGPoint(x: 335, y: floor - 8)
            case .pillow: CGPoint(x: 356, y: floor - 10)
            case .rabbit: CGPoint(x: 357, y: floor - (others.contains(.pillow) ? 33 : 14))
            }
        }

        var loftScale: CGFloat {
            switch self {
            case .whale: 0.28
            case .bumper: 0.32
            default: 0.4
            }
        }
    }

    public enum GiftSpot: Equatable, Sendable {
        case cot
        /// Under his finger, in the stage's units (`GameStage.place(of:in:)`).
        case finger(CGPoint)
        case loft
    }

    /// A gift of the evening, and where it is now.
    public struct PlacedGift: Equatable, Sendable {
        public let gift: Gift
        public var spot: GiftSpot

        public init(_ gift: Gift, _ spot: GiftSpot = .cot) {
            self.gift = gift
            self.spot = spot
        }

        func place(inCot places: [Gift: CGPoint], loft: Set<Gift>) -> CGPoint {
            switch spot {
            case .cot: places[gift] ?? .zero
            case .finger(let finger): finger
            case .loft: gift.loft(with: loft)
            }
        }
    }
}

/// One gift, drawn round its centre.
struct HarbourGiftView: View {
    let gift: HarbourStage.Gift
    /// Still in the cot. The bumper goes round its sides there.
    var isInCot = false

    var body: some View {
        switch gift {
        case .bumper: bumper
        case .duvet: duvet
        case .nest: nest
        case .wedge: wedge
        case .pillow: pillow
        case .rabbit: rabbit
        case .whale: whale
        }
    }

    // MARK: Padding

    /// All the way round the cot, tied on with bows; a strip once they are undone.
    private var bumper: some View {
        let light = Color(rgb: 0xCBE7D6), shade = Color(rgb: 0x8FBFA9)
        return ZStack {
            // Along the near bars.
            RoundedRectangle(cornerRadius: 11)
                .fill(LinearGradient(colors: [light, shade], startPoint: .top, endPoint: .bottom))
                .overlay {
                    HStack(spacing: 30) { ForEach(0..<7) { _ in sailboat } }
                }
                .frame(width: 292, height: 30).offset(y: 104).opacity(isInCot ? 1 : 0)
            ForEach([-1.0, 1], id: \.self) { side in
                RoundedRectangle(cornerRadius: 9)
                    .fill(LinearGradient(colors: [shade, light], startPoint: .top, endPoint: .bottom))
                    .frame(width: 19, height: 92)
                    .scaleEffect(x: 1, y: isInCot ? 1 : 0.1, anchor: .top)
                    .rotationEffect(.degrees(side * -10.5), anchor: .top)
                    .offset(x: side * 112, y: 38)
                bow.scaleEffect(0.6).offset(x: side * 136, y: 62).opacity(isInCot ? 1 : 0)
            }
            ForEach([-112.0, -38, 38, 112], id: \.self) { place in
                bow.scaleEffect(0.62).offset(x: place, y: -15)
            }
            RoundedRectangle(cornerRadius: 11)
                .fill(LinearGradient(colors: [light, shade], startPoint: .top, endPoint: .bottom))
                .frame(width: 246, height: 27)
            ForEach(0..<7) { index in
                let place = CGFloat(index) * 35 - 105
                Capsule().fill(Color(rgb: 0x6FA48C).opacity(0.7)).frame(width: 2, height: 21).offset(x: place + 17.5)
                    .opacity(index == 6 ? 0 : 1)
                // A little boat on each.
                sailboat.offset(x: place)
            }
        }
    }

    private var sailboat: some View {
        ZStack {
            HeroTrapezoid(topRatio: 1.7).fill(Color(rgb: 0x4E8F9E)).frame(width: 10, height: 5).offset(y: 6)
            HeroTrapezoid(topRatio: 0).fill(.white).frame(width: 12, height: 11).offset(y: -3.5)
        }
        .frame(width: 12, height: 20)
    }

    /// Thick, with a corner turned over.
    private var duvet: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 17)
                .fill(LinearGradient(
                    colors: [Color(rgb: 0x9B8BE0), Color(rgb: 0x6C58B8)], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 116, height: 70)
            ForEach([-29.0, 0, 29], id: \.self) { place in
                Capsule().fill(.black.opacity(0.14)).frame(width: 2, height: 58).offset(x: place)
            }
            ForEach([-11.0, 12], id: \.self) { place in
                Capsule().fill(.black.opacity(0.14)).frame(width: 104, height: 2).offset(y: place)
            }
            ForEach(0..<6) { index in
                Circle().fill(Color(rgb: 0xFCE9A8))
                    .frame(width: 5).offset(x: CGFloat(index % 3) * 29 - 43, y: index < 3 ? -22 : 23)
            }
            UnevenRoundedRectangle(topLeadingRadius: 4, bottomLeadingRadius: 20, bottomTrailingRadius: 4, topTrailingRadius: 15)
                .fill(LinearGradient(colors: [.white, Color(rgb: 0xD5CEF2)], startPoint: .topTrailing, endPoint: .bottomLeading))
                .frame(width: 34, height: 27).offset(x: 41, y: -21.5)
        }
    }

    private var nest: some View {
        ZStack {
            Ellipse().fill(LinearGradient(
                colors: [HarbourPalette.nest, HarbourPalette.nestShade], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: 104, height: 70)
            Ellipse().fill(HarbourPalette.nestShade).frame(width: 69, height: 39).offset(y: -1)
            Ellipse().fill(HarbourPalette.nestInside).frame(width: 67, height: 35).offset(y: 1)
            ForEach(0..<8) { index in
                let spot = Self.round[index]
                Sparkle().fill(.white.opacity(0.95)).frame(width: 9, height: 9).offset(x: spot.x * 43, y: spot.y * 26.5)
            }
        }
    }

    private static let round: [CGPoint] = [
        CGPoint(x: 1, y: 0), CGPoint(x: 0.71, y: 0.71), CGPoint(x: 0, y: 1), CGPoint(x: -0.71, y: 0.71),
        CGPoint(x: -1, y: 0), CGPoint(x: -0.71, y: -0.71), CGPoint(x: 0, y: -1), CGPoint(x: 0.71, y: -0.71)
    ]

    /// A slope of foam, seen from its side.
    private var wedge: some View {
        ZStack {
            HarbourWedge(isTop: true).fill(Color(rgb: 0xFCD3B2))
            HarbourWedge(isTop: false).fill(LinearGradient(
                colors: [Color(rgb: 0xF2A97C), Color(rgb: 0xD07F58)], startPoint: .top, endPoint: .bottom
            ))
        }
        .frame(width: 84, height: 47)
    }

    /// Embroidered by hand: every line of it is stitches.
    private var pillow: some View {
        let stitches = StrokeStyle(lineWidth: 2, lineCap: .round, dash: [3.2, 3.4])
        return ZStack {
            HarbourPillow()
                .fill(LinearGradient(colors: [.white, Color(rgb: 0xE3C9D6)], startPoint: .top, endPoint: .bottom))
                .frame(width: 82, height: 54)
            HarbourPillow().stroke(Color(rgb: 0xC99FB4), style: StrokeStyle(lineWidth: 1.4, dash: [4, 3]))
                .frame(width: 71, height: 44)
            Image(systemName: "heart.fill").font(.system(size: 22)).foregroundStyle(HarbourPalette.red.opacity(0.2))
            HarbourHeart().stroke(HarbourPalette.red, style: stitches).frame(width: 25, height: 23)
            // A flower in cross-stitch on either side.
            ForEach([-1.0, 1], id: \.self) { side in
                ForEach(0..<5) { index in
                    let spot = Self.flower[index]
                    Image(systemName: "xmark").font(.system(size: 5.5, weight: .black))
                        .foregroundStyle(index == 0 ? HarbourPalette.yellow : Color(rgb: 0x7C6BC4))
                        .offset(x: side * 23 + spot.x, y: spot.y)
                }
            }
        }
    }

    private static let flower: [CGPoint] = [
        .zero, CGPoint(x: -5.5, y: 0), CGPoint(x: 5.5, y: 0), CGPoint(x: 0, y: -5.5), CGPoint(x: 0, y: 5.5)
    ]

    private var bow: some View {
        ZStack {
            ForEach([-1.0, 1], id: \.self) { side in
                Capsule().fill(HarbourPalette.redShade).frame(width: 6, height: 16).rotationEffect(.degrees(side * -24))
                    .offset(x: side * 5, y: 8)
                Ellipse().fill(HarbourPalette.red).frame(width: 18, height: 12).rotationEffect(.degrees(side * 20))
                    .offset(x: side * 10)
            }
            Circle().fill(HarbourPalette.redShade).frame(width: 8)
        }
    }

    // MARK: Soft toys

    /// Its ears reach the ground.
    private var rabbit: some View {
        let fur = Color(rgb: 0xE9E1EE), shade = Color(rgb: 0xB9AAC9), inner = Color(rgb: 0xF2B3C0)
        return ZStack {
            ForEach([-1.0, 1], id: \.self) { side in
                Ellipse().fill(shade).frame(width: 19, height: 14).offset(x: side * 11, y: 27)
                Ellipse().fill(fur).frame(width: 17, height: 12).offset(x: side * 11, y: 27)
            }
            Ellipse().fill(shade).frame(width: 34, height: 39).offset(y: 11)
            Ellipse().fill(fur).frame(width: 32, height: 37).offset(y: 10.5)
            Ellipse().fill(shade).frame(width: 37, height: 33).offset(y: -15)
            Ellipse().fill(fur).frame(width: 35, height: 31).offset(y: -15.5)
            ForEach([-1.0, 1], id: \.self) { side in
                ZStack {
                    Capsule().fill(shade).frame(width: 15, height: 59)
                    Capsule().fill(fur).frame(width: 13, height: 57)
                    Capsule().fill(inner).frame(width: 5.5, height: 36).offset(y: 7)
                }
                .rotationEffect(.degrees(side * -9), anchor: .top).offset(x: side * 16, y: 3)
                Circle().fill(HarbourPalette.ink).frame(width: 4.2).offset(x: side * 6, y: -16)
            }
            Ellipse().fill(inner).frame(width: 5.5, height: 4).offset(y: -10)
        }
    }

    /// Nearly as large as the cot.
    private var whale: some View {
        let skin = Color(rgb: 0x5AA9D6), shade = Color(rgb: 0x3A7FAE)
        return ZStack {
            ForEach([-1.0, 1], id: \.self) { side in
                Ellipse().fill(shade).frame(width: 19, height: 10).rotationEffect(.degrees(side * 38 + 4))
                    .offset(x: 35 + side * 5, y: -18)
            }
            Capsule().fill(shade).frame(width: 12, height: 25).rotationEffect(.degrees(28)).offset(x: 28, y: -6)
            UnevenRoundedRectangle(topLeadingRadius: 27, bottomLeadingRadius: 19, bottomTrailingRadius: 20, topTrailingRadius: 23)
                .fill(LinearGradient(colors: [skin, shade], startPoint: .top, endPoint: .bottom))
                .frame(width: 60, height: 41)
            UnevenRoundedRectangle(topLeadingRadius: 6, bottomLeadingRadius: 17, bottomTrailingRadius: 14, topTrailingRadius: 4)
                .fill(Color(rgb: 0xE4F3FA)).frame(width: 45, height: 13).offset(x: -5, y: 12)
            Circle().fill(HarbourPalette.ink).frame(width: 4.6).offset(x: -17, y: -2)
            Ellipse().fill(shade).frame(width: 17, height: 9).rotationEffect(.degrees(32)).offset(x: 6, y: 9)
        }
        .scaleEffect(2.15)
        .frame(width: 130, height: 90)
    }
}

// MARK: - Outlines

/// A wedge lying on its long side: the slope on top, and the side towards us.
private struct HarbourWedge: Shape {
    let isTop: Bool

    func path(in rect: CGRect) -> Path {
        Path { path in
            let depth = rect.width * 0.17
            if isTop {
                path.move(to: CGPoint(x: rect.minX, y: rect.maxY - 3))
                path.addLine(to: CGPoint(x: rect.minX + depth, y: rect.maxY - rect.height * 0.42))
                path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
                path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY - rect.height * 0.3))
                path.addLine(to: CGPoint(x: rect.maxX - depth, y: rect.maxY))
            } else {
                path.move(to: CGPoint(x: rect.minX, y: rect.maxY - 3))
                path.addLine(to: CGPoint(x: rect.maxX - depth, y: rect.minY + rect.height * 0.32))
                path.addLine(to: CGPoint(x: rect.maxX - depth, y: rect.maxY))
                path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
            }
            path.closeSubpath()
        }
    }
}

/// Four soft corners and sides that go in.
private struct HarbourPillow: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            let dent = rect.height * 0.13
            path.move(to: CGPoint(x: rect.minX + 5, y: rect.minY))
            path.addQuadCurve(to: CGPoint(x: rect.maxX - 5, y: rect.minY), control: CGPoint(x: rect.midX, y: rect.minY + dent))
            path.addQuadCurve(to: CGPoint(x: rect.maxX, y: rect.minY + 5), control: CGPoint(x: rect.maxX + 2, y: rect.minY - 2))
            path.addQuadCurve(to: CGPoint(x: rect.maxX, y: rect.maxY - 5), control: CGPoint(x: rect.maxX - dent, y: rect.midY))
            path.addQuadCurve(to: CGPoint(x: rect.maxX - 5, y: rect.maxY), control: CGPoint(x: rect.maxX + 2, y: rect.maxY + 2))
            path.addQuadCurve(to: CGPoint(x: rect.minX + 5, y: rect.maxY), control: CGPoint(x: rect.midX, y: rect.maxY - dent))
            path.addQuadCurve(to: CGPoint(x: rect.minX, y: rect.maxY - 5), control: CGPoint(x: rect.minX - 2, y: rect.maxY + 2))
            path.addQuadCurve(to: CGPoint(x: rect.minX, y: rect.minY + 5), control: CGPoint(x: rect.minX + dent, y: rect.midY))
            path.addQuadCurve(to: CGPoint(x: rect.minX + 5, y: rect.minY), control: CGPoint(x: rect.minX - 2, y: rect.minY - 2))
        }
    }
}

private struct HarbourHeart: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            let dip = CGPoint(x: rect.midX, y: rect.minY + rect.height * 0.28), tip = CGPoint(x: rect.midX, y: rect.maxY)
            for side in [1.0, -1] {
                path.move(to: dip)
                path.addCurve(
                    to: tip, control1: CGPoint(x: rect.midX + side * rect.width * 0.28, y: rect.minY - rect.height * 0.3),
                    control2: CGPoint(x: rect.midX + side * rect.width * 0.95, y: rect.minY + rect.height * 0.4)
                )
            }
        }
    }
}
