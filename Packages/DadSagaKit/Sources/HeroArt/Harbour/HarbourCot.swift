import DesignSystem
import SwiftUI

/// His cot from above, with the loft over it (ADR-0136 §2). The gifts leave it one by one; what stays is a firm, flat
/// mattress with a fitted sheet that reaches the frame on every side, and nothing else (the card `q-w0-sleep-space`).
struct HarbourCot: View {
    let gifts: [HarbourStage.PlacedGift]
    /// How far down his hand presses the mattress, 0 to 1; `nil` without his hand. The mattress doesn't give.
    let press: Double?
    /// How far the teddy has come up behind the cot, 0 to 1.
    let peek: Double
    let hand: GameDad
    let gull: HarbourGull.Activity
    /// -1 to 1, for the gull.
    let beat: Double
    /// The gifts change place without floating there.
    let isResting: Bool

    private var loftGifts: Set<HarbourStage.Gift> { Set(gifts.filter { $0.spot == .loft }.map(\.gift)) }

    var body: some View {
        let inLoft = loftGifts
        ZStack {
            HarbourPicture {
                room
                loft(hasNest: inLoft.contains(.nest))
                teddy
                cot
                if let press { arm(press) }
            }
            // Over the edge of the picture too, while his finger has them.
            ForEach(gifts.sorted { $0.gift.layer < $1.gift.layer }, id: \.gift) { placed in
                let isUp = placed.spot == .loft
                HarbourGiftView(gift: placed.gift, isInCot: placed.spot == .cot)
                    .compositingGroup()
                    .shadow(color: .black.opacity(isUp ? 0 : 0.28), radius: placed.isHeld ? 9 : 2, y: placed.isHeld ? 12 : 2)
                    .scaleEffect(isUp ? placed.gift.loftScale : placed.isHeld ? 1.06 : 1)
                    // The gull has it now, under itself.
                    .opacity(isUp && placed.gift == .nest ? 0 : 1)
                    .position(placed.place(in: inLoft))
                    .animation(isResting ? nil : .easeInOut(duration: 0.75), value: isUp)
                    .animation(isResting ? nil : .easeInOut(duration: 0.4), value: inLoft)
                    .animation(isResting ? nil : .easeOut(duration: 0.18), value: placed.isHeld)
                    .zIndex(placed.isHeld ? 2 : isUp ? 1 : 0)
            }
        }
    }

    // MARK: The room

    private var room: some View {
        ZStack {
            LinearGradient(colors: [Color(rgb: 0x3B3566), Color(rgb: 0x54457C)], startPoint: .top, endPoint: .bottom)
            Rectangle().fill(LinearGradient(
                colors: [HarbourPalette.beamWood, HarbourPalette.pile], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: 390, height: 92).position(x: 195, y: 254)
            ForEach(0..<3) { index in
                Capsule().fill(.black.opacity(0.18)).frame(width: 390, height: 1.6).position(x: 195, y: 222 + CGFloat(index) * 30)
            }
            Rectangle().fill(Color(rgb: 0x2E2A52)).frame(width: 390, height: 7).position(x: 195, y: 206)
            HarbourWindow().position(x: 66, y: 62)
        }
    }

    /// A deep shelf under the ceiling, for what isn't for the cot.
    private func loft(hasNest: Bool) -> some View {
        ZStack {
            UnevenRoundedRectangle(topLeadingRadius: 12, topTrailingRadius: 12)
                .fill(LinearGradient(
                    colors: [Color(rgb: 0x211D42), Color(rgb: 0x312A58)], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 254, height: 58).position(x: 246, y: 35)
            RoundedRectangle(cornerRadius: 3)
                .fill(LinearGradient(colors: [GamePalette.woodLight, GamePalette.wood], startPoint: .top, endPoint: .bottom))
                .frame(width: 266, height: 8).position(x: 246, y: 67)
            ForEach([130.0, 362], id: \.self) { place in
                HeroTrapezoid(topRatio: 1.9).fill(GamePalette.woodShade).frame(width: 9, height: 14).position(x: place, y: 78)
            }
            HarbourGull(activity: gull, hasNest: hasNest, beat: beat).scaleEffect(0.86, anchor: .bottom)
                .frame(width: 1, height: 1).position(x: 330, y: hasNest ? 58 : 63)
        }
    }

    // MARK: The cot

    /// Behind the far rail, with its paws on it.
    private var teddy: some View {
        ArtView(node: HarbourTeddyArt.teddy(.hanging)).scaleEffect(0.92, anchor: .top).frame(width: 1, height: 1)
            .position(x: 236, y: 122 - 45 * peek)
            .opacity(peek > 0 ? 1 : 0)
    }

    private var cot: some View {
        ZStack {
            rail(width: 252, bars: 12, height: 32, wood: GamePalette.woodShade).position(x: 183, y: 131)
            // The sheet, tight to the frame all round.
            HeroTrapezoid(topRatio: 0.875)
                .fill(LinearGradient(colors: [GamePalette.sheetShade, GamePalette.sheet], startPoint: .top, endPoint: .bottom))
                .frame(width: 298, height: 98).position(x: 183, y: 194)
            Rectangle().fill(GamePalette.mattress).frame(width: 298, height: 8).position(x: 183, y: 246)
            side(-1)
            side(1)
            if peek > 0 { paws }
            rail(width: 306, bars: 14, height: 36, wood: GamePalette.wood).position(x: 183, y: 267)
            ForEach([29.0, 337], id: \.self) { place in
                Capsule().fill(LinearGradient(
                    colors: [GamePalette.woodLight, GamePalette.wood], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 11, height: 60).position(x: place, y: 265)
            }
        }
    }

    private func rail(width: CGFloat, bars: Int, height: CGFloat, wood: Color) -> some View {
        ZStack {
            HStack(spacing: 0) {
                ForEach(0..<bars, id: \.self) { _ in
                    Capsule().fill(wood).frame(width: 5).frame(maxWidth: .infinity)
                }
            }
            ForEach([-1.0, 1], id: \.self) { side in
                Capsule().fill(LinearGradient(
                    colors: [GamePalette.woodLight, GamePalette.wood], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: width + 4, height: 8).offset(y: side * height / 2)
            }
        }
        .frame(width: width, height: height)
    }

    private func side(_ side: CGFloat) -> some View {
        Capsule().fill(GamePalette.wood).frame(width: 9, height: 140)
            .rotationEffect(.degrees(side * -11)).position(x: 183 + side * 140, y: 180)
    }

    private var paws: some View {
        ForEach([-21.0, 21], id: \.self) { place in
            Ellipse().fill(HairTone.darkBlond.color).frame(width: 17, height: 14)
                .overlay { Ellipse().fill(HairTone.blond.color).padding(1) }
                .position(x: 236 + place, y: 122 - 8 * peek)
        }
        .opacity(min(1, peek * 1.6))
    }

    /// The dad's hand, flat in the middle. Short lines round it say the mattress answers: it stays where it is.
    private func arm(_ press: Double) -> some View {
        let width = hand.style.armWidth * 2.2
        return ZStack {
            Ellipse().fill(.black.opacity(0.1 + 0.12 * press)).frame(width: 50, height: 15).position(x: 168, y: 208)
            ForEach(0..<5) { index in
                let spot = Self.round[index]
                Capsule().fill(GamePalette.mattress).frame(width: 3.4, height: 10)
                    .rotationEffect(.degrees(spot.turn)).position(x: 166 + spot.place.x, y: 198 + spot.place.y)
            }
            .opacity(press)
            ArtView(node: .group("arm", [
                .shape("sleeve", .capsule, 230, width, hand.style.sleeve(hand.skin), x: 146),
                .shape("cuff", .capsule, 12, width + 3, .solid(hand.style.cuff), x: 34),
                .shape("palm", .ellipse, 32, 25, .solid(.skin(hand.skin, .base)), x: 14),
                .shape("finger.0", .capsule, 21, 7, .solid(.skin(hand.skin, .base)), x: -6, y: -8, rotation: .degrees(10)),
                .shape("finger.1", .capsule, 24, 7, .solid(.skin(hand.skin, .base)), x: -8, y: -2, rotation: .degrees(3)),
                .shape("finger.2", .capsule, 23, 7, .solid(.skin(hand.skin, .base)), x: -7, y: 4, rotation: .degrees(-5)),
                .shape("finger.3", .capsule, 18, 6.5, .solid(.skin(hand.skin, .base)), x: -3, y: 9.5, rotation: .degrees(-14)),
                .shape("thumb", .capsule, 9, 20, .solid(.skin(hand.skin, .shade)), x: 10, y: -13, rotation: .degrees(-38))
            ]))
            .rotationEffect(.degrees(-16))
            .frame(width: 1, height: 1)
            .position(x: 168, y: 190 + 12 * press)
        }
    }

    private static let round: [(place: CGPoint, turn: Double)] = [
        (CGPoint(x: -46, y: 2), -84), (CGPoint(x: -38, y: 22), -128), (CGPoint(x: -12, y: 33), -170),
        (CGPoint(x: 16, y: 32), 160), (CGPoint(x: -36, y: -18), -48)
    ]
}

private extension HarbourStage.Gift {
    /// The order they are drawn in, whatever order they come out in.
    var layer: Int { Self.allCases.firstIndex(of: self) ?? 0 }
}

private extension HarbourStage.PlacedGift {
    var isHeld: Bool { if case .finger = spot { true } else { false } }
}

/// The dusk through his window.
private struct HarbourWindow: View {
    var body: some View {
        ZStack {
            LinearGradient(colors: HarbourPalette.sky, startPoint: .top, endPoint: .bottom)
            Rectangle().fill(HarbourPalette.seaMiddle).frame(height: 22).offset(y: 28)
            HarbourLighthouse(glow: 0.5).scaleEffect(0.34).offset(x: 14, y: -7)
            Rectangle().fill(GamePalette.woodShade).frame(width: 4)
            Rectangle().fill(GamePalette.woodShade).frame(height: 4).offset(y: -4)
        }
        .frame(width: 70, height: 78)
        .clipShape(RoundedRectangle(cornerRadius: 8))
        .overlay { RoundedRectangle(cornerRadius: 8).strokeBorder(GamePalette.wood, lineWidth: 5) }
    }
}

/// The frame of a close-up: a card with round corners over the Harbour.
struct HarbourPicture<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        ZStack { content }
            .frame(width: GameStage.designSize.width, height: GameStage.designSize.height)
            .mask { RoundedRectangle(cornerRadius: 34).frame(width: 366, height: 292) }
    }
}
