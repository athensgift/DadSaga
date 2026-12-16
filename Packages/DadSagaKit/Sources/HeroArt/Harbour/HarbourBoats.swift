import DesignSystem
import SwiftUI

/// One of the three boats that answer the lamp: somebody of his. Further round the beam each, so it finds them in this
/// order.
public enum HarbourBoat: CaseIterable, Hashable, Sendable {
    /// Brings dinner: a pot on board.
    case food
    /// Whom he calls in the rough hours: a telephone on its sail, a light in its cabin.
    case roughHours
    /// Knows babies: small clothes on its line.
    case knowsBabies

    /// Where it waits on the water, its middle at the waterline, in the stage's units.
    var place: CGPoint {
        switch self {
        case .food: CGPoint(x: 219, y: 158)
        case .roughHours: CGPoint(x: 303, y: 159)
        case .knowsBabies: CGPoint(x: 341, y: 105)
        }
    }

    /// Smaller further out.
    var size: CGFloat { self == .knowsBabies ? 0.76 : 1 }

    /// How far round the lighthouse's beam is when it falls on this boat, from 0 to 1.
    public var beam: Double {
        let lamp = HarbourStage.lamp, sweep = HarbourStage.beamSweep
        let down = 90 + ArtRotation.fromDown(across: place.x - lamp.x, down: place.y - 14 * size - lamp.y)
        return (down - sweep.from) / (sweep.to - sweep.from)
    }
}

/// A boat that answers. Its place is the middle of its waterline.
@Animatable
struct HarbourAnsweringBoat: View {
    @AnimatableIgnored var boat: HarbourBoat
    /// 0 a shape in the mist, 1 in its own light. It comes up slowly and stays.
    var glow: Double
    /// -1 to 1: the steam and the small clothes.
    @AnimatableIgnored var drift = 0.0

    var body: some View {
        ZStack {
            Circle()
                .fill(RadialGradient(
                    colors: [GamePalette.glow.opacity(0.6), GamePalette.glow.opacity(0)], center: .center, startRadius: 4,
                    endRadius: 52
                ))
                .frame(width: 104).offset(y: -14).opacity(glow)
            drawing.opacity(0.28 + 0.72 * glow)
            // Its own light on the water.
            ForEach(0..<3) { index in
                Capsule().fill(GamePalette.glow.opacity(0.55 - Double(index) * 0.14))
                    .frame(width: 42 - CGFloat(index) * 11, height: 2.2).offset(y: 8 + CGFloat(index) * 4.5)
            }
            .opacity(glow)
        }
    }

    @ViewBuilder private var drawing: some View {
        switch boat {
        case .food: food
        case .roughHours: roughHours
        case .knowsBabies: knowsBabies
        }
    }

    private func hull(_ color: Color, _ shade: Color, width: CGFloat) -> some View {
        ZStack {
            HarbourHull().fill(LinearGradient(colors: [color, shade], startPoint: .top, endPoint: .bottom))
                .frame(width: width, height: 15)
            Capsule().fill(HarbourPalette.gunwale).frame(width: width + 2, height: 3).offset(y: -7)
        }
        .offset(y: -3)
    }

    /// A lamp on a short pole, lit with the answer.
    private var lamp: some View {
        ZStack {
            Rectangle().fill(GamePalette.plankLine).frame(width: 1.8, height: 15).offset(y: 10)
            RoundedRectangle(cornerRadius: 2.5).fill(GamePalette.lampGlassUnlit)
                .overlay { RoundedRectangle(cornerRadius: 2.5).fill(GamePalette.lampGlass).opacity(glow) }
                .overlay { RoundedRectangle(cornerRadius: 2.5).stroke(GamePalette.plankLine, lineWidth: 1.2) }
                .frame(width: 7, height: 9)
        }
    }

    private var food: some View {
        ZStack {
            ForEach([-6.0, 2, 9], id: \.self) { place in
                Capsule().fill(.white.opacity(0.65)).frame(width: 3, height: 11)
                    .rotationEffect(.degrees(drift * 14 + place)).offset(x: place - 2, y: -41)
            }
            Capsule().fill(HarbourPalette.redShade).frame(width: 34, height: 4).offset(y: -22)
            UnevenRoundedRectangle(bottomLeadingRadius: 8, bottomTrailingRadius: 8).fill(HarbourPalette.red)
                .frame(width: 27, height: 17).offset(y: -18)
            UnevenRoundedRectangle(topLeadingRadius: 9, topTrailingRadius: 9).fill(HarbourPalette.redShade)
                .frame(width: 29, height: 6).offset(y: -29)
            Circle().fill(HarbourPalette.gunwale).frame(width: 5).offset(y: -33)
            lamp.offset(x: 23, y: -27)
            hull(HarbourPalette.yellow, HarbourPalette.yellowShade, width: 58)
        }
    }

    private var roughHours: some View {
        ZStack {
            Rectangle().fill(GamePalette.plankLine).frame(width: 2.4, height: 52).offset(x: -3, y: -33)
            HarbourSail().fill(LinearGradient(
                colors: [HarbourPalette.sail, HarbourPalette.sailShade], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: 31, height: 43).offset(x: 15, y: -35)
            Image(systemName: "phone.fill").font(.system(size: 13, weight: .bold)).foregroundStyle(HarbourPalette.hullShade)
                .offset(x: 10, y: -25)
            // The cabin, with somebody awake in it.
            UnevenRoundedRectangle(topLeadingRadius: 4, topTrailingRadius: 2).fill(HarbourPalette.sailShade)
                .frame(width: 18, height: 15).offset(x: -15, y: -16)
            RoundedRectangle(cornerRadius: 1.5).fill(GamePalette.lampGlassUnlit)
                .overlay { RoundedRectangle(cornerRadius: 1.5).fill(GamePalette.lampGlass).opacity(glow) }
                .frame(width: 8, height: 7).offset(x: -15, y: -17)
            hull(HarbourPalette.hull, HarbourPalette.hullShade, width: 58)
        }
    }

    private var knowsBabies: some View {
        ZStack {
            ForEach([-26.0, 26], id: \.self) { place in
                Rectangle().fill(GamePalette.plankLine).frame(width: 2.2, height: 38).offset(x: place, y: -26)
            }
            HarbourSlack().stroke(HarbourPalette.rope, lineWidth: 1.4).frame(width: 52, height: 4).offset(y: -41)
            Group {
                HarbourSuit().fill(HarbourPalette.yellow).frame(width: 17, height: 18).offset(x: -13, y: -30)
                HarbourSock().fill(HarbourPalette.sail).frame(width: 8, height: 13).offset(x: 3, y: -32)
                HarbourSock().fill(HarbourPalette.red).frame(width: 8, height: 13).offset(x: 14, y: -32)
            }
            .rotationEffect(.degrees(drift * 2.5), anchor: UnitPoint(x: 0.5, y: -4))
            lamp.offset(x: 26, y: -47)
            hull(HarbourPalette.red, HarbourPalette.redShade, width: 64)
        }
    }
}

/// The little boat with the crate, pulled in by its rope. Its place is the middle of its waterline.
struct HarbourCrateBoat: View {
    enum Cargo: Equatable {
        /// The crate with the teddy in it; its lid opens from 0 to 1 and the teddy's ears come up with it.
        case crate(lid: Double)
        /// The crate, open and empty.
        case empty
    }

    /// Where the rope is tied, from the boat's place.
    static let bow = CGPoint(x: -63, y: -23)

    let cargo: Cargo

    var body: some View {
        ZStack {
            // The far side, seen inside.
            Ellipse().fill(HarbourPalette.hullInside).frame(width: 126, height: 17).offset(y: -19)
            Ellipse().stroke(HarbourPalette.gunwale, lineWidth: 3.5).frame(width: 126, height: 17).offset(y: -19)
            switch cargo {
            case .crate(let lid): HarbourCrate(lid: lid, hasTeddy: true).offset(x: 6, y: -42)
            case .empty: HarbourCrate(lid: 1, hasTeddy: false).offset(x: 6, y: -42)
            }
            HarbourHull(isOpen: true)
                .fill(LinearGradient(
                    colors: [HarbourPalette.hull, HarbourPalette.hullShade], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 130, height: 33).offset(y: -6)
            HarbourSlack().stroke(HarbourPalette.hullShade.opacity(0.8), lineWidth: 1.6).frame(width: 112, height: 8)
                .offset(y: -2)
            HarbourSlack().stroke(HarbourPalette.gunwale, style: StrokeStyle(lineWidth: 5, lineCap: .round))
                .frame(width: 128, height: 9).offset(y: -16)
            Circle().stroke(HarbourPalette.ropeShade, lineWidth: 2.5).frame(width: 7).offset(x: Self.bow.x + 4, y: Self.bow.y + 4)
        }
    }
}

/// The crate of the rehearsal, with its label. Its place is the middle of its front.
struct HarbourCrate: View {
    /// 0 closed, 1 open.
    let lid: Double
    let hasTeddy: Bool

    private static let width: CGFloat = 64

    var body: some View {
        ZStack {
            if lid > 0 {
                Rectangle().fill(HarbourPalette.crateInside).frame(width: Self.width - 6, height: 10).offset(y: -22)
                if hasTeddy {
                    // Its ears, then its eyes over the edge, and no further by itself.
                    ArtView(node: HarbourTeddyArt.teddy(.sitting))
                        .frame(width: 1, height: 1)
                        .scaleEffect(0.86)
                        .offset(y: -6 - 40 * lid)
                        .mask(alignment: .bottom) { Rectangle().frame(width: 120, height: 80).offset(y: -18) }
                }
            }
            lidBoard
            front
        }
    }

    /// It opens about its left edge.
    private var lidBoard: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 2).fill(HarbourPalette.crate)
            Rectangle().fill(HarbourPalette.crateShade).frame(height: 1.5).offset(y: 2.5)
        }
        .frame(width: Self.width + 4, height: 8)
        .rotationEffect(.degrees(-106 * lid), anchor: .leading)
        .offset(y: -25)
    }

    private var front: some View {
        ZStack {
            Rectangle().fill(HarbourPalette.crateShade)
            VStack(spacing: 2) {
                ForEach(0..<3) { _ in
                    Rectangle().fill(LinearGradient(
                        colors: [HarbourPalette.crate, HarbourPalette.crate.opacity(0.82)], startPoint: .top, endPoint: .bottom
                    ))
                }
            }
            .padding(1.5)
            HStack {
                Rectangle().fill(HarbourPalette.crateShade).frame(width: 7)
                Spacer()
                Rectangle().fill(HarbourPalette.crateShade).frame(width: 7)
            }
            .padding(.horizontal, 2)
            if hasTeddy { label }
        }
        .frame(width: Self.width, height: 44)
        .clipShape(RoundedRectangle(cornerRadius: 3))
    }

    /// The words on it are the script's; here it has two ears and nothing to read.
    private var label: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 2).fill(HarbourPalette.sail).frame(width: 27, height: 21)
            ForEach([-4.5, 4.5], id: \.self) { place in
                Circle().fill(HarbourPalette.crateInside).frame(width: 5.5).offset(x: place, y: -4.5)
            }
            Circle().fill(HarbourPalette.crateInside).frame(width: 12)
        }
        .rotationEffect(.degrees(-4))
    }
}

// MARK: - Outlines

/// A boat from the side. Open, its top edge dips as if seen a little from above.
private struct HarbourHull: Shape {
    var isOpen = false

    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.minY))
            if isOpen {
                path.addQuadCurve(
                    to: CGPoint(x: rect.maxX, y: rect.minY), control: CGPoint(x: rect.midX, y: rect.minY + rect.height * 0.5)
                )
            } else {
                path.addLine(to: CGPoint(x: rect.maxX, y: rect.minY))
            }
            path.addQuadCurve(
                to: CGPoint(x: rect.maxX - rect.width * 0.19, y: rect.maxY),
                control: CGPoint(x: rect.maxX - rect.width * 0.03, y: rect.maxY)
            )
            path.addLine(to: CGPoint(x: rect.minX + rect.width * 0.19, y: rect.maxY))
            path.addQuadCurve(
                to: CGPoint(x: rect.minX, y: rect.minY), control: CGPoint(x: rect.minX + rect.width * 0.03, y: rect.maxY)
            )
        }
    }
}

/// A line hanging between two points.
private struct HarbourSlack: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.minY))
            path.addQuadCurve(
                to: CGPoint(x: rect.maxX, y: rect.minY), control: CGPoint(x: rect.midX, y: rect.maxY + rect.height)
            )
        }
    }
}

private struct HarbourSail: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX, y: rect.minY))
            path.addQuadCurve(
                to: CGPoint(x: rect.maxX, y: rect.maxY), control: CGPoint(x: rect.maxX * 0.96, y: rect.minY + rect.height * 0.45)
            )
            path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
            path.closeSubpath()
        }
    }
}

/// A baby's suit on the line: sleeves, and two short legs.
private struct HarbourSuit: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            let body = CGRect(
                x: rect.minX + rect.width * 0.24, y: rect.minY, width: rect.width * 0.52, height: rect.height * 0.72
            )
            path.addRoundedRect(in: body, cornerSize: CGSize(width: 2, height: 2))
            path.addRoundedRect(
                in: CGRect(x: rect.minX, y: rect.minY, width: rect.width, height: rect.height * 0.26),
                cornerSize: CGSize(width: 2, height: 2)
            )
            for side in [0.24, 0.54] {
                path.addRoundedRect(
                    in: CGRect(
                        x: rect.minX + rect.width * side, y: rect.minY + rect.height * 0.5, width: rect.width * 0.22,
                        height: rect.height * 0.5
                    ),
                    cornerSize: CGSize(width: 1.6, height: 1.6)
                )
            }
        }
    }
}

private struct HarbourSock: Shape {
    func path(in rect: CGRect) -> Path {
        Path { path in
            path.addRoundedRect(
                in: CGRect(x: rect.minX, y: rect.minY, width: rect.width * 0.6, height: rect.height),
                cornerSize: CGSize(width: 1.6, height: 1.6)
            )
            path.addRoundedRect(
                in: CGRect(x: rect.minX, y: rect.maxY - rect.height * 0.4, width: rect.width, height: rect.height * 0.4),
                cornerSize: CGSize(width: 2.4, height: 2.4)
            )
        }
    }
}
