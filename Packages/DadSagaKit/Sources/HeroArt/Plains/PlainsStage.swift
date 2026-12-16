import DesignSystem
import SwiftUI

/// The lawn of the Plains with the child, the dad's hand and what they find (ADR-0136 §2, ADR-0140), fitted into the room
/// it is given. At the end he is in the picture himself, on the bench. It stands on `PlainsBackdrop`.
///
/// Every act has a calm picture of its own without his hand: the child waits, for as long as it takes.
public struct PlainsStage: View {
    /// As the dad says it. Before he does, the child sits on the blanket.
    public enum Way: CaseIterable, Sendable { case allFours, twoFeet, blanket }

    /// How it sits when he pulled ahead. It looks at him in all three.
    public enum Sit: CaseIterable, Sendable { case looking, patting, toes }

    /// What goes on. Every number goes from 0 to 1.
    public enum Act: Equatable, Sendable {
        /// He brushes the grass: a bottle top turns up and goes into his pocket. Done, it waits for how they set off.
        case grass(Double)
        /// Together only with his hand there. The child goes on while it `moves`; arrived, it stands still, still holding on.
        /// Alone, it stands or sits still and looks at him.
        case walking(isTogether: Bool, moves: Bool)
        case sitting(Sit)
        /// Round a place by his hand: `PlainsLawn.roundAbout(from:hand:)`, as it was when the child set off.
        case onceRound(Double, around: PlainsLawn.Spot)
        case drum(Double)
        case lookingBack
        case stick(Double)
        case ant(Double)
        /// The shadow of his hand. With no hand there is none, and the child waits for it.
        case shadow
        case goingOff(Double)
        /// Turned round, its hand out, until he takes it.
        case holdingOutHand(taken: Double)
        case lift(Double)
        case bench
    }

    /// What fades into the next.
    private struct Step: Hashable {
        let number: Int
        let child: PlainsLawn.Spot?
    }

    private let cast: PlainsCast
    private let scene: PlainsMoment
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    /// - Parameters:
    ///   - way: how they set off; `nil` until he says.
    ///   - start: where the morning began. The blanket and the shoes stay there.
    ///   - child: where the child is; once round, where it started from. With Reduce Motion the screen moves it in steps.
    ///   - hand: where his finger is, or was last; `nil` for no hand.
    ///   - heading: which way the child goes, from -1 (left) to 1 (right).
    ///   - dew: where the dew is gone.
    ///   - hedgehog: how far across it is, 0 to 1; `nil` while it isn't there.
    public init(
        cast: PlainsCast, act: Act, way: Way?, start: PlainsLawn.Spot, child: PlainsLawn.Spot, hand: PlainsLawn.Spot? = nil,
        heading: Double = 1, dew: PlainsDew = PlainsDew(), hedgehog: Double? = nil
    ) {
        self.cast = cast
        scene = PlainsMoment(
            act: act, way: way, start: start, child: child, hand: hand, heading: heading, dew: dew, hedgehog: hedgehog
        )
    }

    public var body: some View {
        let moment = reduceMotion ? scene.settled : scene
        // The lawn and the bench fade into each other. With Reduce Motion so does each step of a picture.
        let step = reduceMotion
            ? Step(number: moment.step, child: moment.child) : Step(number: moment.act.isAtBench ? 1 : 0, child: nil)
        GameCanvas(isResting: reduceMotion || isStill, light: .light) { time in
            ZStack { PlainsScene(cast: cast, moment: moment, time: time).id(step).transition(.opacity) }
                .animation(.easeInOut(duration: reduceMotion ? 0.6 : 0.35), value: step)
        }
    }
}

/// One moment of the morning, as the picture needs it.
struct PlainsMoment: Equatable {
    var act: PlainsStage.Act
    let way: PlainsStage.Way?
    let start, child: PlainsLawn.Spot
    let hand: PlainsLawn.Spot?
    let heading: Double
    let dew: PlainsDew
    var hedgehog: Double?

    /// With Reduce Motion: the same moment at the nearest of its few steps. What his own finger moves still moves.
    var settled: Self {
        var moment = self
        moment.act = act.settled
        // Behind the child there is nothing to see of it: on the side with more room.
        let aside = child.x > 0.5 ? 0.3 : 0.7
        moment.hedgehog = hedgehog == nil ? nil : act.isAtBench ? 0.5 : aside
        return moment
    }

    /// A number for each settled picture, with the hedgehog and without.
    var step: Int { act.step * 2 + (hedgehog == nil ? 0 : 1) }
}

extension PlainsStage.Act {
    /// He is in the picture himself.
    var isAtBench: Bool {
        switch self {
        case .lift, .bench: true
        default: false
        }
    }

    var settled: Self {
        func steps(_ part: Double, _ count: Double) -> Double { (min(1, max(0, part)) * count).rounded(.down) / count }
        return switch self {
        case .grass(let part): .grass(steps(part, 2))
        // A loop in the dew says it: the child stays.
        case .onceRound(_, let middle): .onceRound(0, around: middle)
        case .drum: .drum(0.5)
        case .stick(let part): .stick(steps(part, 4))
        case .ant(let part): .ant(steps(part, 4))
        case .goingOff(let part): .goingOff(steps(part, 1))
        case .holdingOutHand(let taken): .holdingOutHand(taken: taken > 0 ? 1 : 0)
        case .lift(let part): .lift(part > 0 ? 1 : 0)
        case .walking, .sitting, .lookingBack, .shadow, .bench: self
        }
    }

    /// A number for each step of a settled picture: where it changes, the picture fades.
    var step: Int {
        switch self {
        case .grass(let part): Int(part * 2)
        case .walking(let isTogether, let moves): isTogether ? moves ? 9 : 10 : 11
        case .sitting: 12
        case .onceRound: 13
        case .drum: 14
        case .lookingBack: 15
        case .stick(let part): 20 + Int(part * 4)
        case .ant(let part): 30 + Int(part * 4)
        case .shadow: 40
        case .goingOff(let part): 41 + Int(part)
        case .holdingOutHand(let taken): 43 + Int(taken)
        case .lift(let part): 45 + Int(part)
        case .bench: 47
        }
    }
}
