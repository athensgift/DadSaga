import Domain

/// What "My family" shows: the profile with its children, and the options of a child's look.
public struct FamilyOverview: Sendable {
    public let profile: PlayerProfile
    /// The names of a child's look options, each part's in the order its menu shows them (ADR-0131 §3).
    public let childLookOptions: [LookOption]

    public init(profile: PlayerProfile, childLookOptions: [LookOption]) {
        self.profile = profile
        self.childLookOptions = childLookOptions
    }
}

/// The family page's one query (ADR-0028, ADR-0131 §8). `nil` before onboarding.
public protocol GetFamilyUseCase: Sendable {
    func execute() async throws -> FamilyOverview?
}

public struct DefaultGetFamilyUseCase: GetFamilyUseCase {
    private let contentRepository: any ContentRepository
    private let profileRepository: any ProfileRepository

    public init(contentRepository: any ContentRepository, profileRepository: any ProfileRepository) {
        self.contentRepository = contentRepository
        self.profileRepository = profileRepository
    }

    public func execute() async throws -> FamilyOverview? {
        async let pendingCatalog = contentRepository.fetchCatalog()
        async let profile = profileRepository.fetchProfile()
        guard let profile = try await profile else { return nil }
        return FamilyOverview(
            profile: profile,
            childLookOptions: try await pendingCatalog.lookOptions.filter {
                if case .child = $0.part { true } else { false }
            }
        )
    }
}
