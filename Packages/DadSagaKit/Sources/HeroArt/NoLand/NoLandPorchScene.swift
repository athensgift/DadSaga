import DesignSystem
import SwiftUI

/// The porch close up, from the back to the front: the goat behind the rail, the dad on his knees, the child on the step.
struct NoLandPorchScene: View {
    let cast: NoLandCast
    let dressing: NoLandDressing
    /// `nil` at rest.
    let time: TimeInterval?

    private typealias Porch = NoLandPorch
    private var pose: HeroPose { time.map { HeroPose(time: $0) } ?? .rest }
    /// A wave once every `seconds`, and 0 at rest.
    private func wave(_ seconds: Double) -> Double { time.map { GameMotion.wave($0 / seconds) } ?? 0 }

    var body: some View {
        ZStack {
            // It goes round behind them: gone on one side, there on the other.
            ZStack {
                figure(NoLandGoat.goat(goat), scale: 1.35).position(x: goatPlace, y: 218)
                    .id(goatHasHat)
                    .transition(.opacity)
            }
            .animation(.easeInOut(duration: 0.5), value: goatHasHat)
            NoLandPorchBack()
            figure(dad, scale: Porch.figures).position(Porch.dad)
            NoLandPorchFloor()
            if dressing.isOver { dryingThings }
            figure(child, scale: Porch.figures).position(x: 195, y: Porch.edge + 3 + leaving * Porch.down)
            ForEach(dressing.pieces, id: \.piece) { placed in
                if placed.place != .goat { piece(placed) }
            }
        }
    }

    private func figure(_ node: ArtNode, scale: Double) -> some View { ArtView(node: node).scaleEffect(scale) }

    private var leaving: Double { if case .leaving(let part) = dressing.child { part } else { 0 } }

    // MARK: The pieces

    private func piece(_ placed: NoLandDressing.Placed) -> some View {
        let place = point(of: placed)
        let isHeld = if case .finger = placed.place { true } else { false }
        return ArtView(node: NoLandPieceArt.piece(placed.piece))
            .rotationEffect(.degrees(isHeld ? 5 * wave(0.8) : placed.place == .arm ? 12 : 0))
            .scaleEffect(Porch.figures * (isHeld ? 1.12 : 1))
            .shadow(color: .black.opacity(isHeld ? 0.25 : 0), radius: 4, y: 5)
            .position(place)
            .animation(isHeld || time == nil ? nil : .easeOut(duration: 0.25), value: place)
            .zIndex(isHeld ? 1 : 0)
    }

    private func point(of placed: NoLandDressing.Placed) -> CGPoint {
        switch placed.place {
        case .home(let order): return Porch.home(placed.piece, order: order)
        case .hand(let hand):
            return inHand(placed.piece, hand)
        // A little over the finger, to be seen.
        case .finger(let point):
            let place = if case .refusing = dressing.child { Porch.stopped(point) } else { point }
            return CGPoint(x: place.x, y: place.y - 16)
        case .arm: return CGPoint(x: Porch.arm.x, y: Porch.arm.y)
        case .goat: return .zero
        }
    }

    /// On his open palm, or on the child's own hand as it tries a boot for a glove.
    private func inHand(_ piece: NoLandPiece, _ hand: NoLandDressing.Hand) -> CGPoint {
        let palm = Porch.hand(hand)
        if case let .choosing(.onHand, wanted, part) = dressing.child, wanted == hand, part > 0.5 {
            return CGPoint(x: palm.x + (hand == .left ? 34 : -34), y: palm.y - 14)
        }
        return CGPoint(x: palm.x, y: palm.y - 17)
    }

    // MARK: The dad

    private var dad: ArtNode {
        func fromHim(_ point: CGPoint) -> ArtVector {
            ArtVector(x: (point.x - Porch.dad.x) / Porch.figures, y: (point.y - Porch.dad.y) / Porch.figures)
        }
        var left = fromHim(Porch.hand(.left)), right = fromHim(Porch.hand(.right))
        // With nothing to hold out yet, they wait lower, open.
        left.y += wave(3) * 0.6
        right.y -= wave(3) * 0.6
        let low = ArtVector(x: -26, y: 40)
        if dressing.isOver {
            left = low
            right = ArtVector(x: -low.x, y: low.y)
        } else if leaving > 0 {
            // One finger for the child's hand.
            let part = min(1, leaving * 4), finger = fromHim(Porch.together)
            left = ArtVector(x: left.x + (low.x - left.x) * part, y: left.y + (low.y - left.y) * part)
            right = ArtVector(x: right.x + (finger.x - right.x) * part, y: right.y + (finger.y - right.y) * part)
        }
        // At what his finger carries.
        let carried = dressing.pieces.compactMap { if case .finger(let point) = $0.place { point.x } else { nil } }.first
        return NoLandDadArt.kneeling(
            cast.dad, left: left, right: right, look: carried.map { min(2, max(-2, ($0 - 195) / 60)) } ?? 0,
            isTowelled: dressing.isOver, pose: pose
        )
    }

    // MARK: The goat

    private var goatHasHat: Bool { dressing.pieces.contains { $0.place == .goat } }

    private var goatPlace: Double { goatHasHat ? 52 : 351 }

    private var goat: NoLandGoat.Pose {
        var goat = NoLandGoat.Pose()
        if goatHasHat || dressing.isOver {
            goat.hat = goatHasHat && !dressing.isOver
            goat.pompom = dressing.isOver
            goat.isWet = dressing.isOver
            goat.jaw = time == nil ? 0.5 : wave(0.7)
            return goat
        }
        switch dressing.goat {
        case .stares: goat.look = ArtVector(x: -0.7, y: 0)
        case .sniffs:
            goat.look = ArtVector(x: 0.6, y: 0.9)
            goat.jaw = wave(0.5) * 0.4
        case .licksRain:
            goat.look = ArtVector(x: 0, y: -1)
            goat.isLicking = time == nil || wave(1.6) > 0
        }
        return goat
    }

    // MARK: The child

    private var child: ArtNode {
        let outfit = NoLandChildArt.Outfit(
            coat: dressing.coat, boots: dressing.boots, hasBucket: dressing.hasBucket && !dressing.isOver
        )
        return NoLandChildArt.child(
            cast, NoLandChildActs(cast: cast, time: time).pose(dressing.child, boots: dressing.boots.count), wearing: outfit,
            idle: pose
        )
    }

    // MARK: The end

    /// Upside down by the door, the bucket too, so that nothing collects water (ADR-0143 §5), and the coat on its peg.
    private var dryingThings: some View {
        ZStack {
            figure(NoLandPieceArt.coat(dressing.coat, size: ArtSize(width: 32, height: 34)), scale: 1.5).position(x: 30, y: 116)
            ForEach(Array(dressing.boots.enumerated()), id: \.offset) { index, boots in
                figure(NoLandPieceArt.boot(boots, toe: index == 0 ? -1 : 1), scale: Porch.figures)
                    .rotationEffect(.degrees(180))
                    .position(x: 46 + Double(index) * 34, y: 244)
            }
            figure(NoLandPieceArt.bucket(width: 21), scale: Porch.figures).position(x: 338, y: 276)
        }
    }
}

/// The rail behind them, the posts with a peg each, and nothing over their heads but sky.
private struct NoLandPorchBack: View {
    var body: some View {
        ZStack {
            // Wider than the canvas, for a wide screen.
            ForEach(-14..<28, id: \.self) { index in
                let x = 14.0 + Double(index) * 28
                RoundedRectangle(cornerRadius: 3).fill(NoLandPalette.fence).frame(width: 11, height: 66).position(x: x, y: 206)
                Rectangle().fill(NoLandPalette.fenceShade.opacity(0.5)).frame(width: 2, height: 62).position(x: x + 4.5, y: 206)
            }
            RoundedRectangle(cornerRadius: 3).fill(GamePalette.woodLight).frame(width: 1200, height: 10)
                .position(x: 195, y: NoLandPorch.rail)
            Rectangle().fill(NoLandPalette.fenceShade).frame(width: 1200, height: 2)
                .position(x: 195, y: NoLandPorch.rail + 5)
            ForEach([6.0, 384], id: \.self) { x in
                Rectangle().fill(GamePalette.wood).frame(width: 18, height: 1000).position(x: x, y: -254)
                Rectangle().fill(GamePalette.woodShade.opacity(0.5)).frame(width: 4, height: 1000).position(x: x + 7, y: -254)
                Capsule().fill(GamePalette.woodShade).frame(width: 20, height: 6).position(x: x < 100 ? 20 : 370, y: 82)
            }
        }
    }
}

/// The floor's planks with the one low step in front, the rack and the beach things.
private struct NoLandPorchFloor: View {
    var body: some View {
        ZStack {
            Rectangle().fill(GamePalette.woodLight).frame(width: 1200, height: 26).position(x: 195, y: NoLandPorch.edge - 13)
            Rectangle().fill(GamePalette.woodShade.opacity(0.35)).frame(width: 1200, height: 1.5).position(x: 195, y: 228)
            Rectangle().fill(GamePalette.wood).frame(width: 1200, height: 12).position(x: 195, y: NoLandPorch.edge + 6)
            Rectangle().fill(GamePalette.woodShade).frame(width: 1200, height: 3).position(x: 195, y: NoLandPorch.edge + 12)
            // The grass they will go down to.
            Rectangle().fill(NoLandPalette.grassNear).frame(width: 1200, height: 60).position(x: 195, y: NoLandPorch.edge + 43)
            Rectangle().fill(.black.opacity(0.12)).frame(width: 1200, height: 7).position(x: 195, y: NoLandPorch.edge + 17)
            // The rack.
            RoundedRectangle(cornerRadius: 3).fill(GamePalette.woodShade).frame(width: 134, height: 8).position(x: 69, y: 281)
            ForEach([8.0, 130], id: \.self) { x in
                Rectangle().fill(GamePalette.woodShade).frame(width: 6, height: 22).position(x: x, y: 290)
            }
            spade.position(x: 374, y: 262)
            duck.position(x: 300, y: 282)
        }
    }

    private var spade: some View {
        ZStack {
            Capsule().fill(Color(rgb: 0xC2410C)).frame(width: 4, height: 34).offset(y: -8)
            Capsule().fill(Color(rgb: 0xC2410C)).frame(width: 14, height: 4).offset(y: -25)
            UnevenRoundedRectangle(bottomLeadingRadius: 8, bottomTrailingRadius: 8).fill(Color(rgb: 0x0E9AA7))
                .frame(width: 15, height: 18).offset(y: 14)
        }
    }

    private var duck: some View {
        ZStack {
            Ellipse().fill(Color(rgb: 0xFBBF24)).frame(width: 24, height: 14).offset(y: 4)
            Circle().fill(Color(rgb: 0xFBBF24)).frame(width: 13, height: 13).offset(x: -6, y: -6)
            Capsule().fill(Color(rgb: 0xC2410C)).frame(width: 7, height: 3.5).offset(x: -14, y: -5)
            Circle().fill(Color(rgb: 0x1D1B26)).frame(width: 2.2, height: 2.2).offset(x: -8, y: -8)
        }
    }
}
