import Application
import CoreGraphics
import Domain
import Foundation
import Localization
import Observation

/// Plays one night in the Kingdom of Why after another (ADR-0144). The rules are Domain's `WhyNight` and the toys
/// `WhyTable`'s; this picks the words and says what the screen shows. The screen calls `tick` about 30 times a second for
/// the words, and the picture calls `frame` with each of its frames for the toys, so there is no clock here.
@MainActor
@Observable
public final class WhyNightViewModel: PlayableGame {
    public private(set) var state = GameState<WhyNightScene>.loading
    public var line: NarratedLine? { narrator.line }
    /// The toys, once there is a night. They change with every frame: only the picture's own view reads them.
    private(set) var table: WhyTable?
    /// Reduce Motion: things fade to their places, and the handle turns in quarters.
    @ObservationIgnored var isResting = false {
        didSet { table?.isResting = isResting }
    }
    /// Goes up for each soft tap on the phone: a thing in the light or on the table, a quarter of the handle.
    public private(set) var taps = 0
    /// Goes up with each knock on the bucket.
    public private(set) var clicks = 0
    public let players: GamePlayers
    public private(set) var keepsScreenOn = false
    public let closeTitle: String
    public let goOnTitle: String

    @ObservationIgnored private let getNight: any GetWhyNightUseCase
    @ObservationIgnored private let last: LastWhyNight
    @ObservationIgnored private let narrator: GameNarrator
    @ObservationIgnored let strings: Strings
    @ObservationIgnored let locale: Locale
    /// A number from 0 up to, not including, the one given.
    @ObservationIgnored private let random: (Int) -> Int
    @ObservationIgnored private var script: WhyScript?
    @ObservationIgnored private var isAway = false
    @ObservationIgnored private var shown: Shown?
    /// Since his finger or a button.
    @ObservationIgnored private var untouched = 0.0

    /// What of the night the scene is made from.
    private struct Shown: Equatable {
        let step: WhyNight.Step
        let way: [WhyAnswer]
        let rug: [WhyThing?]
        let pending: WhyMove.Work?
        let isClosing: Bool
        let isHintRead: Bool
    }

    public init(
        players: GamePlayers,
        getNight: any GetWhyNightUseCase,
        last: LastWhyNight,
        locale: Locale = .current,
        random: @escaping (Int) -> Int = { Int.random(in: 0..<$0) }
    ) {
        self.players = players
        self.getNight = getNight
        self.last = last
        self.locale = locale
        self.random = random
        narrator = GameNarrator(locale: locale, random: random)
        strings = Strings(locale: locale)
        closeTitle = strings.text("Close")
        goOnTitle = strings.text("Go on")
    }

    // MARK: The night

    public func onAppear() async {
        guard script == nil else { return }
        state = .loading
        do {
            script = try await getNight.execute()
            startNight()
        } catch {
            state = .failed(LoadFailure(
                message: strings.text("The Kingdom of Why failed to load."), retryTitle: strings.text("Try again")
            ))
        }
    }

    public func anotherNight() {
        last.night = table?.night
        startNight()
    }

    private func startNight() {
        guard let script else { return }
        let night = WhyNight.next(after: last.night, from: script.stories, random: random)
        table = WhyTable(night, isResting: isResting)
        isHere()
        narrator.begin(with: script.lines(for: night.opening))
        refresh()
    }

    /// `seconds` passed on screen: the words' own time. Nothing of his comes of that alone.
    public func tick(seconds: Double) {
        guard script != nil, !isAway else { return }
        untouched += seconds
        table?.night.advance(seconds: seconds)
        narrator.pass(seconds: seconds)
        speakUp()
        refresh()
    }

    /// `seconds` passed between two frames of the picture: the toys'.
    func frame(seconds: Double) {
        guard !isAway, table != nil else { return }
        table?.frame(seconds)
        for touch in table?.feel() ?? [] {
            switch touch {
            case .soft: taps += 1
            case .firm: clicks += 1
            }
        }
    }

    /// He tapped the card: he has read them.
    public func goOn() {
        isHere()
        narrator.hasRead()
        speakUp()
        refresh()
    }

    /// What comes next, once all on screen has been read.
    private func speakUp() {
        guard narrator.isSettled, let event = table?.goOn() else { return }
        narrator.say(script?.lines(for: event) ?? [])
    }

    private func isHere() { untouched = 0 }

    // MARK: His finger and his buttons

    /// His finger is at `place`, in the room's units.
    func touch(at place: CGPoint) {
        guard !isAway else { return }
        isHere()
        table?.touch(at: place)
    }

    func touchEnded() {
        isHere()
        table?.touchEnded()
        refresh()
    }

    /// For a dad without gestures: the thing goes to the light by itself, slowly.
    public func take(_ thing: WhyThing) {
        isHere()
        table?.take(thing)
        refresh()
    }

    /// The same for what the last thing asks of his hand.
    public func act() {
        isHere()
        table?.work()
        refresh()
    }

    /// "What do you think?"
    public func askBack() {
        isHere()
        guard let event = table?.askBack() else { return }
        narrator.interrupt(with: script?.lines(for: event) ?? [])
        refresh()
    }

    // MARK: Leaving and coming back

    /// The app left the screen: nothing moves until it is back.
    public func appIsActive(_ isActive: Bool) {
        guard isAway == isActive else { return }
        isAway = !isActive
        // The system may have taken the finger's drag without saying it ended.
        touchEnded()
    }

    public func close() {
        isAway = true
        last.night = table?.night ?? last.night
    }

    // MARK: What the screen shows

    var isHintRead: Bool { narrator.isHintRead }

    /// The night's last words are there, and they stay.
    var isClosing: Bool { table?.night.step == .pillow }

    private func refresh() {
        guard let night = table?.night else { return }
        let isOn = untouched < Self.untouchedSeconds && !isClosing
        if keepsScreenOn != isOn { keepsScreenOn = isOn }
        narrator.show(hint: hint(night))
        // The words of the scene are looked up only when something in it changed.
        let shows = Shown(
            step: night.step, way: night.way, rug: night.rug, pending: night.pending, isClosing: isClosing,
            isHintRead: isHintRead
        )
        guard shown != shows || state == .loading else { return }
        shown = shows
        state = .playing(scene(night))
    }
}
