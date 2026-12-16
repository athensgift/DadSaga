import DesignSystem
import SwiftUI

/// His cot from above, and beside it the loft with its ladder (ADR-0136 §2). The gifts leave the cot one by one; what stays
/// is a firm, flat mattress low inside its bars, with a fitted sheet that reaches the frame on every side, and nothing else
/// (the card `q-w0-sleep-space`). Nothing stands or hangs over it either: what is up there could fall in.
struct HarbourCot: View {
    /// The cot is described larger than it is here, and stands left of the middle.
    nonisolated static let scale = 0.84
    /// Where the gull stands, at the foot of the ladder, and where it moves into the nest.
    nonisolated static let gull = CGPoint(x: 327, y: 285)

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
        let inCot = HarbourStage.Gift.places(in: gifts.map(\.gift))
        ZStack {
            HarbourPicture {
                room
                loft
                Self.atTheCot {
                    teddy
                    inside
                }
                HarbourGull(activity: gull, hasNest: inLoft.contains(.nest), beat: beat).scaleEffect(0.86, anchor: .bottom)
                    .frame(width: 1, height: 1).position(Self.gull)
            }
            HarbourPicture {
                Self.atTheCot {
                    front
                    if let press { arm(press) }
                }
            }
            .zIndex(1)
            // Over the edge of the picture too, while his finger has them.
            ForEach(gifts.sorted { $0.gift.layer < $1.gift.layer }, id: \.gift) { placed in
                let isUp = placed.spot == .loft
                HarbourGiftView(gift: placed.gift, isInCot: placed.spot == .cot)
                    .compositingGroup()
                    .shadow(color: .black.opacity(isUp ? 0 : 0.28), radius: placed.isHeld ? 9 : 2, y: placed.isHeld ? 12 : 2)
                    .scaleEffect(isUp ? placed.gift.loftScale : Self.scale * (placed.isHeld ? 1.06 : 1))
                    // The gull has it now, under itself.
                    .opacity(isUp && placed.gift == .nest ? 0 : 1)
                    .position(placed.place(inCot: inCot, loft: inLoft))
                    .animation(isResting ? nil : .easeInOut(duration: 0.75), value: isUp)
                    .animation(isResting ? nil : .easeInOut(duration: 0.4), value: inLoft)
                    .animation(isResting ? nil : .easeOut(duration: 0.18), value: placed.isHeld)
                    // In the cot they lie behind its front bars.
                    .zIndex(placed.isHeld ? 3 : isUp ? 2 : 0)
            }
        }
    }

    /// Where something at `place` in the cot's own description is in the picture.
    nonisolated static func place(_ place: CGPoint) -> CGPoint {
        CGPoint(x: 151 + (place.x - 183) * scale, y: 294 + (place.y - 294) * scale)
    }

    private static func atTheCot(@ViewBuilder _ content: () -> some View) -> some View {
        let size = GameStage.designSize
        return ZStack { content() }
            .frame(width: size.width, height: size.height)
            .scaleEffect(scale, anchor: UnitPoint(x: 183 / size.width, y: 294 / size.height))
            .offset(x: 151 - 183)
    }

    // MARK: The room

    private var room: some View {
        ZStack {
            LinearGradient(colors: [Color(rgb: 0x3B3566), Color(rgb: 0x54457C)], startPoint: .top, endPoint: .bottom)
            // Painted on the wall, so nothing can come down: no picture, no shelf and no window by the cot.
            ForEach(0..<15) { index in
                let row = index / 5
                HarbourPaintedBoat().opacity(0.3)
                    .position(x: 42 + CGFloat(index % 5) * 54 + (row == 1 ? 26 : 0), y: 34 + CGFloat(row) * 44)
            }
            Rectangle().fill(LinearGradient(
                colors: [HarbourPalette.beamWood, HarbourPalette.pile], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: 390, height: 92).position(x: 195, y: 254)
            ForEach(0..<3) { index in
                Capsule().fill(.black.opacity(0.18)).frame(width: 390, height: 1.6).position(x: 195, y: 222 + CGFloat(index) * 30)
            }
            Rectangle().fill(Color(rgb: 0x2E2A52)).frame(width: 390, height: 7).position(x: 195, y: 206)
        }
    }

    /// For what isn't for the cot: up a ladder, beside it and never over it.
    private var loft: some View {
        ZStack {
            Rectangle()
                .fill(LinearGradient(
                    colors: [Color(rgb: 0x211D42), Color(rgb: 0x312A58)], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 96, height: 106).position(x: 334, y: 55)
            ladder
            Rectangle().fill(wood).frame(width: 100, height: 8).position(x: 334, y: HarbourStage.Gift.loftFloor + 4)
            Rectangle().fill(GamePalette.woodShade).frame(width: 6, height: 106).position(x: 287, y: 57)
        }
    }

    private var ladder: some View {
        ZStack {
            ForEach(0..<8) { index in
                Capsule().fill(GamePalette.wood).frame(width: 34, height: 5).position(x: 338, y: 126 + CGFloat(index) * 22)
            }
            ForEach([320.0, 356], id: \.self) { place in
                Capsule().fill(wood).frame(width: 6, height: 184).position(x: place, y: 202)
            }
        }
    }

    private let wood = LinearGradient(colors: [GamePalette.woodLight, GamePalette.wood], startPoint: .top, endPoint: .bottom)

    // MARK: The cot

    /// Behind the far rail, with its paws on it.
    private var teddy: some View {
        ArtView(node: HarbourTeddyArt.teddy(.hanging)).scaleEffect(0.92, anchor: .top).frame(width: 1, height: 1)
            .position(x: 236, y: 112 - 45 * peek)
            .opacity(peek > 0 ? 1 : 0)
    }

    /// All of it but the bars nearest to us.
    private var inside: some View {
        ZStack {
            rail(width: 252, bars: 12, height: 42, wood: GamePalette.woodShade).position(x: 183, y: 126)
            side(-1)
            side(1)
            // The sheet, tight to the frame all round. It is level: its near edge is as deep under the rail as its far one, and
            // it is of one colour, since light on one end only lifts that end.
            HeroTrapezoid(topRatio: 0.85).fill(GamePalette.sheet)
                .overlay { HeroTrapezoid(topRatio: 0.85).stroke(GamePalette.sheetShade, lineWidth: 12) }
                .clipShape(HeroTrapezoid(topRatio: 0.85))
                .frame(width: 304, height: 126).position(x: 183, y: 209)
            Rectangle().fill(GamePalette.mattress).frame(width: 304, height: 8).position(x: 183, y: 276)
            if peek > 0 { paws }
        }
    }

    /// The near bars, with the mattress low behind them.
    private var front: some View {
        ZStack {
            rail(width: 306, bars: 14, height: 62, wood: GamePalette.wood).position(x: 183, y: 256)
            // The posts end level with the rail.
            ForEach([29.0, 337], id: \.self) { place in
                RoundedRectangle(cornerRadius: 4).fill(wood).frame(width: 11, height: 73).position(x: place, y: 257.5)
            }
        }
    }

    private func rail(width: CGFloat, bars: Int, height: CGFloat, wood bar: Color) -> some View {
        ZStack {
            HStack(spacing: 0) {
                ForEach(0..<bars, id: \.self) { _ in
                    Capsule().fill(bar).frame(width: 5).frame(maxWidth: .infinity)
                }
            }
            ForEach([-1.0, 1], id: \.self) { side in
                Capsule().fill(wood).frame(width: width + 4, height: 8).offset(y: side * height / 2)
            }
        }
        .frame(width: width, height: height)
    }

    /// A side: its rail from the far corner to the near post, and its bars down to the mattress.
    private func side(_ side: CGFloat) -> some View {
        let far = CGPoint(x: 183 + side * 127, y: 105), near = CGPoint(x: 183 + side * 154, y: 225)
        return ZStack {
            Path { path in
                for step in 1..<8 {
                    let way = CGFloat(step) / 8
                    let top = CGPoint(x: far.x + (near.x - far.x) * way, y: far.y + (near.y - far.y) * way)
                    path.move(to: top)
                    path.addLine(to: CGPoint(x: top.x - side * 2, y: top.y + 42 + 6 * way))
                }
            }
            .stroke(GamePalette.woodShade, style: StrokeStyle(lineWidth: 4.5, lineCap: .round))
            Path { path in
                path.move(to: far)
                path.addLine(to: near)
            }
            .stroke(GamePalette.wood, style: StrokeStyle(lineWidth: 9, lineCap: .round))
        }
    }

    private var paws: some View {
        ForEach([-21.0, 21], id: \.self) { place in
            Ellipse().fill(HairTone.darkBlond.color).frame(width: 17, height: 14)
                .overlay { Ellipse().fill(HairTone.blond.color).padding(1) }
                .position(x: 236 + place, y: 112 - 8 * peek)
        }
        .opacity(min(1, peek * 1.6))
    }

    /// The dad's hand, flat in the middle, from over the near rail. Short lines round it say the mattress answers: it stays
    /// where it is, without a dip.
    private func arm(_ press: Double) -> some View {
        let width = hand.style.armWidth * 2.2
        return ZStack {
            Ellipse().fill(.black.opacity(0.13)).frame(width: 42, height: 14).position(x: 180, y: 196)
            ZStack {
                ForEach(0..<5) { index in
                    let spot = Self.round[index]
                    Capsule().fill(GamePalette.mattress).frame(width: 3.4, height: 10)
                        .rotationEffect(.degrees(spot.turn)).offset(x: spot.place.x, y: spot.place.y)
                }
            }
            .rotationEffect(.degrees(74))
            .position(x: 176, y: 184)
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
            .rotationEffect(.degrees(58))
            .frame(width: 1, height: 1)
            .position(x: 176, y: 168 + 14 * press)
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

/// A small boat of the wall's pattern.
private struct HarbourPaintedBoat: View {
    var body: some View {
        ZStack {
            HeroTrapezoid(topRatio: 1.7).fill(Color(rgb: 0x8A7FB0)).frame(width: 17, height: 6).offset(y: 8)
            HeroTrapezoid(topRatio: 0).fill(Color(rgb: 0xB7AEDB)).frame(width: 14, height: 14).offset(x: 1, y: -3)
        }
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
