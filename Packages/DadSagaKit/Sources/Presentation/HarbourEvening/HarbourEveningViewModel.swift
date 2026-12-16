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
    private static let songVolume = 0.4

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
    public private(set) var keepsScreenOn = false
    public let closeTitle: String
    public let goOnTitle: String

    @ObservationIgnored private let getEvening: any GetHarbourEveningUseCase
    @ObservationIgnored private let last: LastHarbourEvening
    @ObservationIgnored private let music: any SagaMusicPreviewing
    @ObservationIgnored private let narrator: GameNarrator
    @ObservationIgnored let strings: Strings
    @ObservationIgnored let places = HarbourPlaces.drawn
    /// Where tonight's gifts lie in the cot.
    @ObservationIgnored private(set) var giftPlaces: [HarbourGift: CGPoint] = [:]
    /// A number from 0 up to, not including, the one given.
    @ObservationIgnored private let random: (Int) -> Int

    @ObservationIgnored private var material: HarbourEveningMaterial?
    @ObservationIgnored var evening = HarbourEvening.next(after: nil) { _ in 0 }
    @ObservationIgnored private var song: Task<Void, Never>?
    @ObservationIgnored private var isAway = false
    @ObservationIgnored private var shown: Shown?
    /// The teddy was moved too quickly, and nobody has said so yet.
    @ObservationIgnored private var owesGently = false
    /// Since his finger or a button.
    @ObservationIgnored private var untouched = 0.0

    /// His finger and what it holds.
    @ObservationIgnored var hands = HarbourHands()

    /// What of the evening the scene is made from.
    private struct Shown: Equatable {
        let stage: HarbourEvening.Stage
        let current: HarbourEvening.Act?
        let isDone: Bool
        let isClosing: Bool
        let isHintRead: Bool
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
        narrator = GameNarrator(locale: locale, random: random)
        strings = Strings(locale: locale)
        closeTitle = strings.text("Close")
        goOnTitle = strings.text("Go on")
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
        evening = .next(after: last.evening, random: random)
        hands = HarbourHands()
        giftPlaces = places.gifts(evening.gifts)
        isHere()
        narrator.begin(with: material.script.opening(isChildBorn: player.isChildBorn))
        refresh()
    }

    public func choose(_ rehearsal: String) {
        guard let rehearsal = Rehearsal(rawValue: rehearsal) else { return }
        isHere()
        for event in evening.start(rehearsal) { narrator.interrupt(with: lines(for: event)) }
        takeUp()
        refresh()
    }

    public func enough() {
        isHere()
        for event in evening.enough() { close(with: event) }
        takeUp()
        refresh()
    }

    /// `seconds` passed on screen. Nothing of his comes of that alone: only what his hand is at goes on, and once the words
    /// about what he finished have been read, the next thing to do comes.
    public func tick(seconds: Double) {
        guard material != nil, !isAway else { return }
        untouched += seconds
        let before = evening
        let handling = handle(seconds: seconds)
        let events = evening.advance(seconds: seconds, handling: handling)
        narrator.pass(seconds: seconds)
        for event in events { tell(event) }
        feel(events, since: before)
        speakUp(isAbrupt: handling == .abrupt)
        refresh()
    }

    /// He tapped the card: he has read them.
    public func goOn() {
        isHere()
        narrator.hasRead()
        speakUp(isAbrupt: false)
        refresh()
    }

    /// He did something.
    func isHere() { untouched = 0 }

    // MARK: Leaving and coming back

    /// The app left the screen: nothing moves or sounds until it is back.
    public func appIsActive(_ isActive: Bool) {
        guard isAway == isActive else { return }
        isAway = !isActive
        // The system may have taken the finger's drag without saying it ended.
        touchEnded()
        isHere()
        if material != nil { refresh() }
    }

    public func close() {
        isAway = true
        if material != nil { last.evening = evening }
        stopSong()
    }

    /// From his first note to his last.
    var isSinging: Bool {
        switch evening.current {
        case .verse: evening.progress > 0
        case .chorus: !evening.isDone
        default: false
        }
    }

    private func playSong() {
        guard song == nil, let lullaby = material?.lullaby else { return }
        song = Task { [music] in
            await music.play(lullaby, seconds: .infinity, volume: Self.songVolume)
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

    private func tell(_ event: HarbourEvening.Event) {
        switch event {
        case .did(let act):
            finish(act)
            let pool = lines(for: event)
            if !pool.isEmpty { narrator.follow(with: pool) }
        case .gently: owesGently = true
        case .began, .sea: break
        }
    }

    /// The line that waits; a word about too quick a hand, while it is; or else what comes next, once all has been read.
    private func speakUp(isAbrupt: Bool) {
        narrator.speakUp()
        owesGently = owesGently && isAbrupt
        guard narrator.isLineSettled else { return }
        if owesGently {
            owesGently = false
            narrator.say(lines(for: .gently))
        } else if evening.isDone, narrator.isSettled {
            for event in evening.goOn() { close(with: event) }
            takeUp()
        }
    }

    /// At the sea: its words, and then the evening's last ones.
    private func close(with event: HarbourEvening.Event) {
        narrator.interrupt(with: lines(for: event))
        narrator.follow(with: material?.script.closing ?? [])
    }

    var isHintRead: Bool { narrator.isHintRead }

    /// The evening's last words are there, and they stay.
    var isClosing: Bool { evening.stage == .sea && !narrator.isWaiting }

    private func feel(_ events: [HarbourEvening.Event], since before: HarbourEvening) {
        for event in events {
            switch event {
            case .did(.buckle): clicks += 1
            case .did(.take), .did(.call), .did(.liftOut): taps += 1
            default: break
            }
        }
        guard before.current == .pull, !before.isDone else { return }
        // One for each hand on the rope. His finger moves it between the ticks too.
        let hauled = Int(evening.progress * Double(places.armLengths))
        if hauled > hands.hauled { taps += 1 }
        hands.hauled = hauled
    }
}

// MARK: - What the screen shows

extension HarbourEveningViewModel {
    /// A part of it each: the lamps on the pier, then the boats that answered.
    private var mistOpen: Double {
        switch evening.stage {
        case .sea: 1
        default: min(1, 0.15 * Double(evening.rehearsed.count) + Double(hands.answered.count) / 6)
        }
    }

    func refresh() {
        if isSinging, !isAway { playSong() } else { stopSong() }
        draw()
        if clearing != mistOpen { clearing = mistOpen }
        if lamps != evening.lampsLit { lamps = evening.lampsLit }
        let hasNest = hands.taken.contains(.nest)
        if gullHasNest != hasNest { gullHasNest = hasNest }
        let isOn = untouched < Self.untouchedSeconds && !isClosing
        if keepsScreenOn != isOn { keepsScreenOn = isOn }
        // The words of the scene, its hint too, are looked up only when something in it changed.
        guard shown != whatShows || state == .loading else { return }
        narrator.show(hint: hint)
        shown = whatShows
        state = .playing(scene)
    }

    private var whatShows: Shown {
        Shown(
            stage: evening.stage, current: evening.current, isDone: evening.isDone, isClosing: isClosing, isHintRead: isHintRead
        )
    }
}
