import Domain
import Foundation
@testable import Presentation
import Testing

// One gesture for each thing he does (ADR-0133 §5).
extension SwampNightViewModelTests {
    // MARK: Rocking

    @Test("Given the phone swung gently, when he rocks, then the deck sways with it and each end of a swing taps")
    func gentleTilt() async {
        let sut = await makeSUT()
        start(.rock, sut)
        var widest = 0.0
        for frame in 0..<(6 * 30) {
            sensor.reading = RockingSample(tilt: 10 * sin(Double(frame) / 30 * 2 * .pi / 2.5))
            sut.tick(seconds: 1 / 30)
            widest = max(widest, abs(sut.sway))
        }
        #expect(widest > 2)
        #expect(sut.taps >= 3)
    }

    @Test("Given an abrupt move, when he rocks, then gently comes once the words are read, and nothing is lost")
    func abrupt() async {
        let sut = await makeSUT()
        start(.rock, sut)
        sut.act()
        sensor.reading = RockingSample(tilt: 0)
        play(sut, seconds: 2)
        let progress = sut.night.progress, taps = sut.taps
        sensor.reading = RockingSample(tilt: 0, jolt: 2)
        play(sut, seconds: 1)
        #expect(sut.line?.text == "rocking.during 1")
        #expect(abs(sut.sway) < 0.1)
        #expect(sut.night.progress == progress)
        #expect(sut.taps == taps)
        play(sut, seconds: 1.5)
        #expect(sut.line?.text == "gently 1")

        // The rest of the button's swing, once it is calm.
        sensor.reading = RockingSample(tilt: 0)
        play(sut, seconds: 3)
        #expect(sut.night.progress > progress)
        #expect(sut.line?.text == "gently 1")
    }

    @Test("Given a device with no sensor, when he drags or taps Rock once, then the rocking is as good")
    func withoutSensor() async throws {
        sensor.isAvailable = false
        let dragged = await makeSUT()
        start(.rock, dragged)
        #expect(try scene(dragged).help?.hint == "Drag slowly across the picture, from side to side.")
        for frame in 0..<(9 * 30) {
            dragged.touch(x: 0.5 + 0.2 * sin(Double(frame) / 30 * 2 * .pi / 2.5), y: 0.5)
            dragged.tick(seconds: 1 / 30)
        }
        dragged.touchEnded()
        dragged.goOn()
        #expect(try scene(dragged).mood == .awake)

        let tapped = await makeSUT()
        start(.rock, tapped)
        tapped.act()
        var widest = 0.0
        play(tapped, seconds: 4) {
            widest = max(widest, abs(tapped.sway))
            return false
        }
        #expect(widest > 3)
        #expect(tapped.sway == 0, "one swing, and it waits")
        tapped.act()
        tapped.act()
        play(tapped, seconds: 6)
        #expect(try scene(tapped).mood == .awake)
    }

    @Test("Given the sensor, when he stops rocking in any way, then it stops too")
    func sensorRunsOnlyWhileRocking() async {
        let sut = await makeSUT()
        #expect(!sensor.isRunning)
        start(.rock, sut)
        #expect(sensor.isRunning)
        start(.hug, sut)
        #expect(!sensor.isRunning)
        start(.feed, sut)
        #expect(sensor.isRunning)
        start(.nappy, sut)
        #expect(!sensor.isRunning)

        start(.rock, sut)
        sut.appIsActive(false)
        #expect(!sensor.isRunning)
        let calm = sut.calm
        play(sut, seconds: 5)
        #expect(sut.calm == calm, "the night waits for him")
        sut.appIsActive(true)
        #expect(sensor.isRunning)

        sut.close()
        play(sut, seconds: 1)
        #expect(!sensor.isRunning)
    }

    @Test("Given a drag the system interrupted, when he is back and tilts, then the deck follows the phone")
    func interruptedDrag() async {
        let sut = await makeSUT()
        start(.rock, sut)
        sut.touch(x: 0.5, y: 0.5)
        sut.appIsActive(false)
        sut.appIsActive(true)
        var widest = 0.0
        for frame in 0..<(5 * 30) {
            sensor.reading = RockingSample(tilt: 14 * sin(Double(frame) / 30 * 2 * .pi / 2.5))
            sut.tick(seconds: 1 / 30)
            widest = max(widest, abs(sut.sway))
        }
        #expect(widest > 3, "the deck follows the phone")
    }

    // MARK: The other gestures

    @Test("Given a nappy, when he slides it twice across the picture, then it is changed, and the way back undoes nothing")
    func slidingTheNappy() async throws {
        let sut = await makeSUT()
        start(.nappy, sut)
        for _ in 0..<2 {
            for step in 0...12 {
                sut.touch(x: 0.2 + 0.05 * Double(step), y: 0.5)
                sut.tick(seconds: 1 / 30)
            }
            sut.touchEnded()
        }
        #expect(sut.nappy == 1)
        sut.goOn()
        #expect(sut.line?.text == "nappy.tried 1")
    }

    @Test("Given a song, when he strokes the picture slowly, then notes leave his finger; held still, none do")
    func stroking() async {
        let sut = await makeSUT()
        start(.sing, sut)
        for frame in 0..<90 {
            sut.touch(x: 0.3, y: 0.2 + 0.01 * Double(frame))
            sut.tick(seconds: 1 / 30)
        }
        #expect((4...7).contains(sut.notes))
        #expect(sut.taps == sut.notes)
        play(sut, seconds: 1)
        let notes = sut.notes
        play(sut, seconds: 2)
        #expect(sut.notes == notes)
    }

    @Test("Given one abrupt stroke, when he touches softly later, then nothing is said of it")
    func softAfterAbrupt() async {
        let sut = await makeSUT()
        start(.sing, sut)
        for frame in 0..<10 {
            sut.touch(x: 0.3, y: frame.isMultiple(of: 2) ? 0.2 : 0.8)
            sut.tick(seconds: 1 / 30)
        }
        sut.touchEnded()
        play(sut, seconds: 5)
        sut.touch(x: 0.6, y: 0.4)
        play(sut, seconds: 1)
        #expect(sut.line?.text == "song.during 1")
    }

    @Test("Given a thumb resting on the picture, when he tilts the phone, then the deck still follows it")
    func restingThumb() async {
        let sut = await makeSUT()
        sensor.reading = RockingSample(tilt: 0)
        start(.rock, sut)
        var widest = 0.0
        for frame in 0..<90 {
            // It shakes a little, as a thumb does.
            sut.touch(x: frame.isMultiple(of: 2) ? 0.5 : 0.51, y: 0.5)
            sensor.reading = RockingSample(tilt: 12 * sin(Double(frame) / 30 * 2 * .pi / 2.5))
            sut.tick(seconds: 1 / 30)
            widest = max(widest, abs(sut.sway))
        }
        #expect(widest > 3)
        #expect(sut.line?.text == "rocking.during 1")
    }

    @Test("Given a cuddle, when his finger rests on the picture, then the baby is closer and a heart beats, until he lifts it")
    func holdingClose() async {
        let sut = await makeSUT()
        start(.hug, sut)
        play(sut, seconds: 1)
        #expect(!sut.isHeldClose)
        #expect(sut.taps == 0)
        sut.touch(x: 0.3, y: 0.5)
        play(sut, seconds: 3)
        #expect(sut.isHeldClose)
        #expect(sut.taps == 6)
        sut.touchEnded()
        play(sut, seconds: 1)
        #expect(!sut.isHeldClose)
        #expect(sut.taps == 6)
    }

    @Test("Given the bottle, when he tips the phone or drags and holds, then it pours, and an abrupt move says gently")
    func tippingTheBottle() async throws {
        let sut = await makeSUT()
        sensor.reading = RockingSample(tilt: 20)
        start(.feed, sut)
        #expect(sut.line?.text == "feed.during 1")
        #expect(try scene(sut).picture == .feeding)
        play(sut, seconds: 1)
        #expect(sut.pour < 0.01, "where the phone was as he began is level")
        for tilt in 20...34 {
            sensor.reading = RockingSample(tilt: Double(tilt))
            play(sut, seconds: 0.1)
        }
        play(sut, seconds: 1)
        #expect(sut.pour > 0.95)

        sensor.reading = RockingSample(tilt: 34, jolt: 2)
        play(sut, seconds: 2)
        #expect(sut.pour < 0.05)
        #expect(sut.line?.text == "gently 1")

        sensor.reading = nil
        let dragged = await makeSUT()
        start(.feed, dragged)
        for step in 0...10 {
            dragged.touch(x: 0.5 - 0.025 * Double(step), y: 0.5)
            play(dragged, seconds: 0.1)
        }
        play(dragged, seconds: 1)
        #expect(dragged.pour > 0.95)
    }
}
