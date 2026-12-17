import DesignSystem
import SwiftUI

/// The child's room at night, with the child in its bed, the dad on the rug and the toys at the light (ADR-0144 §5), fitted
/// into the room it is given. It stands on `WhyBackdrop`, which is its wall and its floor.
public struct WhyStage: View {
    private let cast: WhyCast
    private let picture: WhyPicture
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    public init(cast: WhyCast, picture: WhyPicture) {
        self.cast = cast
        self.picture = picture
    }

    public var body: some View {
        GeometryReader { proxy in
            let size = proxy.size
            ZStack {
                WhyLayer(layer: .back, picture: picture, size: size).equatable()
                living { child(in: size, idle: $0) }
                WhyLayer(layer: .front, picture: picture, size: size).equatable()
                arm(in: size)
                WhyLayer(layer: .rug, picture: picture, size: size).equatable()
                living { dad(in: size, idle: $0) }
                WhyLayer(layer: .over, picture: picture, size: size).equatable()
            }
            .frame(width: size.width, height: size.height)
            // The light and the dark go on past its sides and its top, and end at its bottom edge.
            .mask(alignment: .bottom) {
                let beyond = WhyLayer.reach(in: size)
                Rectangle().frame(width: size.width + 2 * beyond, height: size.height + beyond)
            }
        }
        .environment(\.colorScheme, .dark)
    }

    /// The two of them breathe and blink by themselves. Nothing else of the picture is drawn again for that.
    private func living(@ViewBuilder _ figure: @escaping (HeroPose) -> some View) -> some View {
        let isResting = reduceMotion || isStill
        return TimelineView(.animation(minimumInterval: 1 / 30, paused: isResting)) { context in
            figure(isResting ? .rest : HeroPose(time: context.date.timeIntervalSinceReferenceDate))
        }
    }

    // MARK: The child and the dad

    private static let childScale = 1.38
    /// Its seat, against the pillow.
    private static let childSeat = CGPoint(x: 112, y: 272)
    /// How far it comes to the table, and the degrees it leans.
    private static let reach = (across: 66.0, turn: 13.0)

    private var seat: CGPoint {
        CGPoint(x: Self.childSeat.x + Self.reach.across * picture.lean, y: Self.childSeat.y)
    }

    private func child(in size: CGSize, idle: HeroPose) -> some View {
        let head = CGPoint(x: seat.x, y: seat.y + WhyChildArt.head.y * Self.childScale)
        // With nothing to look at it looks at him.
        let gaze = picture.gaze ?? CGPoint(x: 330, y: 330)
        let look = ArtVector(x: limited((gaze.x - head.x) / 110), y: limited((gaze.y - head.y) / 90))
        return figure(
            WhyChildArt.child(cast, look: look, isReaching: isReaching, idle: idle), at: seat,
            scale: Self.childScale, turn: Self.reach.turn * picture.lean, in: size
        )
    }

    private func limited(_ value: Double) -> Double { min(1, max(-1, value)) }

    /// It has one right arm: the one in its lap, or the one that is out.
    private var isReaching: Bool { picture.hand != nil && picture.lean > 0.12 }

    @ViewBuilder
    private func arm(in size: CGSize) -> some View {
        if isReaching, let hand = picture.hand {
            let scale = Self.childScale
            // As its body turns about its seat, its shoulder goes to the table and a little down.
            let shoulder = CGPoint(
                x: seat.x + (WhyChildArt.shoulder.x + 4.5 * picture.lean) * scale,
                y: seat.y + (WhyChildArt.shoulder.y + 3 * picture.lean) * scale
            )
            let reach = ArtVector(x: (hand.x - shoulder.x) / scale, y: (hand.y - shoulder.y) / scale)
            let arm = figure(WhyChildArt.reaching(cast, to: reach), at: shoulder, scale: scale, turn: 0, in: size)
            arm.overlay { shade(in: size).mask { arm } }
        }
    }

    /// The dark its arm comes out of, as `WhyScene` has it over the bed: the table and what stands on it are nearer the light.
    private func shade(in size: CGSize) -> some View {
        let room = WhyRoom.scale(in: size)
        func across(_ x: Double) -> Double { size.width > 0 ? 0.5 + (x - WhyRoom.width / 2) * room / size.width : 0 }
        return LinearGradient(
            colors: [WhyPalette.night.opacity(picture.dark), WhyPalette.night.opacity(0)],
            startPoint: UnitPoint(x: across(190), y: 0), endPoint: UnitPoint(x: across(290), y: 0)
        )
    }

    private static let dadScale = 1.15
    /// The middle of his drawing. The picture ends at his waist.
    private static let dadPlace = CGPoint(x: 386, y: 350)

    private func dad(in size: CGSize, idle: HeroPose) -> some View {
        var pose = idle
        pose.pump = 0
        // He watches what is in his hand, and otherwise the child.
        let held = picture.items.first { $0.place == .hand }
        pose.look = held.map { limited(($0.foot.x - Self.dadPlace.x) / 120) * 1.5 } ?? -1.4
        return figure(GameDadArt.withFreeHands(cast.dad, pose: pose), at: Self.dadPlace, scale: Self.dadScale, turn: 0, in: size)
    }

    /// A figure with its zero at `place` in the room.
    private func figure(_ node: ArtNode, at place: CGPoint, scale: Double, turn: Double, in size: CGSize) -> some View {
        let room = WhyRoom.scale(in: size)
        return ArtView(node: node)
            .frame(width: 1, height: 1)
            .rotationEffect(.degrees(turn))
            .scaleEffect(scale * room)
            .position(
                x: size.width / 2 + (place.x - WhyRoom.width / 2) * room, y: size.height + (place.y - WhyRoom.height) * room
            )
    }
}

/// One of the picture's canvases. It is drawn again only when the picture changes, and not as the figures breathe.
private struct WhyLayer: View, Equatable {
    enum Layer { case back, front, rug, over }

    let layer: Layer
    let picture: WhyPicture
    let size: CGSize

    /// How far the light and the dark reach past the picture's own room. The lamplight ends there by itself.
    static func reach(in size: CGSize) -> CGFloat { max(220, 296 * WhyRoom.scale(in: size)) }

    private var beyond: CGFloat {
        switch layer {
        case .back, .front: Self.reach(in: size)
        case .rug: 0
        // For the ring round the window, near its top edge.
        case .over: 60
        }
    }

    var body: some View {
        let scale = WhyRoom.scale(in: size)
        return Canvas { context, whole in
            // The room stands on the bottom edge of the picture, in the middle of its width.
            context.translateBy(x: whole.width / 2, y: whole.height - beyond)
            context.scaleBy(x: scale, y: scale)
            context.translateBy(x: -WhyRoom.width / 2, y: -WhyRoom.height)
            let scene = WhyScene(picture: picture, scale: scale, teddy: context.resolveSymbol(id: "teddy"))
            switch layer {
            case .back: scene.back(context)
            case .front: scene.front(context)
            case .rug: scene.rug(context)
            case .over: scene.over(context)
            }
        } symbols: {
            if hasTeddy { teddy.tag("teddy") }
        }
        .frame(width: size.width + 2 * beyond, height: size.height + 2 * beyond)
        .frame(width: size.width, height: size.height)
        .allowsHitTesting(false)
    }

    private var hasTeddy: Bool {
        picture.items.contains { item in
            guard item.thing == .teddy else { return false }
            return switch layer {
            case .back: item.light > 0.01
            case .front: item.place == .table
            case .rug: item.place == .rug
            case .over: item.place == .hand
            }
        }
    }

    /// Its foot is in the middle of the symbol, however it holds itself.
    private var teddy: some View {
        let state = picture.teddy
        let sit = 1 - min(1, max(0, state.hang))
        let node = GameTeddyArt.teddy(GameTeddyPose(
            arms: .init(left: state.legs * 0.6, right: state.holdsHandle ? -58 : state.legs * 0.6),
            legs: .init(left: state.legs, right: state.legs * 0.8), ears: state.ears, sit: sit, turned: state.turned
        ))
        let foot = GameTeddyArt.hangingHeight - 24 * sit
        return ArtView(node: node)
            .overlay { if state.turned > 0.01 { backInTheDark(node, state.turned) } }
            .scaleEffect(WhyScene.teddySize)
            .offset(y: -foot * WhyScene.teddySize)
            .frame(width: 240, height: 240)
    }

    /// Turned to the light its nose has day and its back has night.
    private func backInTheDark(_ node: ArtNode, _ turned: Double) -> some View {
        ArtView(node: node)
            .compositingGroup()
            .colorMultiply(.black)
            .mask(alignment: .center) {
                LinearGradient(colors: [.black, .clear], startPoint: .init(x: 0.3, y: 0), endPoint: .init(x: 0.62, y: 0))
                    .frame(width: 90, height: 260)
            }
            .opacity(0.6 * turned)
    }
}

/// The room's wall, roof and floor, filling the screen behind the picture.
public struct WhyBackdrop: View {
    private let stage: CGRect

    /// - Parameter stage: where the picture stands on the screen.
    public init(stage: CGRect) { self.stage = stage }

    public var body: some View {
        GeometryReader { proxy in
            let top = stage.minY - proxy.frame(in: .global).minY
            let roof = max(0, top + WhyRoom.height(WhyRoom.roof, in: stage.size))
            ZStack(alignment: .top) {
                WhyPalette.below
                if stage.height > 0 {
                    WhyPalette.floor.frame(height: max(0, top + stage.height))
                    LinearGradient(colors: [WhyPalette.wallTop, WhyPalette.wall], startPoint: .top, endPoint: .bottom)
                        .frame(height: max(0, top + WhyRoom.height(WhyRoom.floor, in: stage.size)))
                    // It slopes over the bed.
                    LinearGradient(colors: [WhyPalette.roofTop, WhyPalette.roof], startPoint: .top, endPoint: .bottom)
                        .frame(height: roof)
                        .overlay(alignment: .bottom) { WhyPalette.beam.frame(height: 5 * WhyRoom.scale(in: stage.size)) }
                }
            }
        }
    }
}
