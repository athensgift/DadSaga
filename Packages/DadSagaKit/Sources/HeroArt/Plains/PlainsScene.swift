import DesignSystem
import SwiftUI

/// The lawn at one moment, from the back to the front.
struct PlainsScene: View {
    let cast: PlainsCast
    let moment: PlainsMoment
    /// `nil` at rest.
    let time: TimeInterval?

    private var play: PlainsPlay { PlainsPlay(cast: cast, moment: moment, time: time) }
    private var idle: HeroPose { time.map { HeroPose(time: $0) } ?? .rest }

    var body: some View {
        let play = play
        ZStack {
            PlainsGrass(dew: moment.dew, hand: play.partedAt).equatable()
            PlainsBench()
            // Behind them on the lawn, in front of them from the bench.
            if moment.act.isAtBench {
                atTheBench(play)
                if let hedgehog = moment.hedgehog { self.hedgehog(hedgehog) }
            } else {
                if let hedgehog = moment.hedgehog { self.hedgehog(hedgehog) }
                onTheLawn(play)
            }
        }
    }

    // MARK: On the lawn

    @ViewBuilder
    private func onTheLawn(_ play: PlainsPlay) -> some View {
        whatTheyLeave
        if play.hasLap { lap(play) }
        if let shadow = play.shadow { self.shadow(shadow, play) }
        if moment.way == .blanket { blanket(at: play.child) }
        if let find = play.inTheGrass { ArtView(node: find).position(.zero) }
        if play.childIsInFront {
            hands(play)
            child(play)
        } else {
            child(play)
            hands(play)
        }
        if let ant = play.ant { self.ant(ant) }
        ForEach(Array(play.splashes.enumerated()), id: \.offset) { _, splash in
            PlainsSplash(progress: splash.progress).position(splash.point)
        }
        if let things = play.things { ArtView(node: things).position(.zero) }
    }

    /// The blanket they started from, and two pairs of shoes, a big one and a small one.
    private var whatTheyLeave: some View {
        let start = PlainsLawn.point(of: moment.start)
        return ZStack {
            if moment.way != .blanket { blanket(at: moment.start) }
            ArtView(node: PlainsThings.shoes(cast.dad.style.shoes, size: 0.95)).position(start.moved(x: -103, y: 4))
            ArtView(node: PlainsThings.shoes(.ink(.leather), size: 0.6)).position(start.moved(x: 97, y: 8))
        }
    }

    private func blanket(at spot: PlainsLawn.Spot) -> some View {
        PlainsBlanket().scaleEffect(PlainsLawn.scale(at: spot.y)).position(PlainsLawn.point(of: spot).moved(y: 2))
    }

    /// One way of sitting, standing or holding a hand melts into the next, rather than change in one frame.
    private static let change = Animation.easeInOut(duration: 0.2)

    private func child(_ play: PlainsPlay) -> some View {
        let pose = play.childPose, stance = pose.stance.number
        return ZStack {
            Ellipse().fill(PlainsPalette.shade.opacity(play.sitsOnBlanket ? 0.12 : 0.2))
                .frame(width: 66 * play.childScale, height: 15 * play.childScale)
                .position(play.childPoint.moved(x: 6 * play.childScale, y: 1))
            ArtView(node: PlainsChildArt.child(cast, pose, idle: idle)).scaleEffect(play.childScale)
                .position(play.childPoint).id(stance).transition(.opacity)
            // Over its feet, and under his hand.
            if play.hasGrassInFront {
                PlainsGrass(dew: moment.dew, hand: play.partedAt, inFrontOf: play.child).equatable()
                    .mask { Ellipse().frame(width: PlainsGrass.front.width * play.depth, height: PlainsGrass.front.height)
                        .position(play.childPoint.moved(y: 14)) }
            }
        }
        .animation(Self.change, value: stance)
    }

    private func hands(_ play: PlainsPlay) -> some View {
        let hands = play.hands
        return ZStack {
            ForEach(Array(hands.enumerated()), id: \.offset) { _, hand in
                ArtView(node: PlainsHandArt.hand(
                    cast.dad, hand.shape, isLeft: hand.isLeft, degrees: hand.degrees, holding: hand.held
                ))
                .scaleEffect(hand.scale).position(hand.point).id(hand.shape).transition(.opacity)
            }
        }
        .animation(Self.change, value: hands.map(\.shape))
    }

    /// His own knee in the corner, with the pocket everything sharp or chewable goes into.
    private func lap(_ play: PlainsPlay) -> some View {
        ArtView(node: PlainsPocketArt.lap(cast.dad, holding: play.pocketed))
            .scaleEffect(x: play.isPocketLeft ? -1 : 1).position(play.pocket)
    }

    private func shadow(_ shadow: PlainsPlay.Hand, _ play: PlainsPlay) -> some View {
        Rectangle().fill(PlainsPalette.shade.opacity(0.42))
            .mask {
                ArtView(node: PlainsHandArt.hand(cast.dad, .open, isLeft: shadow.isLeft, degrees: shadow.degrees, hasArm: false))
                    .scaleEffect(x: shadow.scale * 1.1, y: shadow.scale * 0.62).position(shadow.point)
            }
            .blur(radius: 0.8)
    }

    private func ant(_ ant: PlainsPlay.Ant) -> some View {
        ZStack {
            ant.bridge.path.stroke(PlainsPalette.trodden, style: StrokeStyle(lineWidth: 6.5, lineCap: .round))
            ant.bridge.path.stroke(PlainsPalette.bare[2], style: StrokeStyle(lineWidth: 4.5, lineCap: .round))
            ArtView(node: PlainsThings.ant(stride: ant.stride)).scaleEffect(x: ant.goesRight ? 1.1 : -1.1, y: 1.1)
                .rotationEffect(.degrees(ant.tilt)).position(ant.point)
        }
    }

    // MARK: At the bench

    private func atTheBench(_ play: PlainsPlay) -> some View {
        let middle = PlainsLawn.point(of: PlainsLawn.bench)
        return ZStack {
            // Where the morning began: still there.
            whatTheyLeave
            if moment.way == .blanket { blanket(at: PlainsLawn.bench.moved(x: 0.02, y: -0.06)) }
            ArtView(node: PlainsBenchArt.bench(cast, play.atBench, stands: moment.way == .twoFeet, pose: idle))
                .scaleEffect(PlainsPlay.unit * PlainsLawn.scale(at: PlainsLawn.bench.y))
                .position(x: middle.x - 24, y: middle.y - 70)
        }
    }

    // MARK: The hedgehog

    /// Straight across, out of the child's reach: behind them at a find, in front of them on the bench.
    private func hedgehog(_ part: Double) -> some View {
        let isAtBench = moment.act.isAtBench
        let way = min(1, max(0, part))
        let spot = PlainsLawn.Spot(x: -0.4 + way * 1.8, y: isAtBench ? 0.36 : 0.71)
        // One glance, in the middle of the bench's morning only.
        let glance = isAtBench ? max(0, 1 - abs(way - 0.5) / 0.14) * 1.6 : 0
        let scale = PlainsLawn.scale(at: spot.y) * 1.25
        // On a wide screen the lawn goes on past where it starts: it comes out of the dew there, and goes back into it.
        let shown = min(1, min(way, 1 - way) / 0.06)
        return ZStack {
            Ellipse().fill(PlainsPalette.shade.opacity(0.2)).frame(width: 46, height: 7).offset(y: 0.5)
            ArtView(node: PlainsThings.hedgehog(stride: way * 26, glance: glance))
        }
        .compositingGroup().opacity(shown)
        .scaleEffect(scale).position(PlainsLawn.point(of: spot))
    }
}

/// Drops thrown up from the grass, `progress` of their way out.
private struct PlainsSplash: View {
    let progress: Double

    var body: some View {
        ZStack {
            ForEach(0..<9) { index in
                let way = (Double(index) - 4) / 4, high = [20.0, 34, 26, 15][index % 4]
                Circle().fill(PlainsPalette.dew).frame(width: index.isMultiple(of: 3) ? 5 : 3.5)
                    .overlay { Circle().stroke(PlainsPalette.skyTop, lineWidth: 0.8) }
                    .offset(x: way * 26 * progress, y: -2.4 * high * (1 - way * way * 0.5) * progress * (1.15 - progress))
            }
        }
        .opacity(progress < 0.7 ? 1 : (1 - progress) / 0.3)
    }
}

extension CGPoint {
    func moved(x across: CGFloat = 0, y down: CGFloat = 0) -> CGPoint { CGPoint(x: x + across, y: y + down) }
}
