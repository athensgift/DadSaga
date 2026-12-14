#if os(macOS)
import AVFoundation
@testable import FilmKit
import FilmTestSupport
import Foundation
import Synchronization
import Testing

extension FilmKitTests {
    /// The writer failing part-way through a film, on a real disk that fills or goes away under it.
    @Suite("The writer failing mid-film")
    struct FullDiskTests {
        let encoder = FilmEncoder()

        @Test(
            "Given a disk that fills mid-film, when encoding, then it fails as out of space and gives all its room back",
            arguments: [false, true]
        )
        func diskFillsMidFilm(withMusic: Bool) async throws {
            let volume = try SmallVolume.mount()
            defer { volume.eject() }
            let tone = Fixture.temporaryURL(extension: "caf")
            try FilmTone.write(seconds: 1, to: tone)
            defer { try? FileManager.default.removeItem(at: tone) }
            try volume.fill(leaving: 96 * 1024)
            let freeBefore = try volume.freeBytes
            let url = volume.root.appending(path: "film.mp4")
            let written = Mutex(0)
            // Noise in every frame, so the film needs far more than the room left.
            let clips = (0..<20).map { index in
                FilmClip(frames: 30, picture: .image { FilmPhoto(try Self.noise(seed: index)) })
            }
            let timeline = FilmTimeline(spec: Fixture.portrait, clips: clips, music: withMusic ? FilmMusic(url: tone) : nil)

            await #expect(throws: FilmError.notEnoughSpace) {
                try await encoder.encode(timeline, to: url) { _ in written.withLock { $0 += 1 } }
            }
            #expect(written.withLock { $0 } > 0, "the disk filled before the first frame")
            let leftovers = try await volume.leftoversOnceSettled()
            #expect(leftovers.isEmpty, "\(leftovers)")
            #expect(try volume.freeBytes >= freeBefore)
        }

        @Test("Given a disk that goes away while the film is written, when encoding, then it fails with the writer's error")
        func diskGoesAwayMidFilm() async throws {
            let volume = try SmallVolume.mount()
            defer { volume.eject(force: true) }
            let url = volume.root.appending(path: "film.mp4")
            let (firstClipWritten, wrote) = AsyncStream<Void>.makeStream()
            let (diskGone, pulled) = AsyncStream<Void>.makeStream()
            // The second clip's photo waits until the disk is gone, so the rest of the film is written to nothing.
            let clips = Fixture.solids([Fixture.red]) + [FilmClip(frames: 30, picture: .image {
                for await _ in diskGone { break }
                return FilmPhoto(try Self.noise(seed: 0))
            })]
            let task = Task { [encoder] in
                try await encoder.encode(FilmTimeline(spec: Fixture.portrait, clips: clips), to: url) { value in
                    if value >= 30.0 / 61.0 { wrote.yield() }
                }
            }
            for await _ in firstClipWritten { break }
            volume.eject(force: true)
            pulled.yield()

            let error = await #expect(throws: (any Error).self) { try await task.value }
            #expect(error as? FilmError != .notEnoughSpace)
            #expect(!(error is CancellationError))
            // The folder the disk was on went with it; neither the film nor the probe made it again.
            #expect(!FileManager.default.fileExists(atPath: volume.root.path))
        }

        @Test(
            "Given an unknown writer error, when the room left is just under or over the probe, then only under is out of space",
            arguments: [(FilmEncoder.probeBytes - 8 * 1024, true), (FilmEncoder.probeBytes + 32 * 1024, false)]
        )
        func probeBoundary(free: Int, isFull: Bool) throws {
            let volume = try SmallVolume.mount()
            defer { volume.eject() }
            try volume.fill(leaving: free)
            let url = volume.root.appending(path: "film.mp4")

            #expect(FilmEncoder.ranOutOfSpace(AVError(.unknown), writerError: AVError(.unknown), beside: url) == isFull)
            let leftovers = try volume.leftovers
            #expect(leftovers.isEmpty, "\(leftovers)")
        }

        @Test("Given a full disk, when a track failed but the writer did not, then it is that failure, not out of space")
        func trackFailureOnAFullDiskIsNotSpace() throws {
            let volume = try SmallVolume.mount()
            defer { volume.eject() }
            try volume.fill(leaving: 0)
            let url = volume.root.appending(path: "film.mp4")

            #expect(!FilmEncoder.ranOutOfSpace(Fixture.Failure(), writerError: nil, beside: url))
        }

        /// A picture that doesn't compress: every pixel its own grey.
        private static func noise(seed: Int) throws -> CGImage {
            var state = UInt64(seed + 1) &* 6_364_136_223_846_793_005
            return try Fixture.image(width: 180, height: 320) { _, _ in
                state = state &* 6_364_136_223_846_793_005 &+ 1_442_695_040_888_963_407
                let value = UInt8(state >> 56)
                return Fixture.Paint(red: value, green: 255 - value, blue: value / 2)
            }
        }
    }
}
#endif
