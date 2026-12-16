import SwiftUI

// What stands on the deck, in the stage's units (ADR-0133 §4).

/// The dad's bed, unmade, beside the cot: the cot is in his room.
struct SwampDadBed: View {
    var body: some View {
        ZStack {
            UnevenRoundedRectangle(
                topLeadingRadius: 22, bottomLeadingRadius: 4, bottomTrailingRadius: 4, topTrailingRadius: 22
            )
            .fill(LinearGradient(
                colors: [GamePalette.woodShade, SwampPalette.woodDeep], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: 178, height: 112)
            .offset(y: -24)
            pillow(GamePalette.sheet).rotationEffect(.degrees(-5)).offset(x: -38, y: -16)
            pillow(GamePalette.sheetShade).rotationEffect(.degrees(7)).offset(x: 40, y: -14)
            UnevenRoundedRectangle(
                topLeadingRadius: 26, bottomLeadingRadius: 8, bottomTrailingRadius: 8, topTrailingRadius: 14
            )
            .fill(LinearGradient(
                colors: [SwampPalette.blanket, SwampPalette.blanketShade], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: 186, height: 56)
            .offset(y: 24)
            Capsule().fill(GamePalette.sheet).frame(width: 178, height: 10).rotationEffect(.degrees(-2))
        }
    }

    private func pillow(_ color: Color) -> some View {
        RoundedRectangle(cornerRadius: 16).fill(color).frame(width: 70, height: 36)
    }
}

/// On his lily pad: he keeps time, sings along and falls asleep when the baby does.
struct SwampFrog: View {
    enum Activity { case watching, singing, asleep }

    let activity: Activity
    /// -1 to 1: where his throat and mouth are in the song.
    var beat = 0.0

    var body: some View {
        ZStack {
            Ellipse().fill(SwampPalette.lily).frame(width: 74, height: 17).offset(y: 20)
            Ellipse().fill(SwampPalette.frog).frame(width: 46, height: 32).offset(y: 5)
            ForEach([-1.0, 1], id: \.self) { side in
                Circle().fill(SwampPalette.frog).frame(width: 16).offset(x: side * 11, y: -12)
                eye.offset(x: side * 11, y: -12)
                Ellipse().fill(SwampPalette.frogShade).frame(width: 18, height: 8).offset(x: side * 18, y: 18)
            }
            if activity == .singing {
                Ellipse().fill(SwampPalette.ink).frame(width: 12, height: 8 + beat * 3).offset(y: 3)
                Circle().fill(SwampPalette.throat).frame(width: 19 + beat * 4).offset(y: 17)
            } else {
                Capsule().fill(SwampPalette.ink).frame(width: 14, height: 2).offset(y: 3)
            }
        }
    }

    @ViewBuilder private var eye: some View {
        if activity == .asleep {
            Capsule().fill(SwampPalette.ink).frame(width: 9, height: 2)
        } else {
            Circle().fill(.white).frame(width: 10).overlay { Circle().fill(SwampPalette.ink).frame(width: 5) }
        }
    }
}

/// The deck itself, with its rug.
struct SwampDeck: View {
    var body: some View {
        ZStack {
            Ellipse().fill(.black.opacity(0.3)).frame(width: 384, height: 84).position(x: 195, y: 220)
            RoundedRectangle(cornerRadius: 26)
                .fill(LinearGradient(
                    colors: [GamePalette.woodShade, SwampPalette.woodDeep], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 372, height: 78)
                .position(x: 195, y: 202)
            ForEach(0..<4) { index in
                Capsule().fill(GamePalette.plankLine.opacity(0.6)).frame(width: 356, height: 2)
                    .position(x: 195, y: 178 + CGFloat(index) * 15)
            }
            Ellipse().fill(SwampPalette.rug.opacity(0.45)).frame(width: 190, height: 34).position(x: 112, y: 196)
            Ellipse().stroke(SwampPalette.rugLine.opacity(0.7), lineWidth: 2).frame(width: 172, height: 27)
                .position(x: 112, y: 196)
        }
    }
}

struct SwampReeds: View {
    private static let reeds: [(height: CGFloat, lean: Double)] = [(120, -6), (160, 1), (95, -5), (140, 2), (110, -4)]

    var body: some View {
        ZStack(alignment: .bottom) {
            ForEach(Self.reeds.indices, id: \.self) { index in
                let reed = Self.reeds[index]
                VStack(spacing: 0) {
                    Capsule().fill(SwampPalette.cattail).frame(width: 9, height: 30)
                    Rectangle().fill(SwampPalette.reed).frame(width: 3, height: reed.height)
                }
                .rotationEffect(.degrees(reed.lean), anchor: .bottom)
                .offset(x: CGFloat(index) * 15 - 35)
            }
        }
    }
}
