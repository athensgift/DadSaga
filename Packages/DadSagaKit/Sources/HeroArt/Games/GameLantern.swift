import SwiftUI

/// A lamp on its pole. Its place is the lamp's centre: the pole stands under it.
@Animatable
struct GameLantern: View {
    /// 0 to 1.
    @AnimatableIgnored var flicker: Double
    /// 0 unlit, 1 lit: it comes on slowly, between the two.
    var light = 1.0

    var body: some View {
        ZStack {
            Rectangle().fill(GamePalette.plankLine).frame(width: 4, height: 150).offset(y: 73)
            Circle()
                .fill(RadialGradient(
                    // Falling off faster than a straight line, so it has no edge on a bright sky either.
                    stops: [(0, 1), (0.3, 0.58), (0.6, 0.2), (0.82, 0.05), (1, 0)].map { place, share in
                        .init(color: GamePalette.glow.opacity((0.5 + flicker * 0.14) * light * share), location: place)
                    },
                    center: .center, startRadius: 4, endRadius: 95
                ))
                .frame(width: 190)
            RoundedRectangle(cornerRadius: 7).fill(GamePalette.lampGlassUnlit)
                .overlay { RoundedRectangle(cornerRadius: 7).fill(GamePalette.lampGlass).opacity(light) }
                .overlay { RoundedRectangle(cornerRadius: 7).stroke(GamePalette.plankLine, lineWidth: 3) }
                .frame(width: 20, height: 28)
        }
    }
}
