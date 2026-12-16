import DesignSystem
import SwiftUI

/// The pier in the Harbour with the dad and the teddy, and the rehearsal's two close-ups, fitted into the room it is given
/// (ADR-0136 §2). It stands on `HarbourBackdrop`, whose sea meets it at `GameStage.horizon(in:)`.
public struct HarbourStage: View {
    public enum Picture: Equatable, Sendable {
        /// He pulls the little boat in by its rope. `pulled`: 0 out in the mist, 1 at the pier. `lid`: 0 closed, 1 open, with
        /// the teddy's ears out.
        case crate(pulled: Double, lid: Double)
        /// On the pier, with the teddy in his arms.
        case waiting
        /// The back seat of the taxi. `closed`: 0 with the harness open, 1 buckled. `carried`: the teddy in his hand over it.
        case seat(Passenger, closed: Double, carried: HarbourTeddyMotion? = nil)
        /// The cot from above. `press`: his hand on the mattress, 0 to 1, or `nil`. `peek`: how far the teddy looks in, 0 to 1.
        case cot([PlacedGift], press: Double?, peek: Double)
        /// The lighthouse's beam crosses the mist from left to right, 0 to 1 (`HarbourBoat.beam` falls on a boat). Each boat
        /// glows as much as `answers` says, 0 to 1.
        case lamp(beam: Double, answers: [HarbourBoat: Double])
        /// He sings, the gull too. The teddy doesn't.
        case singing
        /// The end: the cot behind them, empty and ready. `isHoldingClose`: the teddy in his arms, or on its crate beside him.
        case sea(isHoldingClose: Bool)
    }

    /// Who is in the taxi's car seat.
    public enum Passenger: Equatable, Sendable {
        case nobody
        /// Some evenings it is there first.
        case gull
        /// Degrees to one side: it flops with dignity.
        case teddy(lean: Double)
    }

    /// One for each rehearsal. The one left undone lights at the end like the rest.
    nonisolated public static let lampCount = 4
    /// Where the teddy sits in the taxi, for `HarbourTeddyMotion.Support.seat`, in the stage's units.
    nonisolated public static var seat: CGPoint { HarbourSeat.teddy }

    /// The pulls it takes to bring the boat in, one hand each: a soft tap for every one.
    nonisolated public static let armLengths = 6

    /// The lighthouse's lamp.
    nonisolated static let lamp = CGPoint(x: 212, y: 2)
    /// Degrees the beam turns, from pointing right: it starts under the lighthouse and ends far out.
    nonisolated static let beamSweep = (from: 100.0, to: 24.0)

    private let dad: GameDad
    private let picture: Picture
    private let lamps: Int
    private let gullHasNest: Bool
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Environment(\.avatarsAreStill) private var isStill

    /// - Parameters:
    ///   - lamps: how many of the pier's lamps are lit, from the left.
    ///   - gullHasNest: the nest was among the evening's gifts, and the gull has it.
    public init(dad: GameDad, picture: Picture, lamps: Int = 0, gullHasNest: Bool = false) {
        self.dad = dad
        self.picture = picture
        self.lamps = lamps
        self.gullHasNest = gullHasNest
    }

    private var isResting: Bool { reduceMotion || isStill }

    public var body: some View {
        // With Reduce Motion the picture goes from one step to the next in a fade, and nothing crosses it.
        let picture = reduceMotion ? picture.settled : picture
        let step = reduceMotion ? picture.step : 0
        GameCanvas(isResting: isResting) { time in
            ZStack { scene(picture, time: time).id(step).transition(.opacity) }
                .animation(reduceMotion ? .easeInOut(duration: 0.6) : nil, value: step)
        }
    }

    @ViewBuilder
    private func scene(_ picture: Picture, time: TimeInterval?) -> some View {
        let pose = time.map { HeroPose(time: $0) } ?? .rest
        let time = time ?? 0
        switch picture {
        case let .seat(passenger, closed, carried):
            HarbourSeat(passenger: passenger, closed: min(1, max(0, closed)), carried: carried,
                beat: GameMotion.wave(time / 5))
        case let .cot(gifts, press, peek):
            HarbourCot(
                gifts: gifts, press: press, peek: min(1, max(0, peek)), hand: dad, gull: .watching,
                beat: GameMotion.wave(time / 5), isResting: isResting
            )
        default:
            HarbourPierScene(
                dad: dad, picture: picture, lamps: lamps, gullHasNest: gullHasNest, time: time, pose: pose, isResting: isResting
            )
        }
    }
}

// MARK: - Reduce Motion

extension HarbourStage.Picture {
    /// The same picture at the nearest of its few steps. What is under his finger stays under it: it moves only as he does.
    var settled: Self {
        switch self {
        case let .crate(pulled, lid): .crate(pulled: (min(1, max(0, pulled)) * 3).rounded(.down) / 3, lid: lid < 0.5 ? 0 : 1)
        case let .lamp(beam, answers):
            .lamp(
                beam: HarbourBoat.allCases.map(\.beam).min { abs($0 - beam) < abs($1 - beam) } ?? beam, answers: answers
            )
        case let .cot(gifts, press, peek): .cot(gifts, press: press.map { $0 < 0.5 ? 0 : 1 }, peek: peek < 0.5 ? 0 : 1)
        case .waiting, .seat, .singing, .sea: self
        }
    }

    /// A number for each step of a settled picture: where it changes, the picture fades.
    var step: Int {
        switch self {
        case let .crate(pulled, lid): 1 + Int((pulled * 3).rounded()) + (lid > 0 ? 4 : 0)
        case .waiting: 10
        case .seat: 11
        case let .cot(_, _, peek): peek > 0 ? 13 : 12
        case .singing: 14
        case .sea(let isHoldingClose): isHoldingClose ? 16 : 15
        case .lamp(let beam, _): 20 + (HarbourBoat.allCases.firstIndex { $0.beam == beam } ?? 0)
        }
    }
}
