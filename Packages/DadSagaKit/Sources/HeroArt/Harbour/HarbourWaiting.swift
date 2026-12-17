import DesignSystem
import SwiftUI

// The dad on the pier and the teddy that comes to him, for the Harbour without words: every part of their poses is a
// number, so one pose runs into the next.

public struct HarbourWaitingDad: View, Equatable {
    public struct Pose: Equatable, Sendable {
        /// Where he looks, -1 left to 1 right, and how far he leans there.
        public var look = 0.0
        /// 0 his quiet smile, 1 a wide one.
        public var smile = 0.0
        /// -1 to 1: his breath, and what hangs on him in the breeze.
        public var breath = 0.0
        public var sway = 0.0
        public var hasClosedEyes = false
        /// 0 his arm at his side, 1 up, and -1 to 1 from one end of a wave to the other.
        public var wave = 0.0
        public var swing = 0.0
        /// 0 his arms at his sides, 1 round the teddy.
        public var hold = 0.0
        /// 0 the teddy on his arm, 1 close to him.
        public var hug = 0.0
        public var hasTeddy = false
        /// Degrees the teddy's limbs hang to one side.
        public var dangle = 0.0

        public init() {}
    }

    /// The figure's own canvas, and where the ground is in it.
    public static let size = CGSize(width: HeroFigureArt.canvas.width, height: HeroFigureArt.canvas.height)
    public static let ground = HeroFigureArt.canvas.height - HeroFigureArt.groundInset
    /// The top of the teddy's head in his arms, from the figure's centre, and its size there.
    public static let teddy = CGPoint(x: -12, y: 13)
    public static let teddyScale = 0.46
    /// Where what he has on the ground stands, from his middle: on the side of the open water, since on a narrow screen the
    /// other one is out of the picture.
    public static let groundItem = 42.0

    private let dad: GameDad
    private let pose: Pose

    public init(dad: GameDad, pose: Pose) {
        self.dad = dad
        self.pose = pose
    }

    public var body: some View {
        ArtView(node: figure).frame(width: Self.size.width, height: Self.size.height)
    }

    var figure: ArtNode {
        var still = HeroPose.rest
        // Super Dad hovers; here he stands.
        still.bob = dad.style == .hero ? 3 : 0
        still.breath = 1 + pose.breath * 0.016
        still.look = pose.look * 1.9
        still.sway = pose.sway * 4
        return GameDadArt.quiet(dad, hasClosedEyes: pose.hasClosedEyes, pose: still)
            .replacing(["body", "head", "beard", "mouth"]) { mouth in
                var mouth = mouth
                mouth.scale = ArtScale(x: 1 + 0.45 * pose.smile, y: 1 + 0.6 * pose.smile)
                return mouth
            }
            .replacing(["body"]) { body in
                var body = body.withArms([left, right], holding: pose.hasTeddy ? [held] : [])
                body.rotation = .degrees(pose.look * 1.3, y: 57)
                return body
            }
            .replacing(["groundItem"]) { item in
                var item = item
                item.offset.x = Self.groundItem
                return item
            }
    }

    private var held: ArtNode {
        let swing = GameTeddyPose.Pair(left: pose.dangle, right: pose.dangle * 0.8)
        var held = GameTeddyArt.teddy(GameTeddyPose(arms: swing, legs: swing))
        held.scale = ArtScale(x: Self.teddyScale, y: Self.teddyScale)
        held.offset = ArtVector(x: Self.teddy.x + 3 * pose.hug, y: Self.teddy.y - 12 - 4 * pose.hug)
        held.rotation = .degrees(4 + 9 * pose.hug)
        return held
    }

    private var left: GameDadArm {
        GameDadArm(
            dad, .left, elbow: mix(ArtVector(x: -32, y: 19), ArtVector(x: -27, y: 28), pose.hold),
            hand: mix(ArtVector(x: -33, y: 35), ArtVector(x: 0, y: 34), pose.hold)
        )
    }

    private var right: GameDadArm {
        let rest = (elbow: ArtVector(x: 32, y: 19), hand: ArtVector(x: 33, y: 35))
        let holding = (elbow: ArtVector(x: 29, y: 25), hand: mix(ArtVector(x: 2, y: 23), ArtVector(x: -3, y: 18), pose.hug))
        let elbow = mix(rest.elbow, holding.elbow, pose.hold), hand = mix(rest.hand, holding.hand, pose.hold)
        // Out to the side on its way up, not through him, and further out beside an afro.
        let out = 4 * pose.wave * (1 - pose.wave), wide = dad.features.hair == .afro ? 5.0 : 0
        let raised = mix(hand, ArtVector(x: 42 + wide + 8 * pose.swing, y: -27 + 2 * pose.swing * pose.swing), pose.wave)
        return GameDadArm(
            dad, .right, elbow: mix(elbow, ArtVector(x: 41 + wide, y: 1), pose.wave),
            hand: ArtVector(x: raised.x + 16 * out, y: raised.y)
        )
    }

    private func mix(_ one: ArtVector, _ other: ArtVector, _ part: Double) -> ArtVector {
        ArtVector(x: one.x + (other.x - one.x) * part, y: one.y + (other.y - one.y) * part)
    }
}

/// The teddy by itself. Its place is the top of its head.
public struct HarbourTeddy: View, Equatable {
    private let pose: GameTeddyPose

    /// - Parameters:
    ///   - sit: 0 hanging, 1 sitting. `lift`: its limbs in the air.
    ///   - hello: degrees its right arm is up. `lean`: degrees its body leans. `dangle`: degrees its limbs hang aside.
    public init(sit: Double, lift: Double, hello: Double, lean: Double, dangle: Double = 0) {
        pose = GameTeddyPose(
            body: -lean, arms: .init(left: dangle, right: dangle * 0.8 - hello),
            legs: .init(left: dangle, right: dangle * 0.8), ears: lean * 0.6, lift: lift, sit: sit
        )
    }

    public var body: some View { ArtView(node: GameTeddyArt.teddy(pose)).frame(width: 1, height: 1) }
}
