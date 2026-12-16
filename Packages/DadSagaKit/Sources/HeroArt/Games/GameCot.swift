import SwiftUI

/// The cot, seen from its foot and from above. A firm, flat mattress with a fitted sheet and nothing else in it (the cards
/// `q-w0-sleep-space` and `q-w1-cot-check`): all it can hold is the baby, on its back, its feet towards us.
struct GameCot: View {
    /// `nil` for an empty cot.
    let baby: ArtNode?

    private let frame = LinearGradient(
        colors: [GamePalette.woodLight, GamePalette.wood], startPoint: .top, endPoint: .bottom
    )

    var body: some View {
        ZStack {
            headEnd
            Trapezoid(inset: 20)
                .fill(LinearGradient(
                    colors: [GamePalette.sheetShade, GamePalette.sheet], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 166, height: 128)
                .offset(y: -4)
            Rectangle().fill(GamePalette.mattress).frame(width: 166, height: 8).offset(y: 63)
            side(-1)
            side(1)
            if let baby { ArtView(node: baby).scaleEffect(1.18).offset(y: -34) }
            footEnd
        }
    }

    private var headEnd: some View {
        ZStack {
            ForEach(0..<7) { index in
                Capsule().fill(GamePalette.woodShade).frame(width: 4, height: 40).offset(x: CGFloat(index) * 18 - 54, y: -84)
            }
            Capsule().fill(GamePalette.wood).frame(width: 128, height: 8).offset(y: -104)
        }
    }

    private func side(_ side: CGFloat) -> some View {
        ZStack {
            ForEach(0..<6) { index in
                let place = CGFloat(index)
                Capsule().fill(GamePalette.woodShade).frame(width: 4, height: 30 + place * 2)
                    .offset(x: side * (65 + place * 3.6), y: place * 22 - 72)
            }
            Capsule().fill(GamePalette.wood).frame(width: 8, height: 146)
                .rotationEffect(.degrees(side * -9)).offset(x: side * 76, y: -24)
        }
    }

    private var footEnd: some View {
        ZStack {
            ForEach(0..<9) { index in
                Capsule().fill(GamePalette.wood).frame(width: 5, height: 28).offset(x: CGFloat(index) * 19 - 76, y: 83)
            }
            Capsule().fill(frame).frame(width: 178, height: 9).offset(y: 69)
            Capsule().fill(frame).frame(width: 178, height: 9).offset(y: 98)
            Capsule().fill(frame).frame(width: 11, height: 78).offset(x: -88, y: 72)
            Capsule().fill(frame).frame(width: 11, height: 78).offset(x: 88, y: 72)
        }
    }
}

/// Narrower at the far end.
private struct Trapezoid: Shape {
    let inset: CGFloat

    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: rect.minX + inset, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.maxX - inset, y: rect.minY))
            path.addLine(to: CGPoint(x: rect.maxX, y: rect.maxY))
            path.addLine(to: CGPoint(x: rect.minX, y: rect.maxY))
            path.closeSubpath()
        }
    }
}
