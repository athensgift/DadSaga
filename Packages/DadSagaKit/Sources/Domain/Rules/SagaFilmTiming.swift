import Foundation

/// How long each of a saga film's scenes lasts in frames, and how many frames it takes to fade in from the one before
/// (ADR-0036 §5, ADR-0118 §5). The renderer's timeline asks it, and `contract/rules/saga-film-timing.json` records it
/// for Android.
public enum SagaFilmTiming {
    /// How many frames a scene takes to fade in from the one before.
    public static let fadeFrames = 12
    /// The same between two photos alone, where the montage moves faster.
    public static let montageFadeFrames = 9
    /// How long the music fades out at the film's end (ADR-0119 §5).
    public static let musicFadeOutSeconds = 3.0

    /// Which way a photo glides: towards its close-up, or away from it (ADR-0037 §3).
    public enum Glide: String, Hashable, Sendable {
        case inward, outward
    }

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

    /// How each scene's photo glides: in, then out, then in, so neighbouring photos rarely glide the same way; `nil`
    /// for a scene with no photo, and for every scene with Reduce Motion, where photos stay still. A photo that shows a
    /// child always glides in (ADR-0047 §3): the renderer decides that once the photo is looked at.
    public static func glides(hasPhoto: [Bool], reduceMotion: Bool) -> [Glide?] {
        var photos = 0
        return hasPhoto.map { has in
            guard has else { return nil }
            defer { photos += 1 }
            guard !reduceMotion else { return nil }
            return photos.isMultiple(of: 2) ? .inward : .outward
        }
    }

    /// The film's clips, one per scene.
    public static func clips(for scenes: [SagaScene], framesPerSecond: Int) -> [Clip] {
        var clips: [Clip] = []
        var previous: Bool?
        for scene in scenes {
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
    /// A photo with no words over it: one of an entry's further photos, or a quest's cover (the storyboard keeps only
    /// quests with one).
    var showsPhotoAlone: Bool {
        switch kind {
        case .photo: true
        case .entry(let entry): if case .quest = entry.kind { true } else { false }
        case .opening, .chapter, .credits: false
        }
    }

    /// The photo the scene is drawn over: one of an entry's further photos, or its cover; `nil` for a scene of words.
    var photoID: String? {
        switch kind {
        case .photo(_, let id): id
        case .entry(let entry): entry.coverPhotoID
        case .opening, .chapter, .credits: nil
        }
    }
}
