import Application
import Domain
import Foundation
import Localization
import Observation

/// Plays one night in the Swamp after another (ADR-0133). The rules are Domain's `SwampNight` and `RockingMeter`; this
/// picks the words, reads his gestures, and starts and stops the sensor and the song. The view calls `tick` about 30
/// times a second, so there is no clock here.
@MainActor
@Observable
public final class SwampNightViewModel: Identifiable {
    /// Degrees a finger counts for, across the whole picture: as it rocks or tips the bottle, and as it strokes.
    static let degreesAcross = 60.0
    static let strokeDegrees = 40.0
    /// The finger's way for a whole change of the nappy, in widths of the drawing: two easy strokes.
    nonisolated static let nappyWidths = 1.1
    /// Degrees the bottle is tipped by.
    static let pourDegrees = 12.0
    static let noteSeconds = 0.5
    /// As long as the song lasts with no gesture of his.
    private static let songSeconds = 20.0
    private static let songVolume = 0.4
    /// A line about what the baby made of something stays this long before the next event's.
    private static let readingSeconds = 2.5
    /// With nothing happening, a new line about this often.
    private static let quietSeconds = 9.0
    static let swingSeconds = 2.4
    static let widestSway = 7.0

    public private(set) var state = SwampNightState.loading
    public private(set) var line: SwampNightLine?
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
    public let closeTitle: String

    @ObservationIgnored private let getNight: any GetSwampNightUseCase
    @ObservationIgnored let sensor: any RockingSensing
    @ObservationIgnored private let music: any SagaMusicPreviewing
    @ObservationIgnored private let locale: Locale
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

    /// The finger on the picture; `nil` while it is up.
    @ObservationIgnored var finger: Finger?
    /// Seconds of the gesture he is making, for the notes and the heartbeat.
    @ObservationIgnored var gestureSeconds = 0.0
    /// Seconds left of the swing "Rock once" gave.
    @ObservationIgnored var swingLeft = 0.0
    /// Where the phone rests in his hand: the deck leans by the difference.
    @ObservationIgnored var restingTilt: Double?
    @ObservationIgnored var rockingSeconds = 0.0
    @ObservationIgnored var swingSide = 0.0

    /// What of the night the scene is made from.
    private struct Shown: Equatable {
        let stage: SwampNight.Stage
        let mood: SwampNight.Mood
        let current: Comfort?

        init(_ night: SwampNight) {
            stage = night.stage
            mood = night.mood
            current = night.current
        }
    }

    @ObservationIgnored private var lineAge = 0.0
    @ObservationIgnored private var holdsLine = false
    @ObservationIgnored private var isSayingGently = false
    @ObservationIgnored private var waitingPool: [SwampLine]?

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
        self.locale = locale
        self.random = random
        strings = Strings(locale: locale)
        closeTitle = strings.text("Close")
    }

    /// Whether a night is being played: the screen stays on.
    public var isPlaying: Bool {
        if case .playing(let scene) = state { scene.ending == nil } else { false }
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
        stopSong()
        let needs = SwampNight.needs(after: lastNeed)
        let need = needs[random(needs.count)]
        lastNeed = need
        night = SwampNight(need: need)
        waitingPool = nil
        calm = 0
        restHands()
        say(material.script.opening)
        refresh()
    }

    public func choose(_ id: SwampComfort) {
        let comfort = id.comfort
        guard let material, night.offers(comfort), night.current != comfort else { return }
        stopSong()
        restHands()
        night.start(comfort)
        waitingPool = nil
        say(material.script.comforts[comfort]?.during ?? [])
        if comfort == .song { playSong() }
        refresh()
    }

    public func layDown() {
        stopSong()
        handle(night.layDown())
        refresh()
    }

    /// `seconds` passed on screen.
    public func tick(seconds: Double) {
        guard material != nil, !isAway, night.stage != .inCot else { return }
        let handling = handling(seconds: seconds)
        let events = night.advance(seconds: seconds, handling: handling)
        lineAge += seconds
        handle(events)
        if events.isEmpty { speakUp(handling: handling) }
        refresh()
    }

    // MARK: Leaving and coming back

    /// The app left the screen: nothing moves or sounds until it is back.
    public func appIsActive(_ isActive: Bool) {
        guard isAway == isActive else { return }
        isAway = !isActive
        // The system may have taken the finger's drag without saying it ended.
        finger = nil
        meter.lift()
        if isAway { stopSong() } else if night.current == .song { playSong() }
        followSensor()
    }

    public func close() {
        isAway = true
        stopSong()
        sensor.stop()
    }

    private func playSong() {
        guard let lullaby = material?.lullaby else { return }
        song = Task { [music] in
            await music.play(lullaby, seconds: Self.songSeconds, volume: Self.songVolume)
        }
    }

    private func stopSong() {
        song?.cancel()
        song = nil
    }

    /// The sensor runs only while he rocks or gives the bottle.
    private func followSensor() {
        if night.current == .rocking || night.current == .feed, !isAway { sensor.start() } else { sensor.stop() }
    }
}

// MARK: - Words

extension SwampNightViewModel {
    private func handle(_ events: [SwampNight.Event]) {
        guard let script = material?.script else { return }
        for event in events {
            switch event {
            case .tried(let comfort):
                say(script.comforts[comfort]?.tried ?? [], holds: true)
            case .settled(let found):
                follow(with: found.flatMap { script.comforts[$0]?.answer } ?? script.awake)
            case .gently:
                say(script.gently)
                isSayingGently = true
            case .drowsy:
                follow(with: script.drowsy)
            case .asleep:
                // The last line stays on screen: it waits for nothing.
                waitingPool = nil
                say(night.isFound ? script.foundEndings : script.unfoundEndings)
            }
        }
    }

    /// Says it now, or as soon as the line on screen has been there long enough to read.
    private func follow(with pool: [SwampLine]) {
        if holdsLine, lineAge < Self.readingSeconds {
            waitingPool = pool
        } else {
            say(pool, holds: true)
        }
    }

    /// The line that was waiting, or a new one after a quiet while.
    private func speakUp(handling: Handling) {
        guard let script = material?.script else { return }
        if let pool = waitingPool {
            guard lineAge >= Self.readingSeconds else { return }
            waitingPool = nil
            say(pool, holds: true)
        } else if isSayingGently {
            // Calm again: back to what he is doing.
            guard lineAge >= Self.readingSeconds, handling != .abrupt else { return }
            say(night.current.flatMap { script.comforts[$0]?.during } ?? script.holding)
        } else if night.current == nil, lineAge >= Self.quietSeconds {
            switch night.stage {
            case .crying: say(script.holding)
            case .awake: say(script.awake)
            case .drowsy, .inCot: break
            }
        }
    }

    /// One of the pool's lines, never the one on screen while there is another.
    private func say(_ pool: [SwampLine], holds: Bool = false) {
        let texts = pool.map { $0.text.resolved(for: locale) }
        let others = texts.filter { $0 != line?.text }
        let choices = others.isEmpty ? texts : others
        guard !choices.isEmpty else { return }
        line = SwampNightLine(id: (line?.id ?? 0) + 1, text: choices[random(choices.count)])
        lineAge = 0
        holdsLine = holds
        isSayingGently = false
    }
}

// MARK: - What the screen shows

extension SwampNightViewModel {
    private func refresh() {
        if night.current == nil { restHands() }
        // The song ends with the step.
        if night.current != .song { stopSong() }
        followSensor()
        // In hundredths: the Swamp glides between them, and isn't asked to change 30 times a second.
        let rounded = (night.calm * 100).rounded() / 100
        if calm != rounded { calm = rounded }
        let change = night.current == .nappy ? night.progress : 0
        if nappy != change { nappy = change }
        // The words of the scene are looked up only when something in it changed.
        let now = Shown(night)
        guard shown != now else { return }
        shown = now
        state = .playing(scene)
    }
}
