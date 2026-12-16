import Foundation

extension SoundtrackRepository {
    /// The song the dad sings in the worlds' games: the one he tries out in the Harbour is the one of the Swamp's night
    /// (ADR-0137 §4). One of the film's tracks; `nil` when it can't be read, since music never stops a game.
    func lullaby() async -> URL? {
        let tracks = try? await fetchSoundtracks()
        return tracks?.first { $0.id == "music-box-lullaby" }?.audioURL
    }
}
