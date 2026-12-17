import HeroArt

/// The toys of the worlds, each with who is in it (ADR-0146).
public enum WorldToy: Equatable, Sendable {
    case harbour(GameDad)
    case swamp(SwampCast)
    case plains(PlainsCast)
    case noLand(NoLandCast)
    case whyKingdom(WhyCast)

    /// Starts compiling its shader, once for every launch, so that it is there as the toy opens. Nothing for a toy without
    /// one.
    @MainActor
    public func warmUp() {
        switch self {
        case .harbour: ToyShader.sea.warmUp()
        case .plains: ToyShader.plainsTurf.warmUp()
        case .swamp, .noLand, .whyKingdom: break
        }
    }
}
