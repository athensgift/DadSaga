import DesignSystem
import SwiftUI

/// The yard at one moment, from the back to the front: the goat and its puddle, the fence, the puddles, the two of them.
struct NoLandYardScene: View {
    let cast: NoLandCast
    let scene: NoLandStamping
    /// `nil` at rest.
    let time: TimeInterval?

    private typealias Yard = NoLandYard
    private var pose: HeroPose { time.map { HeroPose(time: $0) } ?? .rest }
    private func wave(_ seconds: Double) -> Double { time.map { GameMotion.wave($0 / seconds) } ?? 0 }

    var body: some View {
        ZStack {
            goatsSide
            NoLandFence()
            ForEach(Array(scene.puddles.enumerated()), id: \.offset) { index, puddle in
                let point = Yard.point(of: puddle.spot)
                NoLandPuddle(width: Self.width(puddle), fill: puddle.fill, hasLeaf: index == 1, time: time).position(point)
            }
            ForEach(Array(scene.prints.enumerated()), id: \.offset) { index, spot in
                // The oldest are nearly washed away.
                print(spot, index).opacity(min(1, Double(index + 1) / 10))
            }
            theTwo
            if let (index, part) = scene.calling, scene.puddles.indices.contains(index) {
                let width = Self.width(scene.puddles[index]) * (0.7 + 0.9 * part)
                Ellipse().stroke(.white.opacity(0.85 * (1 - part)), lineWidth: 3)
                    .frame(width: width, height: width * 0.32).position(Yard.point(of: scene.puddles[index].spot))
            }
            ForEach(scene.waters) { water in
                NoLandSplash(progress: water.progress, strength: water.strength).position(Yard.point(of: water.spot))
            }
            if case let .splashing(part, strength) = scene.pair, strength > 0 {
                NoLandSplash(progress: part, strength: strength).position(Yard.point(of: scene.child))
            }
        }
    }

    static func width(_ puddle: NoLandStamping.Puddle) -> Double {
        [1: 70.0, 2: 94, 3: 126][puddle.size, default: 94] * Yard.depth(puddle.spot.y)
    }

    /// Two toes that point apart.
    private func print(_ spot: NoLandYard.Spot, _ index: Int) -> some View {
        let point = Yard.point(of: spot), depth = Yard.depth(spot.y)
        return HStack(spacing: 4 * depth) {
            ForEach([-1.0, 1], id: \.self) { side in
                Capsule().fill(NoLandPalette.mudShade.opacity(0.45)).frame(width: 5 * depth, height: 9 * depth)
                    .rotationEffect(.degrees(side * 34))
                    .offset(y: (index.isMultiple(of: 2) ? side : -side) * 2.5)
            }
        }
        .scaleEffect(x: 1, y: 0.6)
        .position(point)
    }

    // MARK: The goat's side

    private var goatsSide: some View {
        let isGoingIn = if case .goingIn(let part) = scene.goat { part } else { 0.0 }
        // Up with all four hooves, and down in the middle of it.
        let hop = min(1, isGoingIn / 0.4)
        let across = Yard.goat.x + (Yard.goatsPuddle.x - Yard.goat.x) * hop
        return ZStack {
            shelter
            NoLandPuddle(width: 74, fill: scene.goatFill ?? (isGoingIn > 0.4 ? 0.25 : 1), hasLeaf: false, time: time)
                .position(Yard.goatsPuddle)
            ArtView(node: NoLandGoat.goat(goat)).scaleEffect(1.02)
                .position(x: across, y: Yard.goat.y + 2 - 46 * hop * (1 - hop) * 2)
            if isGoingIn > 0.4, scene.goatFill == nil {
                NoLandSplash(progress: (isGoingIn - 0.4) / 0.6, strength: 4).position(Yard.goatsPuddle)
            }
        }
    }

    private var shelter: some View {
        ZStack {
            Rectangle().fill(GamePalette.woodShade).frame(width: 66, height: 46).position(x: 240, y: 118)
            Rectangle().fill(Color(rgb: 0x5B4330)).frame(width: 52, height: 38).position(x: 240, y: 122)
            Capsule().fill(GamePalette.wood).frame(width: 84, height: 9).position(x: 240, y: 93)
        }
    }

    private var goat: NoLandGoat.Pose {
        var goat = NoLandGoat.Pose(hat: true)
        goat.jaw = time == nil ? 0.5 : wave(0.8)
        switch scene.goat {
        case .watching: goat.look = ArtVector(x: -0.6, y: 0.5)
        case .wet(let part):
            goat.isWet = true
            goat.shake = part < 1 ? wave(0.16) * 16 * (1 - part) : 0
            goat.look = ArtVector(x: -0.6, y: 0.5)
        case .goingIn(let part):
            goat.isWet = true
            goat.isInTheAir = part > 0.02 && part < 0.4
            goat.look = ArtVector(x: 0, y: part < 0.4 ? -0.6 : 0.3)
        }
        return goat
    }

    // MARK: The two of them

    private var isSplashing: Bool { if case .splashing = scene.pair { true } else { false } }

    private var theTwo: some View {
        let ground = Yard.point(of: scene.child)
        let scale = 1.48 * scene.figures * Yard.depth(scene.child.y)
        // He is on the side with more room.
        let across = scene.across ?? (scene.child.x < 0.5 ? 1.0 : -1), side = across < 0 ? -1.0 : 1
        let hop = if case .hopping(let part) = scene.pair { 4 * part * (1 - part) } else { 0.0 }
        let step = if case .walking(let steps) = scene.pair { abs(GameMotion.wave(steps / 2)) } else { 0.0 }
        let bend = if case .bending(let part) = scene.pair { part } else { 0.0 }
        let lift = (18 * scene.jump * hop + 4 * step) * scale
        let childScale = NoLandChildArt.scale(cast)
        let hand = NoLandChildArt.heldHand(cast, stance, side: side)
        let dadCentre = CGPoint(x: ground.x + across * 47 * scale, y: ground.y - 69 * scale - 3)
        let dadsHand = ArtVector(
            x: (hand.x * childScale * scale + ground.x - dadCentre.x) / scale + side * 3,
            y: (hand.y * childScale * (1 - 0.1 * bend) * scale + ground.y - dadCentre.y) / scale
                - Self.bodyHeight(cast.dad)
        )
        var still = pose
        still.bob = 0
        return ZStack {
            ForEach([false, true], id: \.self) { isDad in
                // Smaller while they are up.
                Ellipse().fill(.black.opacity(0.14))
                    .frame(width: (isDad ? 54 : 36) * scale * (1 - 0.3 * hop), height: 9 * scale * (1 - 0.3 * hop))
                    .position(x: ground.x + (isDad ? across * 47 : 0) * scale, y: ground.y)
            }
            ArtView(node: withoutShadow(NoLandDadArt.inTheYard(
                cast.dad, hand: dadsHand, isOnRight: side > 0, isSplashing: isSplashing, pose: still
            )))
            .scaleEffect(x: scale, y: scale * (1 - 0.07 * bend), anchor: .init(x: 0.5, y: 0.5))
            .offset(y: 5 * bend * scale)
            .position(x: dadCentre.x, y: dadCentre.y - lift * 0.7)
            ArtView(node: NoLandChildArt.child(cast, child(side, hand), wearing: outfit, idle: still))
                .scaleEffect(x: scale, y: scale * (1 - 0.1 * bend))
                .position(x: ground.x, y: ground.y - lift)
        }
    }

    /// Where his body stands in his figure (`HeroFigureArt.figure`), with Super Dad's hover.
    static func bodyHeight(_ dad: GameDad) -> Double { dad.style == .hero ? 6 : 12 }

    /// The figure's own is in its middle, and he stands beside the child.
    private func withoutShadow(_ figure: ArtNode) -> ArtNode {
        var figure = figure
        figure.content = .group(figure.children.filter { $0.part != "shadow" })
        return figure
    }

    private var outfit: NoLandChildArt.Outfit {
        NoLandChildArt.Outfit(coat: scene.coat, boots: scene.boots, hasBucket: true)
    }

    private var stance: NoLandChildArt.Stance { isSplashing ? .splashing : .standing }

    /// One hand round his finger, all the time.
    private func child(_ side: Double, _ hand: ArtVector) -> NoLandChildArt.Pose {
        var child = NoLandChildArt.Pose(stance: stance)
        if side > 0 { child.right = hand } else { child.left = hand }
        switch scene.pair {
        case .standing:
            // The other hand out in the rain, palm up, and now and then its face.
            let free = ArtVector(x: -side * 25, y: hand.y + 4)
            if side > 0 { child.left = free } else { child.right = free }
            child.look = wave(7) > 0.2 ? ArtVector(x: 0, y: -1) : ArtVector(x: -side * 0.8, y: 0.3)
        case .walking: child.look = ArtVector(x: 0, y: 0.4)
        case .bending: child.look = ArtVector(x: side * 0.7, y: -0.3)
        case .hopping: child.isLaughing = true
        case .splashing:
            child.isLaughing = true
            child.hasShutEyes = true
        }
        return child
    }
}

// MARK: - The place and the water

private struct NoLandFence: View {
    var body: some View {
        ZStack {
            ForEach(-14..<28, id: \.self) { index in
                let x = 8.0 + Double(index) * 30
                UnevenRoundedRectangle(topLeadingRadius: 4, topTrailingRadius: 4).fill(NoLandPalette.fence)
                    .frame(width: 8, height: 34).position(x: x, y: NoLandYard.fence)
            }
            ForEach([-7.0, 8], id: \.self) { height in
                Rectangle().fill(NoLandPalette.fence).frame(width: 1300, height: 5).position(x: 195, y: NoLandYard.fence + height)
                Rectangle().fill(NoLandPalette.fenceShade.opacity(0.6)).frame(width: 1300, height: 1.4)
                    .position(x: 195, y: NoLandYard.fence + height + 2.6)
            }
        }
    }
}

/// Flat on the ground, never deep: it shrinks with every splash and leaves mud.
struct NoLandPuddle: View {
    let width, fill: Double
    let hasLeaf: Bool
    let time: TimeInterval?

    var body: some View {
        let share = 0.35 + 0.65 * fill
        ZStack {
            Ellipse().fill(NoLandPalette.mud).frame(width: width * 1.12, height: width * 0.36)
            Ellipse().fill(NoLandPalette.mudShade.opacity(0.5)).frame(width: width * 0.8, height: width * 0.2)
            if fill > 0 {
                Ellipse().fill(LinearGradient(
                    colors: [NoLandPalette.waterLight, NoLandPalette.water], startPoint: .top, endPoint: .bottom
                ))
                .overlay { Ellipse().strokeBorder(NoLandPalette.waterShade.opacity(0.7), lineWidth: 1.2) }
                .frame(width: width * share, height: width * 0.3 * share)
                // The rain in it.
                ForEach(0..<3, id: \.self) { index in
                    let turn = time.map { GameMotion.cycle($0 / 1.3 + Double(index) * 0.37) } ?? 0.5
                    Ellipse().stroke(NoLandPalette.rain.opacity(0.85 * (1 - turn)), lineWidth: 1.1)
                        .frame(width: 26 * turn * share, height: 8 * turn * share)
                        .offset(x: [-0.24, 0.2, 0.02][index] * width * share, y: [0.02, -0.04, 0.06][index] * width * share)
                }
                if hasLeaf {
                    Ellipse().fill(Color(rgb: 0xC98B2B)).frame(width: 13, height: 6).rotationEffect(.degrees(-18))
                        .offset(x: width * 0.2 * share, y: 1)
                }
            }
        }
    }
}

/// Water in the air, small and pale: it never covers the picture, so nothing flashes (WCAG 2.3.1).
struct NoLandSplash: View {
    let progress: Double
    /// From 1 to 4, the goat's.
    let strength: Int

    var body: some View {
        Canvas { context, size in
            let reach = [1: 62.0, 2: 80, 3: 104, 4: 118][strength, default: 80], count = 9 + strength * 7
            let middle = CGPoint(x: size.width / 2, y: size.height - 40)
            for index in 0..<count {
                // Numbers that look like chance and are the same every time.
                let across = Double((index * 37) % 97) / 48 - 1, speed = 0.55 + Double((index * 61) % 89) / 198
                let height = 4 * progress * (1 - progress) * reach * speed * (1.25 - 0.5 * abs(across))
                let drop = 2.2 + Double((index * 29) % 7) * 0.55
                let place = CGPoint(x: middle.x + across * reach * (0.25 + progress * 0.95), y: middle.y - height + progress * 6)
                context.fill(Path(ellipseIn: CGRect(
                    x: place.x - drop, y: place.y - drop * 1.25, width: drop * 2, height: drop * 2.5
                )), with: .color((index.isMultiple(of: 3) ? NoLandPalette.waterShade : NoLandPalette.waterLight)
                    .opacity(progress > 0.8 ? (1 - progress) * 5 : 0.95)))
            }
            let ring = CGSize(width: reach * (0.5 + progress), height: reach * (0.5 + progress) * 0.28)
            context.stroke(Path(ellipseIn: CGRect(
                x: middle.x - ring.width / 2, y: middle.y - ring.height / 2, width: ring.width, height: ring.height
            )), with: .color(NoLandPalette.rain.opacity(0.8 * (1 - progress))), lineWidth: 2)
        }
        .frame(width: 320, height: 240)
        .offset(y: -80)
        .allowsHitTesting(false)
    }
}
