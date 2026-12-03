import Application
import Foundation
import Testing

/// When a photo was taken: its wall clock on that day in the device's zone (ADR-0101 §4).
@Suite("GetPhotoTakenDateUseCase")
struct GetPhotoTakenDateUseCaseTests {
    struct StubReader: PhotoTakenTimeReader {
        let time: DateComponents?

        func takenTime(of imageData: Data) async -> DateComponents? {
            time
        }
    }

    func zone(_ identifier: String) throws -> TimeZone {
        try #require(TimeZone(identifier: identifier))
    }

    func date(_ time: DateComponents?, in zone: TimeZone) async -> Date? {
        await DefaultGetPhotoTakenDateUseCase(reader: StubReader(time: time), timeZone: zone).execute(imageData: Data())
    }

    func time(_ year: Int, _ month: Int, _ day: Int, _ hour: Int = 18, _ minute: Int = 5) -> DateComponents {
        DateComponents(year: year, month: month, day: day, hour: hour, minute: minute, second: 12)
    }

    @Test("Given a photo's time, when read in Athens and in Auckland, then each keeps the photo's own wall clock")
    func wallClockInTheDevicesZone() async throws {
        for identifier in ["Europe/Athens", "Pacific/Auckland"] {
            let zone = try zone(identifier)
            var calendar = Calendar(identifier: .gregorian)
            calendar.timeZone = zone
            let read = try #require(await date(time(2026, 3, 14, 23, 50), in: zone))
            let shown = calendar.dateComponents([.year, .month, .day, .hour, .minute, .second], from: read)
            #expect(shown == time(2026, 3, 14, 23, 50))
        }
    }

    @Test("Given a day that doesn't exist, when read, then there is no date")
    func impossibleDays() async throws {
        let athens = try zone("Europe/Athens")
        #expect(await date(time(2026, 2, 30), in: athens) == nil)
        #expect(await date(time(2026, 13, 1), in: athens) == nil)
        #expect(await date(time(2026, 3, 14, 24, 0), in: athens) == nil)
        #expect(await date(DateComponents(year: 2026, month: 3), in: athens) == nil)
    }

    @Test("Given a photo that says no time, when read, then there is no date")
    func noTime() async throws {
        #expect(await date(nil, in: try zone("Europe/Athens")) == nil)
    }

    @Test("Given a time a clock change skipped, when read, then it is kept on its own day, or gives none")
    func skippedTimeStaysOnItsDay() async throws {
        let athens = try zone("Europe/Athens")
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = athens
        // Clocks went forward at 03:00 on 29 March 2026 in Athens: 03:30 is that day's 04:30.
        let read = try #require(await date(time(2026, 3, 29, 3, 30), in: athens))
        #expect(calendar.component(.day, from: read) == 29)
        // Samoa skipped 30 December 2011 whole: a photo can't have been taken on it there.
        #expect(await date(time(2011, 12, 30, 12, 0), in: try zone("Pacific/Apia")) == nil)
    }
}
