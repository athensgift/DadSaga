import SwiftUI

/// The cot from its side, level with the mattress: one straight line from end to end, so it is seen at once to be flat
/// (ADR-0141). Low inside the bars, with a fitted sheet and nothing else in it (the cards `q-w0-sleep-space` and
/// `q-w1-cot-check`): all it can hold is the baby, on its back.
struct GameCot: View {
    /// Lying on the level of its own zero, its feet to the left, at the foot of the cot. `nil` for an empty cot.
    let baby: ArtNode?

    private let wood = LinearGradient(colors: [GamePalette.woodLight, GamePalette.wood], startPoint: .top, endPoint: .bottom)

    var body: some View {
        ZStack {
            // The far side, a little higher: we look down on it only slightly.
            bars(GamePalette.woodShade, width: 144, height: 68).offset(y: -14)
            Capsule().fill(GamePalette.woodShade).frame(width: 150, height: 7).offset(y: -50)
            ForEach([-1.0, 1], id: \.self) { side in
                Path { path in
                    path.move(to: CGPoint(x: 90 + side * 73, y: 10))
                    path.addLine(to: CGPoint(x: 90 + side * 82, y: 23))
                }
                .stroke(GamePalette.wood, style: StrokeStyle(lineWidth: 7, lineCap: .round))
            }
            .frame(width: 180, height: 120)
            HeroTrapezoid(topRatio: 0.91).fill(GamePalette.sheet).frame(width: 162, height: 13).offset(y: 17)
            Rectangle().fill(GamePalette.sheetShade).frame(width: 162, height: 11).offset(y: 29)
            Rectangle().fill(GamePalette.woodShade).frame(width: 162, height: 5).offset(y: 37)
            if let baby {
                Ellipse().fill(.black.opacity(0.12)).frame(width: 112, height: 7).offset(x: -17, y: 18)
                ArtView(node: baby).offset(x: 17, y: 19)
            }
            // Faint in front of a baby, so that its face is seen.
            bars(GamePalette.wood, width: 158, height: 74).offset(y: 2).opacity(baby == nil ? 1 : 0.5)
            Capsule().fill(wood).frame(width: 170, height: 8).offset(y: -37)
            Capsule().fill(wood).frame(width: 170, height: 8).offset(y: 40)
            ForEach([-83.0, 83], id: \.self) { place in
                RoundedRectangle(cornerRadius: 4).fill(wood).frame(width: 10, height: 97).offset(x: place, y: 7.5)
            }
        }
        .frame(width: 180, height: 120)
    }

    private func bars(_ wood: Color, width: CGFloat, height: CGFloat) -> some View {
        HStack(spacing: 0) {
            ForEach(0..<13, id: \.self) { _ in
                Capsule().fill(wood).frame(width: 3.6).frame(maxWidth: .infinity)
            }
        }
        .frame(width: width, height: height)
    }
}
