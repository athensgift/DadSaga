import DesignSystem
import SwiftUI

/// The pier at dusk, at one moment: whoever is on it, and what is on the water behind it.
struct HarbourPierScene: View {
    let dad: GameDad
    let picture: HarbourStage.Picture
    let lamps: Int
    let gullHasNest: Bool
    let time: TimeInterval
    let pose: HeroPose
    let isResting: Bool

    var body: some View {
        ZStack {
            HarbourLighthouse(glow: 0.5 + GameMotion.wave(time / 6) * 0.5).position(HarbourStage.lamp)
            ZStack {
                if case let .lamp(beam, answered) = picture { signals(beam: beam, answered: answered).transition(.opacity) }
            }
            .animation(.easeInOut(duration: 0.8), value: isSignalling)
            if let pulled { boat(pulled: pulled) }
            HarbourPier()
            ForEach(0..<HarbourStage.lampCount, id: \.self) { index in
                HarbourLamp(isLit: index < lamps, flicker: 0.5 + GameMotion.wave(time / 3.1 + Double(index) * 0.3) * 0.5)
                    .position(Self.lampPlaces[index])
            }
            if case .sea(let isHoldingClose) = picture { readyForTheNight(isHoldingClose: isHoldingClose) }
            if pulled != nil { HarbourCoil().position(x: 62, y: 218) }
            figure
            if isSinging { notes }
            HarbourPost().position(x: 348, y: 254)
            HarbourGull(activity: gull, hasNest: gullHasNest, beat: GameMotion.wave(time / (gull == .singing ? 1.6 : 4)))
                .frame(width: 1, height: 1).position(x: 348, y: 254)
            if gull == .asleep { sleep }
        }
    }

    private static let lampPlaces = [
        CGPoint(x: 18, y: 52), CGPoint(x: 177, y: 52), CGPoint(x: 258, y: 52), CGPoint(x: 366, y: 52)
    ]

    private var gull: HarbourGull.Activity {
        switch picture {
        case .singing(gullJoins: true): .singing
        case .sea: .asleep
        default: .watching
        }
    }

    private var isSinging: Bool { if case .singing = picture { true } else { false } }
    private var isSignalling: Bool { if case .lamp = picture { true } else { false } }

    /// How near the boat is; `nil` when this picture has none.
    private var pulled: Double? {
        switch picture {
        case .crate(let pulled, _): min(1, max(0, pulled))
        case .waiting, .singing: 1
        default: nil
        }
    }

    private static let figureScale = 286 / CGFloat(HeroFigureArt.canvas.height)
    private static let figurePlace = CGPoint(x: 94, y: 78)

    private var figure: some View {
        let size = HeroFigure.designSize
        return ArtView(node: drawnDad)
            .frame(width: size.width, height: size.height)
            .scaleEffect(Self.figureScale)
            .position(Self.figurePlace)
    }

    private var drawnDad: ArtNode {
        switch picture {
        case let .crate(pulled, lid) where lid <= 0:
            HarbourDadArt.pulling(dad, hauled: pulled * Double(HarbourStage.armLengths), pose: pose)
        case .crate, .sea(isHoldingClose: false):
            HarbourDadArt.standing(dad, pose: pose)
        case .sea(isHoldingClose: true):
            HarbourDadArt.holding(dad, teddy: dangling, isHugging: true, pose: pose)
        default:
            HarbourDadArt.holding(dad, teddy: dangling, pose: pose)
        }
    }

    /// Its legs over his arm, swinging a little after him.
    private var dangling: HarbourTeddyPose {
        let sway = isResting ? 0 : 5 * GameMotion.wave(time / 3.9 - 0.12)
        return HarbourTeddyPose(arms: .init(left: sway, right: sway * 0.8), legs: .init(left: sway * 1.5, right: sway * 1.2))
    }

    // MARK: The boat and its rope

    private func boat(pulled: Double) -> some View {
        // Nearer, so larger; it comes round the end of the pier's shade.
        let size = 0.36 + 0.64 * pulled
        let bob = GameMotion.wave(time / 4.2) * 1.6 * size
        let place = CGPoint(x: 296 + 6 * pulled, y: 101 + 66 * pulled + bob)
        let turn = GameMotion.wave(time / 5.3 + 0.2) * 1.2
        let cargo: HarbourCrateBoat.Cargo = if case .crate(_, let lid) = picture {
            .crate(lid: min(1, max(0, lid)))
        } else {
            .empty
        }
        return ZStack {
            rope(from: CGPoint(x: place.x + HarbourCrateBoat.bow.x * size, y: place.y + HarbourCrateBoat.bow.y * size),
                 pulled: pulled)
            Ellipse().fill(HarbourPalette.seaDeep.opacity(0.4)).frame(width: 108 * size, height: 14 * size)
                .position(x: place.x, y: place.y + 9 * size)
            HarbourCrateBoat(cargo: cargo).frame(width: 1, height: 1).rotationEffect(.degrees(turn)).scaleEffect(size)
                .position(place)
                // Out of the mist.
                .opacity(0.45 + 0.55 * min(1, pulled * 2))
        }
    }

    /// From the bow to his hands, or over the pier's edge to its coil once the boat is in.
    private func rope(from bow: CGPoint, pulled: Double) -> some View {
        var end = CGPoint(x: 70, y: 214)
        var slack: CGFloat = 4
        if case .crate(_, let lid) = picture, lid <= 0 {
            let hand = HarbourDadArt.ropeEnd(dad, hauled: pulled * Double(HarbourStage.armLengths), pose: pose)
            end = CGPoint(
                x: Self.figurePlace.x + hand.x * Self.figureScale, y: Self.figurePlace.y + hand.y * Self.figureScale
            )
            slack = 16 - 10 * pulled
        }
        let path = Path { path in
            path.move(to: bow)
            path.addQuadCurve(to: end, control: CGPoint(x: (bow.x + end.x) / 2, y: (bow.y + end.y) / 2 + slack))
        }
        return ZStack {
            path.stroke(HarbourPalette.ropeShade, style: StrokeStyle(lineWidth: 5, lineCap: .round))
            path.stroke(HarbourPalette.rope, style: StrokeStyle(lineWidth: 3, lineCap: .round))
        }
    }

    // MARK: The lamp

    private func signals(beam: Double, answered: Set<HarbourBoat>) -> some View {
        let turn = HarbourStage.beamSweep.from + (HarbourStage.beamSweep.to - HarbourStage.beamSweep.from) * min(1, max(0, beam))
        return ZStack {
            HarbourBeam().frame(width: 1, height: 1).rotationEffect(.degrees(turn)).position(HarbourStage.lamp)
            ForEach(HarbourBoat.allCases, id: \.self) { boat in
                HarbourAnsweringBoat(
                    boat: boat, glow: answered.contains(boat) ? 1 : 0,
                    drift: isResting ? 0 : GameMotion.wave(time / 3.7 + boat.beam)
                )
                .animation(.easeInOut(duration: 1.4), value: answered.contains(boat))
                .frame(width: 1, height: 1)
                .scaleEffect(boat.size)
                .position(x: boat.place.x, y: boat.place.y + GameMotion.wave(time / 4.4 + boat.beam) * 1.2)
            }
        }
    }

    // MARK: The end

    private func readyForTheNight(isHoldingClose: Bool) -> some View {
        ZStack {
            Ellipse().fill(.black.opacity(0.22)).frame(width: 178, height: 18).position(x: 290, y: 211)
            HarbourCotFromItsSide().position(x: 290, y: 156)
            HarbourCrate(lid: 0, hasTeddy: true).scaleEffect(0.82).position(x: 173, y: 200)
            if !isHoldingClose {
                // Beside him, its legs over the crate's edge.
                let sway = isResting ? 0 : 4 * GameMotion.wave(time / 4.3)
                ArtView(node: HarbourTeddyArt.teddy(HarbourTeddyPose(
                    legs: .init(left: sway, right: -sway * 0.7), sit: 1
                )))
                .scaleEffect(0.78).frame(width: 1, height: 1).position(x: 173, y: 108)
            }
        }
    }

    // MARK: What can be heard, drawn

    private var notes: some View {
        ForEach(0..<3) { index in
            let rise = isResting ? Double(index + 1) / 4 : GameMotion.cycle(time / 3.6 + Double(index) / 3)
            Image(systemName: index == 1 ? "music.quarternote.3" : "music.note")
                .font(.system(size: 17, weight: .bold))
                .foregroundStyle(GamePalette.lampGlass)
                .opacity(4 * rise * (1 - rise))
                .position(x: 146 + rise * 30 + CGFloat(index) * 5, y: 60 - rise * 80)
        }
    }

    private var sleep: some View {
        ForEach(0..<2) { index in
            let drift = isResting ? 0 : GameMotion.wave(time / 4 + Double(index) / 3) * 2
            Image(systemName: "zzz")
                .font(.system(size: 14 - CGFloat(index) * 4, weight: .black))
                .foregroundStyle(.white.opacity(0.85 - Double(index) * 0.15))
                .position(x: 376 - CGFloat(index) * 14, y: 196 + CGFloat(index) * 13 + drift)
        }
    }
}

/// One of the pier's lamps, coming on slowly.
private struct HarbourLamp: View {
    let isLit: Bool
    let flicker: Double

    var body: some View {
        GameLantern(flicker: flicker, light: isLit ? 1 : 0)
            .animation(.easeInOut(duration: 1.6), value: isLit)
            .scaleEffect(0.84)
            .frame(width: 1, height: 1)
    }
}
