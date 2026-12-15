import Application
import Domain
import Foundation
import Localization
import Observation

/// Plays one night in the Swamp after another (ADR-0133). The rules are Domain's `SwampNight` and `RockingMeter`; this
/// picks the words, joins the phone's tilt, the dad's finger and "Rock once" into one rocking, and starts and stops the
/// sensor and the song. The view calls `tick` about 30 times a second, so there is no clock here.
@MainActor
@Observable
public final class SwampNightViewModel: Identifiable {
    /// Degrees the finger's drag counts for, across the whole picture.
    private static let degreesAcross = 60.0
    private static let songSeconds = 12.0
    private static let songVolume = 0.4
    /// A line about what the baby made of something stays this long before the next event's.
    private static let readingSeconds = 2.5
    /// With nothing happening, a new line about this often.
    private static let quietSeconds = 9.0
    private static let swingSeconds = 2.4
    private static let widestSway = 7.0

    public private(set) var state = SwampNightState.loading
    public private(set) var line: SwampNightLine?
    /// 0 while the baby cries hard, 1 asleep.
    public private(set) var calm = 0.0
    /// Degrees the deck leans to the right as he rocks.
    public private(set) var sway = 0.0
    /// Goes up at each end of a gentle swing, for a soft tap.
    public private(set) var swings = 0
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
    @ObservationIgnored private(set) var night = SwampNight(need: .hug)
    @ObservationIgnored private var lastNeed: Comfort?
    @ObservationIgnored private var meter = RockingMeter()
    @ObservationIgnored private var song: Task<Void, Never>?
    @ObservationIgnored private var isAway = false
    @ObservationIgnored private var shown: Shown?

    /// The finger's place, in degrees; `nil` while it is up.
    @ObservationIgnored private var dragTilt: Double?
    /// Seconds left of the swing "Rock once" gave.
    @ObservationIgnored private var swingLeft = 0.0
    /// Where the phone rests in his hand: the deck leans by the difference.
    @ObservationIgnored private var restingTilt: Double?
    @ObservationIgnored private var rockingSeconds = 0.0
    @ObservationIgnored private var swingSide = 0.0

    /// What of the night the scene is made from.
    private struct Shown: Equatable {
        let stage: SwampNight.Stage
        let mood: SwampNight.Mood
        let current: Comfort?
        let progress: Double

        init(_ night: SwampNight) {
            stage = night.stage
            mood = night.mood
            current = night.current
            // Only the nappy's picture moves with it.
            progress = night.current == .nappy ? night.progress : 0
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
        restPhone()
        say(material.script.opening)
        refresh()
    }

    public func choose(_ id: SwampComfort) {
        let comfort = id.comfort
        guard let material, night.offers(comfort), night.current != comfort else { return }
        stopSong()
        restPhone()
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
        let rocking = night.current == .rocking ? rock(seconds: seconds) : .still
        let events = night.advance(seconds: seconds, rocking: rocking)
        lineAge += seconds
        handle(events)
        if events.isEmpty { speakUp(rocking: rocking) }
        refresh()
    }

    // MARK: Rocking

    /// The finger has moved this far across the picture since it came down, as a part of the picture's width.
    public func drag(across part: Double) {
        guard night.current == .rocking else { return }
        if dragTilt == nil { meter.lift() }
        dragTilt = part * Self.degreesAcross
    }

    public func dragEnded() {
        guard dragTilt != nil else { return }
        dragTilt = nil
        meter.lift()
    }

    /// One gentle swing, for a dad who neither tilts nor drags.
    public func rockOnce() {
        guard night.current == .rocking else { return }
        swingLeft = Self.swingSeconds
    }

    private func rock(seconds: Double) -> Rocking {
        rockingSeconds += seconds
        let sample = dragTilt.map { RockingSample(tilt: $0) } ?? sensor.sample()
        var rocking = Rocking.still
        if let sample {
            rocking = meter.read(sample, seconds: seconds)
        } else {
            meter.lift()
            restingTilt = nil
        }
        // "Rock once" swings by itself; a hand that moves abruptly still stops it.
        let isSwinging = swingLeft > 0
        swingLeft = max(0, swingLeft - seconds)
        if isSwinging, rocking == .still { rocking = .gentle }

        let lean: Double = if rocking == .abrupt {
            0
        } else if isSwinging {
            Self.wave(1 - swingLeft / Self.swingSeconds) * 5
        } else if rocking == .gentle, let sample {
            leaning(sample.tilt, seconds: seconds)
        } else {
            // Sitting still, the hero rocks by himself.
            Self.wave(rockingSeconds / 4) * 2
        }
        sway += (min(Self.widestSway, max(-Self.widestSway, lean)) - sway) * min(1, seconds * 8)
        tap(rocking)
        return rocking
    }

    /// How far the phone leans from where it rests in his hand, which follows him slowly.
    private func leaning(_ tilt: Double, seconds: Double) -> Double {
        if dragTilt != nil { return tilt / 3 }
        let resting = restingTilt ?? tilt
        restingTilt = resting + (tilt - resting) * min(1, seconds / 3)
        return (tilt - resting) / 2
    }

    private func tap(_ rocking: Rocking) {
        guard rocking == .gentle, abs(sway) > 1.5 else { return }
        let side: Double = sway > 0 ? 1 : -1
        if side != swingSide, swingSide != 0 { swings += 1 }
        swingSide = side
    }

    /// From -1 to 1 and back, once every turn.
    private static func wave(_ turns: Double) -> Double { sin(turns * 2 * .pi) }

    private func restPhone() {
        meter.reset()
        dragTilt = nil
        swingLeft = 0
        restingTilt = nil
        rockingSeconds = 0
        swingSide = 0
        sway = 0
    }

    // MARK: Leaving and coming back

    /// The app left the screen: nothing moves or sounds until it is back.
    public func appIsActive(_ isActive: Bool) {
        guard isAway == isActive else { return }
        isAway = !isActive
        // The system may have taken the finger's drag without saying it ended.
        dragTilt = nil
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

    /// The sensor runs only while he rocks.
    private func followSensor() {
        if night.current == .rocking, !isAway { sensor.start() } else { sensor.stop() }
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
    private func speakUp(rocking: Rocking) {
        guard let script = material?.script else { return }
        if let pool = waitingPool {
            guard lineAge >= Self.readingSeconds else { return }
            waitingPool = nil
            say(pool, holds: true)
        } else if isSayingGently {
            // Calm again: back to what he is doing.
            guard lineAge >= Self.readingSeconds, rocking != .abrupt else { return }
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
        if night.current != .rocking, sway != 0 { restPhone() }
        followSensor()
        // In hundredths: the Swamp glides between them, and isn't asked to change 30 times a second.
        let rounded = (night.calm * 100).rounded() / 100
        if calm != rounded { calm = rounded }
        // The words of the scene are looked up only when something in it changed.
        let now = Shown(night)
        guard shown != now else { return }
        shown = now
        state = .playing(scene)
    }
}
