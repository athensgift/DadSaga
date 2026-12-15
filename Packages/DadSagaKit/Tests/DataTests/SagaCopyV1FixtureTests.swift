import Application
import Domain
import Foundation
import Testing
@testable import Data

/// Every later version reads format 1 (ADR-0057 §4): the file in `Fixtures/SagaCopyV1` was written by 1.0.0 (3), the
/// build submitted for the first App Store release (ADR-0060 §5).
@Suite("A copy in format 1")
struct SagaCopyV1FixtureTests {
    /// Writes `Fixtures/SagaCopyV1/copy.dadsaga` with the app's writer, once:
    /// `DADSAGA_RECORD_SAGA_COPY_V1=1 swift test --build-system swiftbuild --filter SagaCopyV1FixtureTests/record`.
    @Test("Recording the format-1 copy", .enabled(if: FixtureRecorder.isOn("DADSAGA_RECORD_SAGA_COPY_V1")))
    func record() async throws {
        try FixtureRecorder.refuseIfRecorded(SagaCopyV1Fixture.file)
        let folder = FileManager.default.temporaryDirectory.appending(path: "dadsaga-copy-v1-" + UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: folder) }
        let files = AppleArchiveSagaCopyFiles(app: FixtureRecorder.build, folder: folder)

        let made = try await files.write(SagaCopyV1Fixture.copy, photo: { id in
            try Data(contentsOf: SagaCopyV1Fixture.photo(id))
        }, progress: { _ in })

        try FileManager.default.copyItem(at: made.url, to: SagaCopyV1Fixture.file)
    }

    /// 1.0 reads only what it wrote: a change in what this version writes as format 1 shows here, even one this version
    /// reads back (ADR-0131 §5).
    @Test("Given the saga of the format-1 copy, when written now, then it is format 1, its saga.json byte for byte the same")
    func stillWritesFormat1() async throws {
        let folder = FileManager.default.temporaryDirectory.appending(path: "dadsaga-copy-v1-" + UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: folder) }

        let made = try await AppleArchiveSagaCopyFiles(app: "test", folder: folder).write(
            SagaCopyV1Fixture.copy, photo: { try Data(contentsOf: SagaCopyV1Fixture.photo($0)) }, progress: { _ in }
        )

        let written = try ArchiveFiles.entries(of: made.url)
        let shipped = try ArchiveFiles.entries(of: SagaCopyV1Fixture.file)
        #expect(written.map(\.0) == shipped.map(\.0))
        let manifest = try #require(written.first).1
        #expect(try JSONDecoder().decode(SagaCopyManifestHead.self, from: manifest).formatVersion == 1)
        #expect(written[1].0 == "saga.json")
        #expect(written[1].1 == shipped[1].1)
    }

    @Test("Given the format-1 copy, when reading it, then it is the saga it was made from, its photos byte for byte")
    func readsFormat1() async throws {
        let folder = FileManager.default.temporaryDirectory.appending(path: "dadsaga-copy-v1-" + UUID().uuidString)
        defer { try? FileManager.default.removeItem(at: folder) }
        let photos = FilePhotoStore.moments(in: folder)
        let files = AppleArchiveSagaCopyFiles(app: "test", folder: folder.appending(path: "tmp"))
        let adopted = AdoptedIDs()

        let copy = try await files.read(fileAt: SagaCopyV1Fixture.file, adopt: { data in
            let id = try await photos.adopt(data)
            await adopted.append(id)
            return id
        }, progress: { _ in })

        let ids = await adopted.ids
        #expect(copy == SagaCopy(
            saga: SagaCopyV1Fixture.copy.saga.replacingPhotoIDs(
                Dictionary(uniqueKeysWithValues: zip(SagaCopyV1Fixture.photoIDs, ids))
            ),
            answeredOccasionIDs: SagaCopyV1Fixture.copy.answeredOccasionIDs,
            madeAt: SagaCopyV1Fixture.copy.madeAt
        ))
        for (original, new) in zip(SagaCopyV1Fixture.photoIDs, ids) {
            #expect(try await photos.storedData(id: new) == Data(contentsOf: SagaCopyV1Fixture.photo(original)))
        }
    }
}

actor AdoptedIDs {
    private(set) var ids: [String] = []
    func append(_ id: String) { ids.append(id) }
}
