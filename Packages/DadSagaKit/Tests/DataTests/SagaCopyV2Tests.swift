import Application
import Domain
import Foundation
import Testing
@testable import Data

/// Format 2, and which format a copy is written in: the lowest that names the whole saga (ADR-0131 §5).
@Suite("A copy in format 2")
struct SagaCopyV2Tests {
    let folder = FileManager.default.temporaryDirectory.appending(path: "dadsaga-copy-v2-" + UUID().uuidString)
    var files: AppleArchiveSagaCopyFiles { AppleArchiveSagaCopyFiles(app: "test", folder: folder) }

    /// A saga with no photos: a dad and two children, the second removed.
    func saga(_ dad: DadAppearance = DadAppearance(), child: ChildLook = ChildLook(), removed: ChildLook = ChildLook())
        -> SagaCopy {
        SagaCopy(
            saga: StoredSaga(
                profile: PlayerProfile(
                    children: [Child(name: "Λένα", birthDay: .day(2025, 6, 2), gender: .girl, look: child)],
                    heroClassID: "h-cool", dadAppearance: dad,
                    removedChildren: [Child(name: "Ίρις", birthDay: nil, look: removed)]
                ),
                events: [], outfit: Outfit(), kept: KeptStanding()
            ),
            answeredOccasionIDs: [], madeAt: Date(timeIntervalSinceReferenceDate: 818_000_000)
        )
    }

    /// The format `copy` is written in, after checking that it reads back whole.
    func formatWritten(for copy: SagaCopy) async throws -> Int {
        let made = try await files.write(copy, photo: { _ in Data() }, progress: { _ in })
        let read = try await files.read(fileAt: made.url, adopt: { _ in "" }, progress: { _ in })
        #expect(read == copy)
        let manifest = try #require(try ArchiveFiles.entries(of: made.url).first).1
        return try JSONDecoder().decode(SagaCopyManifestHead.self, from: manifest).formatVersion
    }

    @Test("Given only looks 1.0 had, when a copy is made, then it is format 1, which 1.0 opens")
    func looksOfOneZeroAreFormat1() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        for hair in [DadAppearance.Hair.short, .curly, .long, .shaved] {
            #expect(try await formatWritten(for: saga(DadAppearance(hair: hair))) == 1)
        }
        for color in [DadAppearance.HairColor.black, .brown, .blond, .red, .grey] {
            #expect(try await formatWritten(for: saga(DadAppearance(hairColor: color))) == 1)
        }
        for beard in [DadAppearance.Beard.none, .short, .full] {
            #expect(try await formatWritten(for: saga(DadAppearance(beard: beard))) == 1)
        }
        for glasses in [DadAppearance.Glasses.heros, .roundUnderHeros] {
            #expect(try await formatWritten(for: saga(DadAppearance(glasses: glasses))) == 1)
        }
    }

    @Test("Given one new look of the dad's, when a copy is made, then it is format 2 and reads back")
    func eachNewLookOfTheDadsIsFormat2() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        for hair in [DadAppearance.Hair.thinning, .afro, .braids, .bun, .ponytail, .sidePart, .turban] {
            #expect(try await formatWritten(for: saga(DadAppearance(hair: hair))) == 2, "\(hair)")
        }
        for color in [DadAppearance.HairColor.darkBlond, .saltAndPepper, .white] {
            #expect(try await formatWritten(for: saga(DadAppearance(hairColor: color))) == 2, "\(color)")
        }
        for beard in [DadAppearance.Beard.moustache, .goatee, .stubble, .long] {
            #expect(try await formatWritten(for: saga(DadAppearance(beard: beard))) == 2, "\(beard)")
        }
        for glasses in [DadAppearance.Glasses.off, .round, .square] {
            #expect(try await formatWritten(for: saga(DadAppearance(glasses: glasses))) == 2, "\(glasses)")
        }
    }

    @Test("Given one part of a child's look, the removed child's too, when a copy is made, then it is format 2")
    func eachPartOfAChildsLookIsFormat2() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        let looks = ChildLook.Hair.allCases.map { ChildLook(hair: $0) }
            + ChildLook.HairColor.allCases.map { ChildLook(hairColor: $0) }
            + ChildLook.Accessory.allCases.map { ChildLook(accessory: $0) }
            + ChildLook.Glasses.allCases.map { ChildLook(glasses: $0) }
        for look in looks {
            #expect(try await formatWritten(for: saga(child: look)) == 2, "\(look)")
        }
        #expect(try await formatWritten(for: saga(removed: ChildLook(accessory: .off))) == 2)
    }

    @Test("Given a look format 2 has no name for, when importing, then it is damaged, never guessed",
          arguments: [
              #""accessory":"none""#, #""hair":"pigtails""#, #""hairColor":"darkBlond""#, #""glasses":"square""#,
              #""hair":"turban""#, #""hairColor":"saltAndPepper""#, #""beard":"goatee""#, #""glasses":"off""#
          ])
    func unknownLooksAreRefused(part: String) async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        var copy = SagaCopyV2Fixture.copy
        copy.saga.events = []
        let made = try await files.write(copy, photo: { _ in Data() }, progress: { _ in })
        var entries = try ArchiveFiles.entries(of: made.url)
        let saga = try #require(String(data: entries[1].1, encoding: .utf8))
        let key = try #require(part.split(separator: ":").first)
        entries[1].1 = Data(saga.replacingOccurrences(of: part, with: "\(key):\"a-newer-look\"").utf8)
        #expect(entries[1].1 != Data(saga.utf8))
        let changed = try ArchiveFiles.write(entries, in: folder)

        await #expect(throws: SagaCopyError.damaged) {
            try await files.read(fileAt: changed, adopt: { _ in "" }, progress: { _ in })
        }
    }

    @Test("Given format 2's names, then each is the one it ships with, and reads back as the value it names")
    func namesArePinnedAndReadBack() throws {
        typealias Names = SagaCopyNamesV2
        #expect(DadAppearance.Hair.allCases.map(Names.name(of:)) == [
            "short", "curly", "long", "shaved", "thinning", "afro", "braids", "bun", "ponytail", "sidePart", "turban"
        ])
        #expect(DadAppearance.HairColor.allCases.map(Names.name(of:)) == [
            "black", "brown", "darkBlond", "blond", "red", "grey", "saltAndPepper", "white"
        ])
        #expect(DadAppearance.Beard.allCases.map(Names.name(of:)) == [
            "none", "short", "full", "moustache", "goatee", "stubble", "long"
        ])
        #expect(DadAppearance.Glasses.allCases.map(Names.name(of:)) == ["none", "round", "off", "roundFrames", "square"])
        #expect(ChildLook.Hair.allCases.map(Names.name(of:)) == [
            "little", "short", "curly", "afro", "long", "ponytail", "pigtails", "braids"
        ])
        #expect(ChildLook.HairColor.allCases.map(Names.name(of:)) == ["black", "brown", "darkBlond", "blond", "red"])
        #expect(ChildLook.Accessory.allCases.map(Names.name(of:)) == ["none", "bow", "clip", "headband"])
        #expect(ChildLook.Glasses.allCases.map(Names.name(of:)) == ["round", "square"])

        #expect(try DadAppearance.Hair.allCases.map { try Names.hair(Names.name(of: $0)) } == DadAppearance.Hair.allCases)
        #expect(try DadAppearance.HairColor.allCases.map { try Names.hairColor(Names.name(of: $0)) }
            == DadAppearance.HairColor.allCases)
        #expect(try DadAppearance.Beard.allCases.map { try Names.beard(Names.name(of: $0)) } == DadAppearance.Beard.allCases)
        #expect(try DadAppearance.Glasses.allCases.map { try Names.glasses(Names.name(of: $0)) }
            == DadAppearance.Glasses.allCases)
        #expect(try ChildLook.Hair.allCases.map { try Names.childHair(Names.name(of: $0)) } == ChildLook.Hair.allCases)
        #expect(try ChildLook.HairColor.allCases.map { try Names.childHairColor(Names.name(of: $0)) }
            == ChildLook.HairColor.allCases)
        #expect(try ChildLook.Accessory.allCases.map { try Names.childAccessory(Names.name(of: $0)) }
            == ChildLook.Accessory.allCases)
        #expect(try ChildLook.Glasses.allCases.map { try Names.childGlasses(Names.name(of: $0)) }
            == ChildLook.Glasses.allCases)
    }

    // MARK: The fixture

    /// Writes `Fixtures/SagaCopyV2/copy.dadsaga` with the app's writer:
    /// `DADSAGA_RECORD_SAGA_COPY_V2=1 xcrun swift test --build-system swiftbuild --filter SagaCopyV2Tests/record`.
    /// Until a 1.1 build is on TestFlight, delete the file first to record it again; never after.
    @Test("Recording the format-2 copy", .enabled(if: FixtureRecorder.isOn("DADSAGA_RECORD_SAGA_COPY_V2")))
    func record() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        try FixtureRecorder.refuseIfRecorded(SagaCopyV2Fixture.file)
        let made = try await AppleArchiveSagaCopyFiles(app: "1.1.0 (0)", folder: folder).write(
            SagaCopyV2Fixture.copy, photo: { try Data(contentsOf: SagaCopyV1Fixture.photo($0)) }, progress: { _ in }
        )
        try FileManager.default.createDirectory(
            at: SagaCopyV2Fixture.file.deletingLastPathComponent(), withIntermediateDirectories: true
        )
        try FileManager.default.copyItem(at: made.url, to: SagaCopyV2Fixture.file)
    }

    @Test("Given the format-2 copy, when reading it, then it is the saga it was made from, every look in it")
    func readsTheFixture() async throws {
        defer { try? FileManager.default.removeItem(at: folder) }
        let id = UUID().uuidString
        let photo = try Data(contentsOf: SagaCopyV1Fixture.photo(SagaCopyV2Fixture.photoID))
        let copy = try await files.read(fileAt: SagaCopyV2Fixture.file, adopt: { data in
            #expect(data == photo)
            return id
        }, progress: { _ in })

        var expected = SagaCopyV2Fixture.copy
        expected.saga = expected.saga.replacingPhotoIDs([SagaCopyV2Fixture.photoID: id])
        #expect(copy == expected)
    }
}
