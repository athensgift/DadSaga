import SwiftUI

/// The bench in the hedge, at the back of the lawn: low, with a back and arms, in the hedge's own greens. It is there all
/// morning, and nothing points at it (ADR-0140 §1). Drawn in the stage's canvas.
struct PlainsBench: View {
    static let middle = PlainsLawn.point(of: PlainsLawn.bench)
    private static let width: CGFloat = 142

    var body: some View {
        let seat = Self.middle.y - 31
        ZStack {
            Ellipse().fill(PlainsPalette.shade.opacity(0.22)).frame(width: Self.width + 22, height: 15)
                .position(x: Self.middle.x + 6, y: Self.middle.y + 1)
            ForEach([-1.0, 1], id: \.self) { side in
                // The posts of its back.
                RoundedRectangle(cornerRadius: 2).fill(PlainsPalette.benchEdge).frame(width: 6, height: 62)
                    .position(x: Self.middle.x + side * 60, y: seat - 8)
            }
            ForEach(0..<3) { row in
                RoundedRectangle(cornerRadius: 3).fill(PlainsPalette.bench)
                    .overlay(alignment: .bottom) { Rectangle().fill(PlainsPalette.benchShade).frame(height: 2) }
                    .clipShape(RoundedRectangle(cornerRadius: 3))
                    .frame(width: Self.width - 4, height: 8).position(x: Self.middle.x, y: seat - 35 + CGFloat(row) * 11)
            }
            HeroTrapezoid(topRatio: 0.95).fill(PlainsPalette.bench).frame(width: Self.width, height: 14)
                .position(x: Self.middle.x, y: seat + 1)
            Rectangle().fill(PlainsPalette.benchShade).frame(width: Self.width - 4, height: 1.2)
                .position(x: Self.middle.x, y: seat - 1)
            RoundedRectangle(cornerRadius: 2).fill(PlainsPalette.benchShade).frame(width: Self.width, height: 6)
                .position(x: Self.middle.x, y: seat + 10)
            ForEach([-1.0, 1], id: \.self) { side in
                RoundedRectangle(cornerRadius: 2).fill(PlainsPalette.benchEdge).frame(width: 7, height: 46)
                    .position(x: Self.middle.x + side * 67, y: seat + 9)
                Capsule().fill(PlainsPalette.bench)
                    .overlay { Capsule().stroke(PlainsPalette.benchEdge, lineWidth: 1) }
                    .frame(width: 11, height: 8).position(x: Self.middle.x + side * 67, y: seat - 15)
            }
        }
    }
}

/// The blanket, in the stage's canvas about its own middle. It is where they start from, and on some mornings it goes along.
struct PlainsBlanket: View {
    static let size = CGSize(width: 148, height: 50)

    var body: some View {
        ZStack {
            HeroTrapezoid(topRatio: 0.86).fill(PlainsPalette.shade.opacity(0.2)).offset(x: 4, y: 5)
            HeroTrapezoid(topRatio: 0.86).fill(PlainsPalette.blanketShade).offset(y: 2.5)
            ZStack {
                PlainsPalette.blanket
                // Its stripes, narrower far away.
                ForEach([-58.0, -22, 14, 50], id: \.self) { place in
                    HeroTrapezoid(topRatio: 0.86).fill(PlainsPalette.blanketLight.opacity(0.85)).frame(width: 9)
                        .rotationEffect(.degrees(place * -0.16)).offset(x: place + 4)
                }
                ForEach([-13.0, 13], id: \.self) { place in
                    Rectangle().fill(PlainsPalette.blanketLight.opacity(0.5)).frame(height: 5).offset(y: place)
                }
            }
            .mask { HeroTrapezoid(topRatio: 0.86) }
        }
        .frame(width: Self.size.width, height: Self.size.height)
    }
}
