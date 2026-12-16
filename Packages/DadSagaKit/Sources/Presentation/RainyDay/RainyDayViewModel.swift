import Application
import CoreGraphics
import Domain
import Foundation
import Localization
import Observation

/// Plays one rainy day in the Land of No after another (ADR-0143). The rules are Domain's `RainyDay`; this picks the words,
/// reads his finger and says what the picture shows. The view calls `tick` about 30 times a second, so there is no clock here.
@MainActor
@Observable
public final class RainyDayViewModel: PlayableGame {
    public private(set) var state = GameState<RainyDayScene>.loading
    public var line: NarratedLine? { narrator.line }
    /// What is drawn now. It changes with every tick and every move of his finger.
    private(set) var picture: RainPicture
    /// The last water that flew at the screen.
    var thrown: RainThrow?
    /// Goes up for each soft tap on the phone: a "no", a piece in a hand, a count.
    public private(set) var taps = 0
    /// Goes up for each firm one: their feet in a puddle.
    public private(set) var clicks = 0
    public private(set) var keepsScreenOn = false
    public let players: GamePlayers
    public let closeTitle: String
    public let goOnTitle: String

    /// Reduce Motion: they are drawn from one place to the next, and not on their way.
    @ObservationIgnored var movesInSteps = false
    @ObservationIgnored let strings: Strings
    @ObservationIgnored let places = RainPlaces.drawn
    @ObservationIgnored private let getDay: any GetRainyDayUseCase
    @ObservationIgnored private let last: LastRainyDay
    @ObservationIgnored private let narrator: GameNarrator
    /// A number from 0 up to, not including, the one given.
    @ObservationIgnored private let random: (Int) -> Int

    @ObservationIgnored private var script: RainScript?
    @ObservationIgnored var day: RainyDay
    @ObservationIgnored var hands = RainFinger()
    @ObservationIgnored var trail = RainTrail()
    @ObservationIgnored private(set) var isAway = false
    @ObservationIgnored private var shown: Shown?
    /// Since his finger or a button.
    @ObservationIgnored private var untouched = 0.0

    /// What of the day the scene is made from.
    private struct Shown: Equatable {
        let step: RainyDay.Step
        let bootsOn: Int
        let canAct, isAnswering, waitsForWords: Bool
    }

    public init(
        players: GamePlayers,
        getDay: any GetRainyDayUseCase,
        last: LastRainyDay,
        locale: Locale = .current,
        random: @escaping (Int) -> Int = { Int.random(in: 0..<$0) }
    ) {
        self.players = players
        self.getDay = getDay
        self.last = last
        self.random = random
        narrator = GameNarrator(locale: locale, random: random)
        strings = Strings(locale: locale)
        closeTitle = strings.text("Close")
        goOnTitle = strings.text("Go on")
        let day = RainyDay.next(after: nil) { _ in 0 }
        self.day = day
        picture = .porch(RainPorch(
            things: [], child: .waiting, boots: [], hasBucket: false, coat: day.coat, goat: day.goat
        ))
    }

    // MARK: The day

    public func onAppear() async {
        guard script == nil else { return }
        state = .loading
        do {
            script = try await getDay.execute()
            startDay()
        } catch {
            state = .failed(LoadFailure(
                message: strings.text("The Land of No failed to load."), retryTitle: strings.text("Try again")
            ))
        }
    }

    public func anotherDay() {
        last.day = day
        startDay()
    }

    private func startDay() {
        guard let script else { return }
        day = .next(after: last.day, random: random)
        hands = RainFinger()
        trail = RainTrail()
        isHere()
        narrator.begin(with: script.opening)
        refresh()
    }

    /// `seconds` passed on screen. Nothing of his comes of that alone: only what his finger is at goes on, and what the child
    /// and the goat do, once the words have been read.
    public func tick(seconds: Double) {
        guard let script, !isAway else { return }
        untouched += seconds
        hold(for: seconds)
        let step = day.step
        let event = day.advance(seconds: seconds, isRead: narrator.isSettled)
        if day.step != step { endTouch() }
        narrator.pass(seconds: seconds)
        if let event { narrator.say(script.lines(for: event)) }
        follow(for: seconds)
        refresh()
    }

    /// He tapped the card: he has read them.
    public func goOn() {
        isHere()
        narrator.hasRead()
    }

    /// He did something.
    func isHere() { untouched = 0 }

    func tap() { taps += 1 }

    func thud() { clicks += 1 }

    // MARK: Leaving and coming back

    /// The app left the screen: nothing moves until it is back.
    public func appIsActive(_ isActive: Bool) {
        guard isAway == isActive else { return }
        isAway = !isActive
        endTouch()
        isHere()
        if script != nil { refresh() }
    }

    public func close() {
        isAway = true
        if script != nil { last.day = day }
    }

    // MARK: What the screen shows

    /// He has done his part, and only the words on screen are left.
    var waitsForWords: Bool {
        guard narrator.isHintRead, !narrator.isLineSettled else { return false }
        return switch day.step {
        case .puttingOn: day.bootsOn == 2
        case .bucket: day.hasBucket
        case .yard: day.areAllEmpty
        case .boots, .hats: day.isAnswering
        case .goingOut, .goatsPuddle: true
        case .porch: false
        }
    }

    /// What he can do now, in words to read. One for the porch and one for the yard, each read once (ADR-0143 §4).
    var hint: String? {
        switch day.step {
        case .boots, .hats: strings.text("Hold out two, one in each hand.")
        case .yard where !day.areAllEmpty: strings.text("Tap a puddle, or hold for a big splash.")
        default: nil
        }
    }

    func refresh() {
        draw()
        let isOn = untouched < Self.untouchedSeconds && day.step != .porch
        if keepsScreenOn != isOn { keepsScreenOn = isOn }
        // The words of the scene, its hint too, are looked up only when something in it changed.
        let now = Shown(
            step: day.step, bootsOn: day.bootsOn, canAct: canAct, isAnswering: day.isAnswering, waitsForWords: waitsForWords
        )
        guard shown != now || state == .loading else { return }
        narrator.show(hint: hint)
        shown = now
        state = .playing(scene)
    }

    /// At once under his finger, not with the next tick.
    func draw() {
        let now = drawn
        if picture != now { picture = now }
    }
}
