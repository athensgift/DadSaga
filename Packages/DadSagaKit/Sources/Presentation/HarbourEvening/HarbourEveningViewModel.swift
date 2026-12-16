import Application
import Domain
import Foundation
import Localization
import Observation

/// Plays one evening in the Harbour after another (ADR-0137, ADR-0138). The rules are Domain's `HarbourEvening`; this picks
/// the words, reads his finger, says what the picture shows, and starts and stops the song. The view calls `tick` about 30
/// times a second, so there is no clock here.
@MainActor
@Observable
public final class HarbourEveningViewModel: PlayableGame {
    /// As long as the song lasts with no gesture of his.
    private static let songSeconds = 28.0
    private static let songVolume = 0.4
    /// How much slower the wait for his choice goes when he has to listen to the buttons, or reach them one by one.
    private static let listeningPace = 0.2

    public private(set) var state = GameState<HarbourEveningScene>.loading
    public var line: NarratedLine? { narrator.line }
    /// What is drawn now. It changes with every tick and every move of his finger.
    var picture = HarbourPicture.crate(pulled: 0, lid: 0)
    /// 0 in thick mist, 1 with the mist open.
    public private(set) var clearing = 0.0
    public private(set) var lamps = 0
    public private(set) var gullHasNest = false
    /// Goes up with each note that leaves his finger as he sings.
    public internal(set) var notes = 0
    /// Goes up for each soft tap on the phone: a pull, a gift, a boat, a note, a heartbeat.
    public internal(set) var taps = 0
    /// Goes up as the buckle shuts.
    public private(set) var clicks = 0
    public let player: HarbourPlayer
    public let closeTitle: String
    /// He uses VoiceOver or Switch Control: each button takes him longer to find.
    @ObservationIgnored public var takesTime = false
    /// VoiceOver reads the lines to him.
    @ObservationIgnored public var isHeard: Bool {
        get { narrator.isHeard }
        set { narrator.isHeard = newValue }
    }

    @ObservationIgnored private let getEvening: any GetHarbourEveningUseCase
    @ObservationIgnored private let last: LastHarbourEvening
    @ObservationIgnored private let music: any SagaMusicPreviewing
    @ObservationIgnored private let narrator: GameNarrator
    @ObservationIgnored let strings: Strings
    @ObservationIgnored let places = HarbourPlaces.drawn
    /// A number from 0 up to, not including, the one given.
    @ObservationIgnored private let random: (Int) -> Int

    @ObservationIgnored private var material: HarbourEveningMaterial?
    @ObservationIgnored var evening = HarbourEvening.next(after: nil) { _ in 0 }
    @ObservationIgnored private var song: Task<Void, Never>?
    @ObservationIgnored private var isAway = false
    @ObservationIgnored private var shown: Shown?
    /// The pool of the line "gently" cut short, to come back to.
    @ObservationIgnored private var cutShort: [GameLine] = []
    @ObservationIgnored private var saidLast: [GameLine] = []
    /// He can choose, and nobody has asked him yet what it will be.
    @ObservationIgnored private var owesQuestion = false

    /// His finger and what it holds.
    @ObservationIgnored var hands = HarbourHands()

    /// What of the evening the scene is made from.
    private struct Shown: Equatable {
        let stage: HarbourEvening.Stage
        let current: HarbourEvening.Act?
        let rehearsed: Int
    }

    public init(
        player: HarbourPlayer,
        getEvening: any GetHarbourEveningUseCase,
        last: LastHarbourEvening,
        music: any SagaMusicPreviewing,
        locale: Locale = .current,
        random: @escaping (Int) -> Int = { Int.random(in: 0..<$0) }
    ) {
        self.player = player
        self.getEvening = getEvening
        self.last = last
        self.music = music
        self.random = random
        narrator = GameNarrator(locale: locale, readsToTheEnd: true, random: random)
        strings = Strings(locale: locale)
        closeTitle = strings.text("Close")
    }

    /// Whether an evening is being played: the screen stays on.
    public var isPlaying: Bool {
        if case .playing(let scene) = state { scene.ending == nil } else { false }
    }

    // MARK: The evening

    public func onAppear() async {
        guard material == nil else { return }
        state = .loading
        do {
            material = try await getEvening.execute()
            startEvening()
        } catch {
            state = .failed(LoadFailure(
                message: strings.text("The Harbour failed to load."), retryTitle: strings.text("Try again")
            ))
        }
    }

    public func anotherEvening() {
        last.evening = evening
        startEvening()
    }

    private func startEvening() {
        guard let material else { return }
        stopSong()
        evening = .next(after: last.evening, random: random)
        hands = HarbourHands()
        owesQuestion = false
        interrupt(with: material.script.opening(isChildBorn: player.isChildBorn))
        refresh()
    }

    public func choose(_ rehearsal: String) {
        guard let rehearsal = Rehearsal(rawValue: rehearsal) else { return }
        // His own choice: the words answer it now, whatever they were at.
        for event in evening.start(rehearsal) { began(event, cutting: true) }
        refresh()
    }

    public func enough() {
        for event in evening.enough() { interrupt(with: lines(for: event)) }
        rest()
        refresh()
    }

    /// `seconds` passed on screen.
    public func tick(seconds: Double) {
        guard material != nil, !isAway else { return }
        let before = evening
        let handling = handle(seconds: seconds)
        var events: [HarbourEvening.Event] = []
        if goesOn {
            let isSlow = takesTime && evening.stage == .choosing
            events = evening.advance(seconds: seconds * (isSlow ? Self.listeningPace : 1), handling: handling)
        }
        narrator.pass(seconds: seconds)
        for event in events { tell(event) }
        feel(events, since: before)
        if evening.current != before.current || evening.stage != before.stage { restHands(after: before.current) }
        if events.isEmpty { speakUp(isAbrupt: handling == .abrupt) }
        refresh()
    }

    /// What goes on by itself waits for the words, so each can be read. His own hand waits for nothing.
    private var goesOn: Bool {
        guard narrator.isWaiting else { return true }
        return evening.current != nil && (hands.isBusy || evening.progress >= 1)
    }

    // MARK: Leaving and coming back

    /// The app left the screen: nothing moves or sounds until it is back.
    public func appIsActive(_ isActive: Bool) {
        guard isAway == isActive else { return }
        isAway = !isActive
        // The system may have taken the finger's drag without saying it ended.
        touchEnded()
        if isAway { stopSong() } else if isSinging { playSong() }
    }

    public func close() {
        isAway = true
        last.evening = evening
        stopSong()
    }

    private var isSinging: Bool { evening.stage == .rehearsing(.song) && evening.current != nil }

    private func playSong() {
        guard song == nil, let lullaby = material?.lullaby else { return }
        song = Task { [music] in
            await music.play(lullaby, seconds: Self.songSeconds, volume: Self.songVolume)
        }
    }

    private func stopSong() {
        song?.cancel()
        song = nil
    }
}

// MARK: - Words

extension HarbourEveningViewModel {
    private func lines(for event: HarbourEvening.Event) -> [GameLine] {
        material?.script.lines(for: event, on: evening) ?? []
    }

    private func interrupt(with pool: [GameLine]) {
        saidLast = pool
        owesQuestion = false
        narrator.interrupt(with: pool)
    }

    private func follow(with pool: [GameLine]) {
        saidLast = pool
        narrator.follow(with: pool)
    }

    private func began(_ event: HarbourEvening.Event, cutting isCutting: Bool) {
        owesQuestion = false
        if isCutting { interrupt(with: lines(for: event)) } else { follow(with: lines(for: event)) }
        restHands(after: nil)
        if isSinging { playSong() }
    }

    private func tell(_ event: HarbourEvening.Event) {
        switch event {
        case .began: began(event, cutting: false)
        case .choosing: owesQuestion = true
        case .gently:
            cutShort = narrator.isRead ? [] : saidLast
            narrator.sayGently(lines(for: event))
        case .did, .sea, .ended: follow(with: lines(for: event))
        }
    }

    /// Nothing happened: the line that waits, the one "gently" cut short, or the question the buttons already ask.
    private func speakUp(isAbrupt: Bool) {
        if owesQuestion, narrator.isRead, !narrator.isWaiting {
            owesQuestion = false
            follow(with: lines(for: .choosing))
            return
        }
        narrator.speakUp(isAbrupt: isAbrupt, now: cutShort, quiet: nil)
    }

    private func feel(_ events: [HarbourEvening.Event], since before: HarbourEvening) {
        for event in events {
            switch event {
            case .did(.buckle): clicks += 1
            case .did(.take), .did(.call), .did(.liftOut): taps += 1
            default: break
            }
        }
        guard before.current == .pull else { return }
        // One for each hand on the rope. His finger moves it between the ticks too.
        let share = evening.current == .pull ? evening.progress : 1
        let hauled = Int(share * Double(places.armLengths))
        if hauled > hands.hauled { taps += 1 }
        hands.hauled = hauled
    }
}

// MARK: - What the screen shows

extension HarbourEveningViewModel {
    /// A part of it each: the lamps on the pier, then the boats that answered.
    private var mistOpen: Double {
        switch evening.stage {
        case .sea, .ended: 1
        default: min(1, 0.15 * Double(evening.rehearsed.count) + Double(hands.answered.count) / 6)
        }
    }

    func refresh() {
        // The song ends with the step.
        if !isSinging { stopSong() }
        draw()
        if clearing != mistOpen { clearing = mistOpen }
        if lamps != evening.lampsLit { lamps = evening.lampsLit }
        let hasNest = hands.taken.contains(.nest)
        if gullHasNest != hasNest { gullHasNest = hasNest }
        // The words of the scene are looked up only when something in it changed.
        let now = Shown(stage: evening.stage, current: evening.current, rehearsed: evening.rehearsed.count)
        guard shown != now || state == .loading else { return }
        shown = now
        state = .playing(scene)
    }
}
