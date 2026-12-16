import SwiftUI

// The pier and what stands on it and behind it, in the stage's units (ADR-0136 §2).

/// The end of a wooden pier over the sea. It comes from the left, out of the picture, so on a wide screen the dad isn't
/// standing on a raft.
struct HarbourPier: View {
    /// Where its planks meet the sea behind, and its edge towards us.
    static let back: CGFloat = 168
    static let front: CGFloat = 232
    private static let farLeft: CGFloat = -900
    private static let end: CGFloat = 386
    /// The planks run towards us and spread from here.
    private static let vanishing = CGPoint(x: 195, y: -190)

    var body: some View {
        Canvas { context, size in
            // The canvas is wider than the drawing, so the pier can leave it on the left.
            context.translateBy(x: size.width - GameStage.designSize.width, y: 0)
            drawPiles(in: &context)
            drawDeck(in: &context)
            drawEdge(in: &context)
        }
        .frame(width: GameStage.designSize.width - Self.farLeft, height: GameStage.designSize.height)
        .offset(x: Self.farLeft / 2)
        // Wider than the drawing, without making the drawing any wider.
        .frame(width: GameStage.designSize.width, height: GameStage.designSize.height)
    }

    private func drawDeck(in context: inout GraphicsContext) {
        let deck = Path { path in
            path.move(to: CGPoint(x: Self.farLeft, y: Self.back))
            path.addLine(to: CGPoint(x: across(Self.end, at: Self.back), y: Self.back))
            path.addLine(to: CGPoint(x: Self.end, y: Self.front))
            path.addLine(to: CGPoint(x: Self.farLeft, y: Self.front))
            path.closeSubpath()
        }
        context.fill(deck, with: .linearGradient(
            Gradient(colors: [HarbourPalette.plankShade, HarbourPalette.plank]), startPoint: CGPoint(x: 0, y: Self.back),
            endPoint: CGPoint(x: 0, y: Self.front)
        ))
        for index in 1..<54 {
            let foot = Self.end - CGFloat(index) * 24
            let gap = Path { path in
                path.move(to: CGPoint(x: across(foot, at: Self.back), y: Self.back))
                path.addLine(to: CGPoint(x: foot, y: Self.front))
            }
            context.stroke(gap, with: .color(GamePalette.plankLine.opacity(0.55)), lineWidth: 1.6)
            // A nail at each end of the plank.
            for (place, side) in [(0.16, 1.2), (0.86, 1.8)] {
                let height = Self.back + (Self.front - Self.back) * place
                let nail = CGRect(x: across(foot + 12, at: height) - side / 2, y: height, width: side, height: side)
                context.fill(Path(ellipseIn: nail), with: .color(GamePalette.plankLine.opacity(0.7)))
            }
        }
    }

    private func drawEdge(in context: inout GraphicsContext) {
        let beam = CGRect(x: Self.farLeft, y: Self.front, width: Self.end - Self.farLeft, height: 15)
        context.fill(Path(beam), with: .color(HarbourPalette.beamWood))
        context.fill(
            Path(CGRect(x: beam.minX, y: beam.minY, width: beam.width, height: 3)),
            with: .color(GamePalette.woodLight.opacity(0.6))
        )
    }

    private func drawPiles(in context: inout GraphicsContext) {
        for index in 0..<11 {
            let left = Self.end - 30 - CGFloat(index) * 112
            let pile = CGRect(x: left, y: Self.front + 8, width: 17, height: 62)
            context.fill(Path(pile), with: .linearGradient(
                Gradient(colors: [HarbourPalette.pile, HarbourPalette.pile.opacity(0)]), startPoint: CGPoint(x: 0, y: 262),
                endPoint: CGPoint(x: 0, y: pile.maxY)
            ))
            for (drop, width) in [(38.0, 44.0), (47, 30)] {
                let ring = CGRect(x: left + 8.5 - width / 2, y: Self.front + drop, width: width, height: 3)
                context.fill(Capsule().path(in: ring), with: .color(HarbourPalette.glint.opacity(0.22)))
            }
        }
        // Its shade on the water.
        context.fill(
            Path(CGRect(x: Self.farLeft, y: Self.front + 14, width: Self.end - Self.farLeft, height: 12)),
            with: .color(HarbourPalette.seaDeep.opacity(0.55))
        )
    }

    private func across(_ foot: CGFloat, at height: CGFloat) -> CGFloat {
        let depth = (height - Self.vanishing.y) / (Self.front - Self.vanishing.y)
        return Self.vanishing.x + (foot - Self.vanishing.x) * depth
    }
}

/// A mooring post in the water in front of the pier: the gull's seat. Its place is the middle of its top.
struct HarbourPost: View {
    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 3)
                .fill(LinearGradient(
                    colors: [GamePalette.woodShade, HarbourPalette.pile, HarbourPalette.pile.opacity(0)], startPoint: .top,
                    endPoint: .bottom
                ))
                .frame(width: 26, height: 64).offset(y: 32)
            ForEach(0..<3) { index in
                Capsule().fill(index == 1 ? HarbourPalette.rope : HarbourPalette.ropeShade)
                    .frame(width: 29, height: 4).offset(y: 17 + CGFloat(index) * 4)
            }
            Ellipse().fill(HarbourPalette.pileCap).frame(width: 30, height: 9)
            Ellipse().fill(GamePalette.wood.opacity(0.4)).frame(width: 18, height: 4.5)
        }
    }
}

/// The rope's coil at his feet.
struct HarbourCoil: View {
    var body: some View {
        ZStack {
            ForEach(0..<3) { index in
                let turn = CGFloat(index)
                Ellipse().stroke(HarbourPalette.ropeShade, lineWidth: 5.5).frame(width: 40 - turn * 3, height: 13)
                    .offset(y: -turn * 4 + 1)
                Ellipse().stroke(HarbourPalette.rope, lineWidth: 3.5).frame(width: 40 - turn * 3, height: 13)
                    .offset(y: -turn * 4)
            }
        }
    }
}

/// The lighthouse on its rock, across the water. Its place is its lamp, where the beam leaves from.
struct HarbourLighthouse: View {
    /// 0 to 1, slowly: it never goes dark and never flashes.
    let glow: Double

    var body: some View {
        ZStack {
            rock.offset(x: -2, y: 101)
            tower.offset(y: 50)
            Circle()
                .fill(RadialGradient(
                    colors: [HarbourPalette.beam.opacity(0.5 + 0.2 * glow), .clear], center: .center, startRadius: 2,
                    endRadius: 42
                ))
                .frame(width: 84)
            // The lamp's room, its gallery and its roof.
            RoundedRectangle(cornerRadius: 2).fill(HarbourPalette.beam).frame(width: 14, height: 14)
            ForEach([-7.0, 0, 7], id: \.self) { place in
                Rectangle().fill(HarbourPalette.rock).frame(width: 1.5, height: 14).offset(x: place)
            }
            Capsule().fill(HarbourPalette.rock).frame(width: 25, height: 3.5).offset(y: 8.5)
            HeroTrapezoid(topRatio: 0.12).fill(HarbourPalette.towerBand).frame(width: 22, height: 10).offset(y: -11.5)
            Circle().fill(HarbourPalette.towerBandShade).frame(width: 4).offset(y: -17.5)
        }
    }

    private var tower: some View {
        ZStack {
            HeroTrapezoid(topRatio: 0.66).fill(LinearGradient(
                colors: [HarbourPalette.towerShade, HarbourPalette.tower, HarbourPalette.towerShade], startPoint: .leading,
                endPoint: .trailing
            ))
            VStack(spacing: 14) {
                ForEach(0..<3) { _ in
                    Rectangle().fill(LinearGradient(
                        colors: [HarbourPalette.towerBandShade, HarbourPalette.towerBand, HarbourPalette.towerBandShade],
                        startPoint: .leading, endPoint: .trailing
                    ))
                    .frame(height: 14)
                }
            }
            RoundedRectangle(cornerRadius: 3).fill(HarbourPalette.rock).frame(width: 7, height: 10).offset(y: 35)
        }
        .frame(width: 29, height: 82)
        .clipShape(HeroTrapezoid(topRatio: 0.66))
    }

    private var rock: some View {
        ZStack {
            Capsule().fill(HarbourPalette.glint.opacity(0.25)).frame(width: 108, height: 3).offset(y: 13)
            UnevenRoundedRectangle(topLeadingRadius: 22, bottomLeadingRadius: 5, bottomTrailingRadius: 5, topTrailingRadius: 15)
                .fill(HarbourPalette.rock).frame(width: 90, height: 24)
            UnevenRoundedRectangle(topLeadingRadius: 9, bottomLeadingRadius: 3, bottomTrailingRadius: 3, topTrailingRadius: 9)
                .fill(HarbourPalette.rockLight).frame(width: 44, height: 13).offset(x: -12, y: -8)
        }
    }
}

/// The lighthouse's light across the mist, pointing right from its place and turned about it by the stage.
struct HarbourBeam: View {
    static let length: CGFloat = 235

    var body: some View {
        ZStack {
            cone(spread: 66).opacity(0.5)
            cone(spread: 36)
        }
    }

    private func cone(spread: CGFloat) -> some View {
        // A trapezoid, its narrow end at the lamp.
        HeroTrapezoid(topRatio: 0.14)
            .fill(LinearGradient(
                stops: [
                    .init(color: HarbourPalette.beam.opacity(0.75), location: 0),
                    .init(color: HarbourPalette.beam.opacity(0.4), location: 0.55),
                    .init(color: HarbourPalette.beam.opacity(0), location: 1)
                ], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: spread, height: Self.length)
            .offset(y: Self.length / 2)
            // Down becomes right.
            .rotationEffect(.degrees(-90))
    }
}
