import DesignSystem
import SwiftUI

/// The back seat of the harbour taxi, from its rear window (ADR-0136 §2): the front seats and the windscreen are ahead, and
/// the car seat faces us, so backwards, with its back to the front of the car (the card `q-w0-car-seat`).
struct HarbourSeat: View {
    /// Where the top of the teddy's head is when it sits in the seat, and how large the teddy is here.
    nonisolated static let teddy = CGPoint(x: 195, y: 119)
    static let scale = HarbourTeddyMotion.size
    private static let shoulders: CGFloat = 178
    private static let buckle = CGPoint(x: 195, y: 219)

    let passenger: HarbourStage.Passenger
    /// 0 with the harness open, 1 buckled.
    let closed: Double
    /// In his hand, over the seat.
    let carried: HarbourStage.Hold?
    let onSeated: () -> Void
    let isResting: Bool
    /// -1 to 1, for the gull.
    let beat: Double

    var body: some View {
        ZStack {
            HarbourPicture {
                cabin
                shell
                switch passenger {
                case .teddy(let lean): seated(lean: lean)
                case .gull:
                    harness
                    HarbourGull(activity: .watching, beat: beat).scaleEffect(1.5, anchor: .bottom).frame(width: 1, height: 1)
                        .position(x: 201, y: 232)
                case .nobody: harness
                }
                if passenger != .gull {
                    // It has taken the seat beside it, and looks ahead.
                    HarbourGullFromBehind(look: beat).scaleEffect(1.12, anchor: .bottom).frame(width: 1, height: 1)
                        .position(x: 322, y: 266)
                }
                backrest
            }
            if let carried {
                HarbourCarriedTeddy(
                    start: Self.start(carried), support: Self.support(carried), isResting: isResting, onDown: onSeated
                )
            }
        }
    }

    private static func support(_ hold: HarbourStage.Hold) -> HarbourTeddyMotion.Support {
        switch hold {
        case .finger(let finger): .finger(finger)
        case .seat: .seat(teddy)
        }
    }

    /// Picked up out of the seat when the finger is on it there, and already in his hand when it is above it.
    private static func start(_ hold: HarbourStage.Hold) -> HarbourTeddyMotion {
        if case .finger(let finger) = hold, finger.y < teddy.y { return HarbourTeddyMotion(hangingFrom: finger) }
        return HarbourTeddyMotion(sittingAt: teddy)
    }

    // MARK: The taxi

    private var cabin: some View {
        ZStack {
            LinearGradient(colors: [Color(rgb: 0x2A2648), Color(rgb: 0x3D3560)], startPoint: .top, endPoint: .bottom)
            windscreen
            // The dashboard, with the wheel on the left.
            UnevenRoundedRectangle(topLeadingRadius: 26, topTrailingRadius: 26).fill(Color(rgb: 0x1E1B36))
                .frame(width: 350, height: 60).position(x: 195, y: 104)
            // Ahead of the driver's seat, and wider than it, so it shows which way the taxi goes.
            Circle().stroke(Color(rgb: 0x8A82B5), lineWidth: 7).frame(width: 100).position(x: 88, y: 88)
            ForEach([88.0, 302], id: \.self) { place in
                frontSeat.position(x: place, y: 132)
            }
            driversCap.position(x: 88, y: 37)
            // Room for feet between the front seats and the bench.
            Rectangle().fill(LinearGradient(
                colors: [Color(rgb: 0x1B1830).opacity(0), Color(rgb: 0x1B1830)], startPoint: .top, endPoint: .bottom
            ))
            .frame(width: 390, height: 34).position(x: 195, y: 212)
            // The bench the car seat stands on.
            RoundedRectangle(cornerRadius: 18)
                .fill(LinearGradient(
                    colors: [Color(rgb: 0x6B618F), Color(rgb: 0x4D4573)], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 380, height: 74).position(x: 195, y: 263)
            ForEach([76.0, 314], id: \.self) { place in
                Capsule().fill(.black.opacity(0.18)).frame(width: 3, height: 60)
                    .position(x: place - (place < 195 ? -50 : 50), y: 250)
            }
        }
    }

    private var windscreen: some View {
        ZStack {
            LinearGradient(colors: HarbourPalette.sky, startPoint: .top, endPoint: .bottom)
            Rectangle().fill(HarbourPalette.seaMiddle).frame(height: 18).offset(y: 34)
            HarbourLighthouse(glow: 0.5).scaleEffect(0.42).offset(x: 26, y: -10)
        }
        .frame(width: 318, height: 86)
        .clipShape(HeroTrapezoid(topRatio: 0.86))
        .overlay(alignment: .top) {
            // The mirror, and the driver's lucky anchor.
            VStack(spacing: 0) {
                Capsule().fill(Color(rgb: 0x1E1B36)).frame(width: 64, height: 15)
                    .overlay { Capsule().fill(Color(rgb: 0x8A7FB0)).padding(3) }
                Rectangle().fill(Color(rgb: 0x1E1B36)).frame(width: 1.5, height: 9)
                Circle().stroke(HarbourPalette.yellow, lineWidth: 2).frame(width: 6)
                Rectangle().fill(HarbourPalette.yellow).frame(width: 2, height: 10)
                Circle().trim(from: 0, to: 0.5).stroke(HarbourPalette.yellow, style: StrokeStyle(lineWidth: 2, lineCap: .round))
                    .frame(width: 13).offset(y: -9)
            }
            .padding(.top, 6)
        }
        .position(x: 195, y: 45)
    }

    /// From behind, with the taxi's band of squares.
    private var frontSeat: some View {
        ZStack {
            ForEach([-12.0, 12], id: \.self) { place in
                Rectangle().fill(Color(rgb: 0xA9A3C4)).frame(width: 4, height: 20).offset(x: place, y: -58)
            }
            RoundedRectangle(cornerRadius: 13).fill(Color(rgb: 0x575080)).frame(width: 58, height: 31).offset(y: -75)
            RoundedRectangle(cornerRadius: 24)
                .fill(LinearGradient(
                    colors: [Color(rgb: 0x5F578A), Color(rgb: 0x443D69)], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 112, height: 150).offset(y: 24)
            VStack(spacing: 0) {
                ForEach(0..<2) { row in
                    HStack(spacing: 0) {
                        ForEach(0..<12) { column in
                            Rectangle().fill((row + column).isMultiple(of: 2) ? HarbourPalette.yellow : Color(rgb: 0x231F3D))
                        }
                    }
                }
            }
            .frame(width: 112, height: 17).offset(y: -18)
            // The pocket on its back, with a map in it.
            RoundedRectangle(cornerRadius: 2).fill(Color(rgb: 0xE9DFC6)).frame(width: 25, height: 30)
                .rotationEffect(.degrees(-7)).offset(x: -18, y: 19)
            UnevenRoundedRectangle(bottomLeadingRadius: 10, bottomTrailingRadius: 10).fill(Color(rgb: 0x3B345D))
                .frame(width: 88, height: 34).offset(y: 41)
            Rectangle().fill(Color(rgb: 0x6F669B)).frame(width: 88, height: 3).offset(y: 25)
        }
    }

    /// Left on the headrest while they rehearse.
    private var driversCap: some View {
        ZStack {
            Ellipse().fill(Color(rgb: 0x2B4A7A)).frame(width: 62, height: 24).offset(y: -7)
            UnevenRoundedRectangle(bottomLeadingRadius: 6, bottomTrailingRadius: 6).fill(Color(rgb: 0x1C3158))
                .frame(width: 48, height: 13).offset(y: 3)
            Rectangle().fill(HarbourPalette.yellow).frame(width: 48, height: 3).offset(y: 3)
        }
    }

    /// The top of the bench's own back, nearest to us.
    private var backrest: some View {
        ZStack {
            ForEach([62.0, 328], id: \.self) { place in
                RoundedRectangle(cornerRadius: 12).fill(Color(rgb: 0x7C71A3)).frame(width: 66, height: 30)
                    .position(x: place, y: 273)
            }
            UnevenRoundedRectangle(topLeadingRadius: 20, topTrailingRadius: 20)
                .fill(LinearGradient(
                    colors: [Color(rgb: 0x7C71A3), Color(rgb: 0x5A5183)], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 380, height: 40).position(x: 195, y: 294)
        }
    }

    // MARK: The car seat

    private var shell: some View {
        ZStack {
            // Its base, with the window that says it is fixed.
            RoundedRectangle(cornerRadius: 9).fill(Color(rgb: 0x23203A)).frame(width: 136, height: 30).position(x: 195, y: 262)
            UnevenRoundedRectangle(topLeadingRadius: 64, bottomLeadingRadius: 46, bottomTrailingRadius: 46, topTrailingRadius: 64)
                .fill(LinearGradient(
                    colors: [HarbourPalette.hull, HarbourPalette.hullShade], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 152, height: 182).position(x: 195, y: 172)
            UnevenRoundedRectangle(topLeadingRadius: 54, bottomLeadingRadius: 38, bottomTrailingRadius: 38, topTrailingRadius: 54)
                .fill(LinearGradient(
                    colors: [Color(rgb: 0xD9E7EC), Color(rgb: 0xA9C3CE)], startPoint: .top, endPoint: .bottom
                ))
                .frame(width: 130, height: 163).position(x: 195, y: 172)
            // Its sides, by the head and by the hips.
            ForEach([-1.0, 1], id: \.self) { side in
                Capsule().fill(Color(rgb: 0x8FB0BE)).frame(width: 21, height: 76)
                    .rotationEffect(.degrees(side * 4)).position(x: 195 + side * 51, y: 142)
                Capsule().fill(Color(rgb: 0x2E3142)).frame(width: 13, height: 4).position(x: 195 + side * 18, y: Self.shoulders)
            }
            Ellipse().fill(Color(rgb: 0xBFD3DB)).frame(width: 96, height: 34).position(x: 195, y: 234)
            // The base's window: green once the seat is fixed to the car.
            RoundedRectangle(cornerRadius: 3).fill(Color(rgb: 0x5AD08A)).frame(width: 20, height: 7).position(x: 195, y: 268)
        }
    }

    /// By its hips, over the ends of the straps that come from there.
    private var hipSides: some View {
        ForEach([-1.0, 1], id: \.self) { side in
            Capsule().fill(Color(rgb: 0x8FB0BE)).frame(width: 20, height: 60)
                .rotationEffect(.degrees(side * -10)).position(x: 195 + side * 53, y: 213)
        }
    }

    private func seated(lean: Double) -> some View {
        var pose = HarbourTeddyPose.sitting
        pose.body = lean * 0.6
        pose.head = lean
        // Out of the straps' way.
        pose.arms = .init(left: lean + 19, right: lean - 19)
        pose.legs = .init(left: lean * 0.3, right: lean * 0.3)
        return ZStack {
            teddy(pose, .withoutArms)
            harness
            // Its arms are out, over the straps.
            teddy(pose, .arms)
        }
    }

    private func teddy(_ pose: HarbourTeddyPose, _ layer: HarbourTeddyArt.Layer) -> some View {
        ArtView(node: HarbourTeddyArt.teddy(pose, layer)).scaleEffect(Self.scale).frame(width: 1, height: 1)
            // It leans about its seat, not about its head.
            .position(x: Self.teddy.x + pose.head * 1.1, y: Self.teddy.y + abs(pose.head) * 0.12)
    }

    // MARK: The harness

    /// Five straps and one buckle: from the slots at its shoulders, from its hips, and from between its legs. Closed, they
    /// lie flat and straight on it, with no slack.
    private var harness: some View {
        let strap = Color(rgb: 0x2E3142)
        return ZStack {
            Capsule().fill(strap).frame(width: 9, height: 20).position(x: Self.buckle.x, y: Self.buckle.y + 12)
            ForEach([-1.0, 1], id: \.self) { side in
                let slot = CGPoint(x: 195 + side * 18, y: Self.shoulders - 5)
                let open = CGPoint(x: 195 + side * 47, y: 205), shut = CGPoint(x: 195 + side * 6, y: Self.buckle.y - 5)
                let tongue = CGPoint(x: open.x + (shut.x - open.x) * closed, y: open.y + (shut.y - open.y) * closed)
                HarbourStrap(from: slot, end: tongue, slack: 14 * side * (1 - closed))
                    .stroke(strap, style: StrokeStyle(lineWidth: 8, lineCap: .round))
                // A soft pad where it passes the shoulder.
                HarbourStrap(from: slot, end: tongue, slack: 14 * side * (1 - closed))
                    .trim(from: 0.08, to: 0.48)
                    .stroke(HarbourPalette.red, style: StrokeStyle(lineWidth: 11, lineCap: .round))
                HarbourStrap(from: CGPoint(x: 195 + side * 54, y: 214), end: tongue, slack: 0)
                    .stroke(strap, style: StrokeStyle(lineWidth: 8, lineCap: .round))
                RoundedRectangle(cornerRadius: 2.5).fill(HarbourPalette.featherShade).frame(width: 11, height: 12)
                    .position(tongue)
            }
            buckle
            hipSides
        }
    }

    private var buckle: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 5).fill(Color(rgb: 0x1D1B26)).frame(width: 25, height: 23)
            RoundedRectangle(cornerRadius: 3).fill(HarbourPalette.red).frame(width: 16, height: 12).offset(y: 2)
            RoundedRectangle(cornerRadius: 7).stroke(GamePalette.glow, lineWidth: 2.5).frame(width: 30, height: 28)
                .opacity(isShut ? 1 : 0)
            Image(systemName: "checkmark").font(.system(size: 8.5, weight: .black)).foregroundStyle(.white)
                .offset(y: 2).opacity(isShut ? 1 : 0)
        }
        .position(Self.buckle)
    }

    private var isShut: Bool { closed >= 1 }
}

/// The teddy under his finger, over everything. It keeps its own motion and moves it with every frame of the screen: the
/// game's ticks are too few for it, and no rule reads a swing.
struct HarbourCarriedTeddy: View {
    let support: HarbourTeddyMotion.Support
    let isResting: Bool
    let onDown: () -> Void
    @State private var motion: HarbourTeddyMotion

    init(
        start: HarbourTeddyMotion, support: HarbourTeddyMotion.Support, isResting: Bool, onDown: @escaping () -> Void
    ) {
        self.support = support
        self.isResting = isResting
        self.onDown = onDown
        _motion = State(initialValue: start)
    }

    var body: some View {
        TimelineView(.animation) { timeline in
            drawing.onChange(of: timeline.date) { last, now in
                motion.advance(seconds: now.timeIntervalSince(last), support, isResting: isResting)
            }
        }
        .onChange(of: motion.isDown) { _, isDown in
            if isDown { onDown() }
        }
        .onAppear {
            // In the seat from the start, such as after a fade of Reduce Motion: nothing is left to wait for.
            if motion.isDown, case .seat = support { onDown() }
        }
    }

    private var drawing: some View {
        ArtView(node: HarbourTeddyArt.teddy(motion.pose))
            .compositingGroup()
            .shadow(color: .black.opacity(0.28), radius: 7, y: 9)
            .scaleEffect(HarbourSeat.scale)
            .frame(width: 1, height: 1)
            .position(motion.place)
    }
}

private struct HarbourStrap: Shape {
    let from: CGPoint
    let end: CGPoint
    /// How far it hangs to the side.
    let slack: CGFloat

    func path(in rect: CGRect) -> Path {
        Path { path in
            path.move(to: from)
            path.addQuadCurve(
                to: end, control: CGPoint(x: (from.x + end.x) / 2 + slack, y: (from.y + end.y) / 2 - abs(slack) * 0.4)
            )
        }
    }
}
