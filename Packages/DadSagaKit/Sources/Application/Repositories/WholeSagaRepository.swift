import Domain
import Foundation

/// Port for the saga as a whole: read it all, replace it all, or erase it all, each in one write, so either all of it
/// happens or none of it does (ADR-0030 §8, ADR-0057 §7).
public protocol WholeSagaRepository: Sendable {
    /// The profile, the children (those removed from the family apart), every entry the store maps, the wardrobe and
    /// the kept standing, read together, with whether the read left anything out. `nil` when there is no profile.
    func readAll() async throws -> WholeSagaRead?
    /// Every row replaced by `saga` in one save. The kept standing is written as it is.
    func replaceAll(with saga: StoredSaga) async throws
    /// Starting over: every row deleted in one save.
    func eraseAll() async throws
}

/// The saga as `readAll` reads it, and whether that is all the store holds (ADR-0065 §1, §9).
public struct WholeSagaRead: Hashable, Sendable {
    public var saga: StoredSaga
    /// The store holds what a newer DadSaga wrote and this version can't name, so `saga` lacks it: a row left out (an
    /// entry of an unknown kind; a wardrobe slot of an unknown skill or choice) or a value read as another (the hero's
    /// skin tone and look parts; a child's gender and skin tone, removed children included). Never for a content id,
    /// a hero class or a kept title: those are read and copied as stored (ADR-0057 §5).
    ///
    /// One flag, not a count or ids: a copy made from this says to update DadSaga so it holds everything, and nothing
    /// acts per row. It is not on `StoredSaga`, which is also what a copy carries and what `replaceAll` takes.
    public var leavesOutNewerData: Bool

    public init(saga: StoredSaga, leavesOutNewerData: Bool) {
        self.saga = saga
        self.leavesOutNewerData = leavesOutNewerData
    }
}
