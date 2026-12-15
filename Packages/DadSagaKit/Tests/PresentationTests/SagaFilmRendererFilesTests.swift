import Application
import AVFoundation
import FilmTestSupport
import Foundation
@testable import Presentation
import Testing

/// The renderer's files: their names, and which go when (ADR-0130).
extension SagaFilmRendererTests {
    @Test("Given a script with the film's file name, when rendering, then the file has that name and says no place")
    func fileNameAndMetadata() async throws {
        let film = script([scene(FilmCards.chapter, seconds: 0.5)], fileName: "DadSaga-Anna.mp4")
        let url = try await small().render(film) { _ in }

        #expect(url.lastPathComponent == "DadSaga-Anna.mp4")
        #expect(url.deletingLastPathComponent().deletingLastPathComponent().path == directory.path)
        let asset = AVURLAsset(url: url)
        var items = try await asset.load(.metadata)
        for format in try await asset.load(.availableMetadataFormats) {
            items += try await asset.loadMetadata(for: format)
        }
        let keys = items.compactMap { $0.identifier?.rawValue.lowercased() }
        #expect(!keys.contains { $0.contains("location") || $0.contains("gps") || $0.contains("creationdate") }, "\(keys)")
    }

    @Test("Given an earlier film, when rendering the next, then both exist; when discarding one, only that one goes")
    func filmsOfTheirOwn() async throws {
        let renderer = small()
        let scenes = [scene(FilmCards.chapter, seconds: 0.5)]
        let earlier = try await renderer.render(script(scenes, fileName: "film.mp4")) { _ in }

        let later = try await renderer.render(script(scenes, fileName: "film.mp4")) { _ in }

        #expect(films().count == 2)
        await renderer.discard(earlier)
        await renderer.discard(earlier)
        #expect(!FileManager.default.fileExists(atPath: earlier.deletingLastPathComponent().path))
        #expect(try await FilmProbe.frameCount(later) == 15)
    }

    @Test("Given films a crash left behind, when discarding the leftovers, then none is left")
    func leftovers() async throws {
        let renderer = small()
        for name in ["first.mp4", "second.mp4"] {
            _ = try await renderer.render(script([scene(FilmCards.chapter, seconds: 0.5)], fileName: name)) { _ in }
        }

        await renderer.discardLeftoverFilms()
        await renderer.discardLeftoverFilms()

        #expect(!FileManager.default.fileExists(atPath: directory.path))
    }

    @Test("Given a film being rendered, when an earlier sheet closes meanwhile, then the film is made and its file is there")
    func earlierSheetCloses() async throws {
        let renderer = small()
        let getFilm = FakeGetSagaFilm()
        let earlier = SagaFilmViewModel(
            request: SagaFilmRequest(childID: nil),
            useCases: SagaFilmViewModel.UseCases(
                getFilm: getFilm,
                setDates: DefaultSetSagaFilmDatesUseCase(repository: getFilm.choices),
                setMusic: DefaultSetSagaFilmMusicUseCase(repository: getFilm.choices),
                choosePhotos: KeepFilmPhotos()
            ),
            renderer: renderer,
            previewer: FakeMusicPreviewer()
        )
        let its = try await renderer.render(script([scene(FilmCards.chapter, seconds: 0.5)])) { _ in }
        var closing: Task<Void, Never>?

        let url = try await renderer.render(script([scene(FilmCards.chapter, seconds: 4)])) { _ in
            guard closing == nil else { return }
            closing = Task {
                await earlier.close()
                await renderer.discard(its)
            }
        }
        await closing?.value

        #expect(closing != nil)
        #expect(films().count == 1)
        #expect(FileManager.default.fileExists(atPath: url.path))
    }

    @Test("Given a film being rendered, when its task is cancelled, then it stops with CancellationError and no film")
    func cancelling() async throws {
        let renderer = small()
        let long = script((0..<40).map { _ in scene(FilmCards.chapter, seconds: 3) })
        let (started, signal) = AsyncStream<Void>.makeStream()
        let task = Task {
            try await renderer.render(long) { _ in signal.yield() }
        }
        var waiting = started.makeAsyncIterator()
        _ = await waiting.next()

        task.cancel()

        await #expect(throws: CancellationError.self) { try await task.value }
        #expect(films().isEmpty)
    }

    @Test("Given music that isn't there, when rendering, then it fails and leaves no film but the others")
    func failing() async throws {
        let missing = SagaFilmScript(
            format: .vertical, reduceMotion: false, scenes: [scene(FilmCards.chapter, seconds: 0.5)],
            music: directory.appending(path: "no-music.m4a"), title: "film", fileName: "film.mp4"
        )
        let seen = Seen()

        let other = try await small().render(script([scene(FilmCards.chapter, seconds: 0.5)], fileName: "other.mp4")) { _ in }

        await #expect(throws: (any Error).self) {
            try await self.small().render(missing) { seen.values.append($0) }
        }
        #expect(films().map(\.lastPathComponent) == ["other.mp4"])
        #expect(FileManager.default.fileExists(atPath: other.path))
        #expect(!seen.values.contains(1))
    }
}
