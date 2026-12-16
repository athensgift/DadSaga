import Application
import Domain
import Foundation
import Localization
import Observation

/// Plays one night in the Swamp after another (ADR-0133, ADR-0139). The rules are Domain's `SwampNight` and `RockingMeter`; this
/// picks the words, reads his gestures, and starts and stops the sensor and the song. The view calls `tick` about 30
/// times a second, so there is no clock here.
@MainActor
@Observable
public final class SwampNightViewModel: PlayableGame {
    /// Degrees a finger counts for, across the whole picture: as it rocks or tips the bottle, and as it strokes.
    static let degreesAcross = 60.0
    static let strokeDegrees = 40.0
    /// The finger's way for a whole change of the nappy, in widths of the drawing: two easy strokes.
    nonisolated static let nappyWidths = 1.1
    /// Degrees the bottle is tipped by.
    static let pourDegrees = 12.0
    /// How much of that is enough to pour.
    static let pouring = 0.6
    /// Degrees the phone must swing to rock the baby, and how long one such swing counts: longer than half a slow one.
    static let leastSwing = 4.0
    static let swingPause = 1.5
    /// After the button, his hand finds its grip again before its tilt means anything.
    static let settlingSeconds = 0.5
    static let noteSeconds = 0.5
    private static let songVolume = 0.4
    /// Of a comfort, each time its button is pressed: a little over a third, so three presses do all of it.
    static let pressShare = 0.34
    static let widestSway = 7.0

    public private(set) var state = GameState<SwampNightScene>.loading
    public var line: NarratedLine? { narrator.line }
    /// 0 while the baby cries hard, 1 asleep.
    public private(set) var calm = 0.0
    /// Degrees the deck leans to the right as he rocks.
    public internal(set) var sway = 0.0
    /// How far the nappy's change has come, from 0 to 1.
    public private(set) var nappy = 0.0
    /// How far he tips the bottle, from 0 to 1.
    public internal(set) var pour = 0.0
    /// His finger holds the baby closer.
    public internal(set) var isHeldClose = false
    /// Goes up with each note that leaves his finger as he sings.
    public internal(set) var notes = 0
    /// Goes up for each soft tap on the phone: the end of a swing, a note, a heartbeat.
    public internal(set) var taps = 0
    public let players: SwampPlayers
    public private(set) var keepsScreenOn = false
    public let closeTitle: String
    public let goOnTitle: String

    @ObservationIgnored private let getNight: any GetSwampNightUseCase
    @ObservationIgnored let sensor: any RockingSensing
    @ObservationIgnored private let music: any SagaMusicPreviewing
    @ObservationIgnored private let narrator: GameNarrator
    @ObservationIgnored let strings: Strings
    /// A number from 0 up to, not including, the one given.
    @ObservationIgnored private let random: (Int) -> Int

    @ObservationIgnored private var material: SwampNightMaterial?
    @ObservationIgnored var night = SwampNight(need: .hug)
    @ObservationIgnored private var lastNeed: Comfort?
    @ObservationIgnored var meter = RockingMeter()
    @ObservationIgnored private var song: Task<Void, Never>?
    @ObservationIgnored private var isAway = false
    @ObservationIgnored private var shown: Shown?
    /// The phone moved too quickly, and nobody has said so yet.
    @ObservationIgnored private var owesGently = false
    /// The line on screen came while he only held the baby: it takes no choice away.
    @ObservationIgnored private var isAside = false
    /// Since his finger, a button, or a tilt of the phone.
    @ObservationIgnored private var untouched = 0.0

    /// The finger on the picture; `nil` while it is up.
    @ObservationIgnored var finger: Finger?
    /// Seconds of the gesture he is making, for the notes and the heartbeat.
    @ObservationIgnored var gestureSeconds = 0.0
    /// Seconds of the gesture that its button asked for and haven't passed yet.
    @ObservationIgnored var owed = 0.0
    /// His first note has been heard.
    @ObservationIgnored var hasSung = false
    /// Where the phone rests in his hand, and how far it is from there now.
    @ObservationIgnored var restingTilt: Double?
    @ObservationIgnored var offLevel = 0.0
    @ObservationIgnored var gripSeconds = 0.0
    @ObservationIgnored var sinceSwing = Double.infinity
    @ObservationIgnored var swingSide = 0.0

    /// What of the night the scene is made from.
    private struct Shown: Equatable {
        let stage: SwampNight.Stage
        let mood: SwampNight.Mood
        let current: Comfort?
        let isDone: Bool
        let isSinging: Bool
        let isReading: Bool
        let isHintRead: Bool
    }

    public init(
        players: SwampPlayers,
        getNight: any GetSwampNightUseCase,
        sensor: any RockingSensing,
        music: any SagaMusicPreviewing,
        locale: Locale = .current,
        random: @escaping (Int) -> Int = { Int.random(in: 0..<$0) }
    ) {
        self.players = players
        self.getNight = getNight
        self.sensor = sensor
        self.music = music
        self.random = random
        narrator = GameNarrator(locale: locale, random: random)
        strings = Strings(locale: locale)
        closeTitle = strings.text("Close")
        goOnTitle = strings.text("Go on")
    }

    // MARK: The night

    public func onAppear() async {
        guard material == nil else { return }
        state = .loading
        do {
            material = try await getNight.execute()
            anotherNight()
        } catch {
            state = .failed(LoadFailure(
                message: strings.text("The Swamp failed to load."), retryTitle: strings.text("Try again")
            ))
        }
    }

    public func anotherNight() {
        guard let material else { return }
        isHere()
        let needs = SwampNight.needs(after: lastNeed)
        let need = needs[random(needs.count)]
        lastNeed = need
        night = SwampNight(need: need)
        calm = 0
        restHands()
        isAside = false
        narrator.begin(with: material.script.opening)
        refresh()
    }

    public func choose(_ id: SwampComfort) {
        let comfort = id.comfort
        guard let material, !isReading, night.offers(comfort), night.current != comfort else { return }
        isHere()
        restHands()
        night.start(comfort)
        isAside = false
        // His own choice takes away the hint to choose.
        narrator.show(hint: nil)
        narrator.follow(with: material.script.comforts[comfort]?.during ?? [])
        refresh()
    }

    public func layDown() {
        guard !isReading, let asleep = night.layDown() else { return }
        isHere()
        tell(asleep)
        refresh()
    }

    /// `seconds` passed on screen. Nothing of his comes of that alone: the baby calms in his arms, and what that or his own
    /// hand has brought shows once the words on screen have been read.
    public func tick(seconds: Double) {
        guard material != nil, !isAway, night.stage != .inCot else { return }
        untouched += seconds
        let handling = handling(seconds: seconds)
        if handling != .still { isHere() }
        let event = night.advance(seconds: seconds, handling: handling)
        narrator.pass(seconds: seconds)
        if event == .gently { owesGently = true }
        speakUp(isAbrupt: handling == .abrupt, hasEased: event == .eased)
        refresh()
    }

    /// He tapped the card: he has read them.
    public func goOn() {
        isHere()
        guard night.stage != .inCot else { return }
        narrator.hasRead()
        speakUp(isAbrupt: false, hasEased: false)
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
        finger = nil
        meter.lift()
        isHere()
        if material != nil { refresh() }
    }

    public func close() {
        isAway = true
        stopSong()
        sensor.stop()
    }

    /// From his first note until he does something else, or the baby shows how it took it.
    var isSinging: Bool { night.current == .song && hasSung && !night.isDone }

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

    /// The sensor runs only while he rocks or gives the bottle.
    private func followSensor() {
        if night.current == .rocking || night.current == .feed, !night.isDone, !isAway { sensor.start() } else { sensor.stop() }
    }
}

// MARK: - Words

extension SwampNightViewModel {
    /// The words on screen say what just happened, or what to do, and wait to be read: until then nothing is offered.
    var isReading: Bool { !isAside && (night.current == nil ? !narrator.isLineSettled : !narrator.isSettled) }
    var isHintRead: Bool { narrator.isHintRead }

    /// The line that waits; or what comes next, once all has been read; or a word about too quick a hand, while it is, or
    /// about a baby that is calmer only for being held.
    private func speakUp(isAbrupt: Bool, hasEased: Bool) {
        narrator.speakUp()
        owesGently = owesGently && isAbrupt
        guard narrator.isLineSettled else { return }
        if narrator.isSettled, let event = night.goOn() {
            tell(event)
        } else if owesGently {
            owesGently = false
            tell(.gently)
        } else if hasEased {
            tell(.eased)
            isAside = true
        }
    }

    private func tell(_ event: SwampNight.Event) {
        guard let script = material?.script else { return }
        isAside = false
        let pool = switch event {
        case .tried(let comfort): script.comforts[comfort]?.tried ?? []
        case .settled(let found): found.flatMap { script.comforts[$0]?.answer } ?? script.awake
        case .drowsy: script.drowsy
        // The last line stays on screen: it waits for nothing.
        case .asleep: night.isFound ? script.foundEndings : script.unfoundEndings
        case .gently: script.gently
        case .eased: script.holding
        }
        narrator.interrupt(with: pool)
    }
}

// MARK: - What the screen shows

extension SwampNightViewModel {
    private func refresh() {
        if night.current == nil { restHands() }
        if isSinging, !isAway { playSong() } else { stopSong() }
        followSensor()
        let isOn = untouched < Self.untouchedSeconds && night.stage != .inCot
        if keepsScreenOn != isOn { keepsScreenOn = isOn }
        // In hundredths: the Swamp glides between them, and isn't asked to change 30 times a second.
        let rounded = (night.calm * 100).rounded() / 100
        if calm != rounded { calm = rounded }
        let change = night.current == .nappy ? night.progress : 0
        if nappy != change { nappy = change }
        // The words of the scene, its hint too, are looked up only when something in it changed.
        guard shown != whatShows else { return }
        narrator.show(hint: hint)
        shown = whatShows
        state = .playing(scene)
    }

    private var whatShows: Shown {
        Shown(
            stage: night.stage, mood: night.mood, current: night.current, isDone: night.isDone, isSinging: isSinging,
            isReading: isReading, isHintRead: isHintRead
        )
    }
}
