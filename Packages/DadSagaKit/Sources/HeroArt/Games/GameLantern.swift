import SwiftUI

/// A lamp on its pole, always lit. Its place is the lamp's centre: the pole stands under it.
struct GameLantern: View {
    /// 0 to 1.
    let flicker: Double

    var body: some View {
        ZStack {
            Rectangle().fill(GamePalette.plankLine).frame(width: 4, height: 150).offset(y: 73)
            Circle()
                .fill(RadialGradient(
                    colors: [GamePalette.glow.opacity(0.42 + flicker * 0.12), .clear], center: .center, startRadius: 4,
                    endRadius: 95
                ))
                .frame(width: 190)
            RoundedRectangle(cornerRadius: 7).fill(GamePalette.lampGlass)
                .overlay { RoundedRectangle(cornerRadius: 7).stroke(GamePalette.plankLine, lineWidth: 3) }
                .frame(width: 20, height: 28)
        }
    }
}
