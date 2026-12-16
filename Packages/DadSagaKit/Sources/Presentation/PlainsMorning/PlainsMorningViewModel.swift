import Application
import CoreGraphics
import Domain
import Foundation
import Localization
import Observation

/// Plays one morning in the Plains after another (ADR-0140, ADR-0142). The rules are Domain's `PlainsMorning`; this picks
/// the words, reads his finger and says what the picture shows. The view calls `tick` about 30 times a second, so there is
/// no clock here.
@MainActor
@Observable
public final class PlainsMorningViewModel: PlayableGame {
    public private(set) var state = GameState<PlainsMorningScene>.loading
    public var line: NarratedLine? { narrator.line }
    /// What is drawn now. It changes with every tick and every move of his finger.
    private(set) var picture: PlainsPicture
    /// Goes up for each soft tap on the phone: a small step, a tug, what is put in his hand.
    public private(set) var taps = 0
    public private(set) var keepsScreenOn = false
    public let players: GamePlayers
    public let closeTitle: String
    public let goOnTitle: String

    /// Reduce Motion: the child is drawn from one place to the next, and not on its way.
    @ObservationIgnored var movesInSteps = false
    @ObservationIgnored let strings: Strings
    @ObservationIgnored let places = PlainsPlaces.drawn
    @ObservationIgnored private let getMorning: any GetPlainsMorningUseCase
    @ObservationIgnored private let last: LastPlainsMorning
    @ObservationIgnored private let narrator: GameNarrator
    /// A number from 0 up to, not including, the one given.
    @ObservationIgnored private let random: (Int) -> Int

    @ObservationIgnored private var script: PlainsScript?
    @ObservationIgnored var morning: PlainsMorning
    /// His finger, and the button that stands for it.
    @ObservationIgnored var hands = PlainsHands()
    /// What the picture keeps of the way so far.
    @ObservationIgnored var trail: PlainsTrail
    @ObservationIgnored private var isAway = false
    @ObservationIgnored private var shown: Shown?
    /// The opening has been read and he hasn't begun: he is told how.
    @ObservationIgnored private var asksToBrush = false
    /// Since his finger or a button.
    @ObservationIgnored private var untouched = 0.0

    /// What of the morning the scene is made from.
    private struct Shown: Equatable {
        let step: PlainsMorning.Step
        let isDone: Bool
        let canAct: Bool
        let isSitting: Bool
        let isHintRead: Bool
        let asksToBrush: Bool
    }

    public init(
        players: GamePlayers,
        getMorning: any GetPlainsMorningUseCase,
        last: LastPlainsMorning,
        locale: Locale = .current,
        random: @escaping (Int) -> Int = { Int.random(in: 0..<$0) }
    ) {
        self.players = players
        self.getMorning = getMorning
        self.last = last
        self.random = random
        narrator = GameNarrator(locale: locale, random: random)
        strings = Strings(locale: locale)
        closeTitle = strings.text("Close")
        goOnTitle = strings.text("Go on")
        let morning = PlainsMorning.next(after: nil) { _ in 0 }
        self.morning = morning
        trail = PlainsTrail(morning.route)
        picture = PlainsPicture(act: .grass(0), start: morning.route.start, child: morning.route.start, heading: 1)
    }

    // MARK: The morning

    public func onAppear() async {
        guard script == nil else { return }
        state = .loading
        do {
            script = try await getMorning.execute()
            startMorning()
        } catch {
            state = .failed(LoadFailure(
                message: strings.text("The Plains failed to load."), retryTitle: strings.text("Try again")
            ))
        }
    }

    public func anotherMorning() {
        last.morning = morning
        startMorning()
    }

    private func startMorning() {
        guard let script else { return }
        morning = .next(after: last.morning, random: random)
        hands = PlainsHands()
        trail = PlainsTrail(morning.route)
        asksToBrush = false
        isHere()
        narrator.begin(with: script.opening)
        refresh()
    }

    /// He says how they set off today.
    public func setOff(_ way: String) {
        isHere()
        guard let way = PlainsWay(rawValue: way), let event = morning.start(way) else { return }
        narrator.interrupt(with: lines(for: event))
        stepBegan()
        refresh()
    }

    /// `seconds` passed on screen. Nothing of his comes of that alone: only what his hand is at goes on, and once the words
    /// have been read, the next thing to do comes.
    public func tick(seconds: Double) {
        guard script != nil, !isAway else { return }
        untouched += seconds
        let before = morning
        let event = play(seconds: seconds)
        narrator.pass(seconds: seconds)
        if let event { narrator.follow(with: lines(for: event)) }
        if morning.step != before.step { stepBegan() }
        follow(since: before, seconds: seconds)
        speakUp()
        refresh()
    }

    /// He tapped the card: he has read them.
    public func goOn() {
        isHere()
        narrator.hasRead()
        speakUp()
        refresh()
    }

    /// The line that waits; or else what comes next, once all has been read.
    private func speakUp() {
        narrator.speakUp()
        if morning.step == .grass, narrator.isLineSettled, !morning.isDone, morning.progress < 0.2 { asksToBrush = true }
        guard narrator.isSettled else { return }
        let step = morning.step
        if let event = morning.goOn() {
            if event == .satDown { trail.sit = sit }
            narrator.say(lines(for: event))
        }
        if morning.step != step { stepBegan() }
    }

    /// On the blanket it sits already, so there it does something with its hands.
    private var sit: PlainsPicture.Sit {
        let sits = PlainsPicture.Sit.allCases.filter { morning.way != .blanket || $0 != .looking }
        return sits[random(sits.count)]
    }

    private func lines(for event: PlainsMorning.Event) -> [GameLine] { script?.lines(for: event) ?? [] }

    /// He did something.
    func isHere() { untouched = 0 }

    func tap() { taps += 1 }

    // MARK: Leaving and coming back

    /// The app left the screen: nothing moves until it is back.
    public func appIsActive(_ isActive: Bool) {
        guard isAway == isActive else { return }
        isAway = !isActive
        // The system may have taken the finger's drag without saying it ended.
        touchEnded()
        isHere()
        if script != nil { refresh() }
    }

    public func close() {
        isAway = true
        if script != nil { last.morning = morning }
    }

    // MARK: What the screen shows

    /// The child sits until its line has been read: before that no button would do anything.
    var canAct: Bool {
        switch morning.step {
        case .grass, .walk, .find, .holdingOutHand, .lift:
            !morning.isDone && !morning.isSurprising && (!morning.isSitting || narrator.isLineSettled)
        case .choosing, .goingOff, .bench: false
        }
    }

    var isHintRead: Bool { narrator.isHintRead }

    /// What he can do now, in words to read. One hint for the whole way, read once: each one more would hold the morning for
    /// 4 seconds (ADR-0142 §2).
    var hint: String? {
        switch morning.step {
        case .grass: asksToBrush ? strings.text("Stroke the grass with your finger.") : nil
        case .choosing: strings.text("How do you set off today?")
        case .walk, .find, .goingOff, .holdingOutHand, .lift:
            strings.text("Keep your finger beside them. At each stop, touch again.")
        case .bench: nil
        }
    }

    private func refresh() {
        draw()
        let isOn = untouched < Self.untouchedSeconds && morning.step != .bench
        if keepsScreenOn != isOn { keepsScreenOn = isOn }
        // The words of the scene, its hint too, are looked up only when something in it changed.
        let now = Shown(
            step: morning.step, isDone: morning.isDone, canAct: canAct, isSitting: morning.isSitting, isHintRead: isHintRead,
            asksToBrush: asksToBrush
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
