import Foundation

/// How long each of a saga film's scenes lasts in frames, and how many frames it takes to fade in from the one before
/// (ADR-0036 §5, ADR-0118 §4). The renderer's timeline asks it, and `contract/rules/saga-film-timing.json` records it
/// for Android.
public enum SagaFilmTiming {
    /// How many frames a scene takes to fade in from the one before.
    public static let fadeFrames = 12
    /// The same between two photos alone, where the montage moves faster.
    public static let montageFadeFrames = 9

    /// One scene's clip: its length, and the fade it asks for (`nil` for the film's first clip, which cuts in).
    public struct Clip: Hashable, Sendable {
        public let frames: Int
        public let transitionFrames: Int?
    }

    /// A scene's seconds in whole frames, a half rounded away from zero, and never fewer than one.
    public static func frames(seconds: Double, framesPerSecond: Int) -> Int {
        max(1, Int((seconds * Double(framesPerSecond)).rounded()))
    }

    /// The fade into a scene from the one before: shorter between two photos alone.
    public static func transitionFrames(fromPhotoAlone previous: Bool, toPhotoAlone current: Bool) -> Int {
        previous && current ? montageFadeFrames : fadeFrames
    }

    /// The film's clips, one per scene that shows something: a quest without a cover has nothing to show.
    public static func clips(for scenes: [SagaScene], framesPerSecond: Int) -> [Clip] {
        var clips: [Clip] = []
        var previous: Bool?
        for scene in scenes where scene.isShown {
            let alone = scene.showsPhotoAlone
            clips.append(Clip(
                frames: frames(seconds: scene.seconds, framesPerSecond: framesPerSecond),
                transitionFrames: previous.map { transitionFrames(fromPhotoAlone: $0, toPhotoAlone: alone) }
            ))
            previous = alone
        }
        return clips
    }
}

public extension SagaScene {
    /// A photo with no words over it: one of an entry's further photos, or a quest's cover.
    var showsPhotoAlone: Bool {
        switch kind {
        case .photo: true
        case .entry(let entry): if case .quest = entry.kind { true } else { false }
        case .opening, .chapter, .credits: false
        }
    }

    /// Whether the film draws the scene: all but a quest without a cover, which the storyboard never keeps.
    var isShown: Bool {
        guard case .entry(let entry) = kind, case .quest = entry.kind else { return true }
        return entry.coverPhotoID != nil
    }
}
