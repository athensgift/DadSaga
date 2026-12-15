import Application
import Domain
import Foundation
import Testing

@Suite("Profile use cases")
struct ProfileUseCaseTests {
    let today = Date(timeIntervalSince1970: 1_000_000)
    let content = StubContentRepository(
        result: .success(
            ContentCatalog(
                worlds: [],
                quests: [],
                bosses: [],
                firsts: [],
                heroClasses: [HeroClass(id: "h1", order: 1, title: Stub.text, tagline: Stub.text, look: "hero")]
            )
        )
    )

    @Test("Given no stored profile, when getting it, then nil is returned")
    func noProfile() async throws {
        let sut = DefaultGetProfileUseCase(repository: SpyProfileRepository())
        #expect(try await sut.execute() == nil)
    }

    @Test("Given a valid profile, when saving, then the trimmed profile is stored and can be read back")
    func savesValidProfile() async throws {
        let repository = SpyProfileRepository()
        let sut = DefaultSaveProfileUseCase(contentRepository: content, profileRepository: repository)
        let child = Child(name: " Νίκος ", birthDay: CalendarDay(today, in: .gmt))

        try await sut.execute(PlayerProfile(children: [child], heroClassID: "h1"), on: today)

        let stored = try await DefaultGetProfileUseCase(repository: repository).execute()
        let trimmed = Child(id: child.id, name: "Νίκος", birthDay: CalendarDay(today, in: .gmt))
        #expect(stored == PlayerProfile(children: [trimmed], heroClassID: "h1"))
    }

    @Test("Given an unknown hero class, when saving, then it throws and nothing is stored")
    func rejectsInvalidProfile() async throws {
        let repository = SpyProfileRepository()
        let sut = DefaultSaveProfileUseCase(contentRepository: content, profileRepository: repository)
        let profile = PlayerProfile(children: [Child(name: "Νίκος", birthDay: CalendarDay(today, in: .gmt))], heroClassID: "nope")

        await #expect(throws: ProfileValidationError.unknownHeroClass("nope")) {
            try await sut.execute(profile, on: today)
        }
        #expect(try await repository.fetchProfile() == nil)
    }

    @Test("Given a stored family, when reading it, then it has the profile and the names of a child's look, not the dad's")
    func familyOverview() async throws {
        let dads = LookOption(part: .dad(.hair), id: "short", title: Stub.text)
        let childs = [
            LookOption(part: .child(.glasses), id: "round", title: Stub.text),
            LookOption(part: .child(.hair), id: "curly", title: Stub.text)
        ]
        let content = StubContentRepository(result: .success(
            ContentCatalog(worlds: [], quests: [], bosses: [], firsts: [], lookOptions: [dads] + childs)
        ))
        let repository = SpyProfileRepository()
        let sut = DefaultGetFamilyUseCase(contentRepository: content, profileRepository: repository)
        #expect(try await sut.execute() == nil)
        let profile = PlayerProfile(children: [Child(name: "Νίκος", birthDay: nil)], heroClassID: "h1")
        await repository.seed(profile)

        let family = try #require(try await sut.execute())

        #expect(family.profile == profile)
        #expect(family.childLookOptions == childs)
    }

    @Test("Given a stored family and content that can't be read, when reading it, then it fails, not a family with no looks")
    func familyOverviewWithoutContent() async throws {
        let repository = SpyProfileRepository()
        await repository.seed(PlayerProfile(children: [Child(name: "Νίκος", birthDay: nil)], heroClassID: "h1"))
        let content = StubContentRepository(result: .failure(StubError.boom))
        let sut = DefaultGetFamilyUseCase(contentRepository: content, profileRepository: repository)

        await #expect(throws: StubError.self) { _ = try await sut.execute() }
    }
}

actor SpyProfileRepository: ProfileRepository {
    private var profile: PlayerProfile?
    /// How many edits reached the store.
    private(set) var editCount = 0

    func fetchProfile() async throws -> PlayerProfile? {
        profile
    }

    /// A test's given: any profile, over whatever is stored.
    func seed(_ profile: PlayerProfile) {
        self.profile = profile
    }

    func create(_ profile: PlayerProfile) async throws {
        guard self.profile == nil else { throw ProfileEditError.profileExists }
        self.profile = profile
    }

    func save(_ edit: FamilyEdit) async throws {
        guard var profile else { throw ProfileEditError.noProfile }
        profile.removedChildren += profile.children.filter { edit.removedIDs.contains($0.id) }
        profile.children = edit.applied(to: profile.children)
        if let hasPartner = edit.hasPartner { profile.hasPartner = hasPartner }
        self.profile = profile
        editCount += 1
    }

    func save(_ edit: HeroEdit) async throws {
        guard let profile else { throw ProfileEditError.noProfile }
        self.profile = edit.applied(to: profile)
        editCount += 1
    }

    /// Back in the family's order is the store's business; here the child goes last. Refuses as the store does: only a
    /// removed child, and only while the family has room (ADR-0068 §3).
    func bringBack(childID: UUID) async throws {
        guard var profile, let child = profile.removedChildren.first(where: { $0.id == childID }) else {
            throw ProfileEditError.notRemoved
        }
        try ProfileRules.checkSize(ofFamily: profile.children.count + 1, adding: 1)
        profile.removedChildren.removeAll { $0.id == childID }
        profile.children.append(child)
        self.profile = profile
        editCount += 1
    }

    /// The photos of the entries deleted with the child, as the test sets them.
    var photosOfRemoved: [String] = []

    func setPhotosOfRemoved(_ ids: [String]) { photosOfRemoved = ids }

    func deleteForGood(childID: UUID) async throws -> [String] {
        guard var profile, profile.removedChildren.contains(where: { $0.id == childID }) else {
            throw ProfileEditError.notRemoved
        }
        profile.removedChildren.removeAll { $0.id == childID }
        self.profile = profile
        editCount += 1
        return photosOfRemoved
    }
}

extension ProfileUseCaseTests {
    @Test("Given five children from a copy, when the hero and the family are edited, then both save and the id stays")
    func aFamilyOfFiveCanBeEdited() async throws {
        let repository = SpyProfileRepository()
        let id = UUID()
        let five = (1...5).map { Child(name: "Παιδί \($0)", birthDay: nil) }
        await repository.seed(PlayerProfile(id: id, children: five, heroClassID: "h1"))
        let family = DefaultUpdateFamilyUseCase(profileRepository: repository, renewReminders: NoReminders())

        try await DefaultUpdateHeroUseCase(contentRepository: content, profileRepository: repository)
            .execute(HeroEdit(dadSkinTone: .dark))
        try await family.execute(FamilyEdit(removedIDs: [five[4].id], hasPartner: false), on: today)

        let stored = try #require(try await repository.fetchProfile())
        #expect(stored.id == id)
        #expect(stored.children == Array(five.dropLast()))
        #expect(stored.dadSkinTone == .dark)
        #expect(!stored.hasPartner)
        await #expect(throws: ProfileValidationError.tooManyChildren) {
            try await family.execute(FamilyEdit(added: [five[4]]), on: today)
        }
        await #expect(throws: ProfileValidationError.tooManyChildren) {
            try await family.execute(FamilyEdit(added: [Child(name: "Έκτο", birthDay: nil)]), on: today)
        }
        #expect(try await repository.fetchProfile()?.children == Array(five.dropLast()))
    }

    @Test("Given a stored family, when an empty edit saves, then nothing reaches the store")
    func emptyEditSavesNothing() async throws {
        let repository = SpyProfileRepository()
        await repository.seed(PlayerProfile(children: [Child(name: "Λένα", birthDay: nil)], heroClassID: "h1"))

        try await DefaultUpdateFamilyUseCase(profileRepository: repository, renewReminders: NoReminders())
            .execute(FamilyEdit(), on: today)
        try await DefaultUpdateHeroUseCase(contentRepository: content, profileRepository: repository).execute(HeroEdit())

        #expect(await repository.editCount == 0)
    }

    @Test("Given a family of one, when an edit removes that child, then noChildren is thrown and the child stays")
    func editLeavingNoneIsRefused() async throws {
        let repository = SpyProfileRepository()
        let lena = Child(name: "Λένα", birthDay: nil)
        await repository.seed(PlayerProfile(children: [lena], heroClassID: "h1"))

        await #expect(throws: ProfileValidationError.noChildren) {
            try await DefaultUpdateFamilyUseCase(profileRepository: repository, renewReminders: NoReminders())
                .execute(FamilyEdit(removedIDs: [lena.id]), on: today)
        }
        #expect(try await repository.fetchProfile()?.children == [lena])
    }
}
