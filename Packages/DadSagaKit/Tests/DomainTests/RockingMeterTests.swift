import Domain
import Foundation
import Testing

@Suite("RockingMeter")
struct RockingMeterTests {
    /// Reads a phone swung `degrees` to each side, once every `period` seconds.
    private func swing(
        _ meter: inout RockingMeter, degrees: Double, period: Double, rate: Double, for seconds: Double = 6
    ) -> [Handling] {
        (0..<Int(seconds * rate)).map { index in
            let time = Double(index) / rate
            return meter.read(RockingSample(tilt: degrees * sin(time * 2 * .pi / period)), seconds: 1 / rate)
        }
    }

    @Test("Given a slow swing, when reading it at any rate, then it is gentle throughout", arguments: [15.0, 30, 60])
    func slowSwing(rate: Double) {
        var meter = RockingMeter()
        let readings = swing(&meter, degrees: 12, period: 3, rate: rate)
        // The first moments have nothing to compare with yet.
        #expect(readings.dropFirst(Int(rate / 2)).allSatisfy { $0 == .gentle })
    }

    @Test("Given a hard, fast swing, when reading it at any rate, then it is abrupt", arguments: [15.0, 30, 60])
    func fastSwing(rate: Double) {
        var meter = RockingMeter()
        let readings = swing(&meter, degrees: 40, period: 0.8, rate: rate)
        #expect(readings.dropFirst(Int(rate / 2)).allSatisfy { $0 == .abrupt })
    }

    @Test("Given a phone at rest in a hand, when reading it, then it is still")
    func atRest() {
        var meter = RockingMeter()
        let readings = swing(&meter, degrees: 0.3, period: 2, rate: 30)
        #expect(readings.allSatisfy { $0 == .still })
    }

    @Test("Given the noise of a sensor at rest, when reading it at any rate, then it is still", arguments: [15.0, 30, 60])
    func noise(rate: Double) {
        var meter = RockingMeter()
        let readings = (0..<Int(rate * 5)).map { index in
            meter.read(RockingSample(tilt: index.isMultiple(of: 2) ? 0.1 : -0.1), seconds: 1 / rate)
        }
        #expect(readings.allSatisfy { $0 == .still })
    }

    @Test("Given an abrupt drag, when the finger lifts and comes down elsewhere, then it is still abrupt for its second")
    func liftedFinger() {
        var meter = RockingMeter()
        _ = swing(&meter, degrees: 40, period: 0.8, rate: 30, for: 2)
        meter.lift()
        #expect(meter.read(RockingSample(tilt: 30), seconds: 1 / 30) == .abrupt)
        #expect(meter.read(RockingSample(tilt: 30), seconds: 1 / 30) == .abrupt)

        var calm = RockingMeter()
        _ = calm.read(RockingSample(tilt: -30), seconds: 1 / 30)
        calm.lift()
        _ = calm.read(RockingSample(tilt: 30), seconds: 1 / 30)
        #expect(calm.read(RockingSample(tilt: 30), seconds: 1 / 30) == .still)
    }

    @Test("Given an abrupt drag, when the finger stays up for a second, then the next one starts calm")
    func restedFinger() {
        var meter = RockingMeter()
        _ = swing(&meter, degrees: 40, period: 0.8, rate: 30, for: 2)
        #expect(meter.rest(seconds: 0.5) == .abrupt)
        #expect(meter.rest(seconds: 0.6) == .still)
        #expect(meter.read(RockingSample(tilt: 30), seconds: 1 / 30) == .still)
    }

    @Test("Given a jolt, when the phone is calm again, then it stays abrupt for a second and gentle rocking counts after")
    func jolt() {
        var meter = RockingMeter()
        _ = swing(&meter, degrees: 12, period: 3, rate: 30, for: 2)
        #expect(meter.read(RockingSample(tilt: 0, jolt: 0.9), seconds: 1 / 30) == .abrupt)

        let after = swing(&meter, degrees: 12, period: 3, rate: 30, for: 3)
        #expect(after.prefix(25).allSatisfy { $0 == .abrupt })
        #expect(after.suffix(45).allSatisfy { $0 == .gentle })
    }

    @Test("Given the phone at any angle, when the first sample comes or it starts afresh, then it isn't a move")
    func firstSample() {
        var meter = RockingMeter()
        #expect(meter.read(RockingSample(tilt: 80), seconds: 1 / 30) == .still)
        meter.reset()
        #expect(meter.read(RockingSample(tilt: -80), seconds: 1 / 30) == .still)
        #expect(meter.read(RockingSample(tilt: -80), seconds: 1 / 30) == .still)
    }
}
