import CoreGraphics
import Domain
import FilmKit
import Foundation

/// Turns a film's script into what `FilmKit` writes: one clip per scene, with its photo, its card and how it moves
/// (ADR-0037 §3). The same script always gives the same film.
struct SagaFilmTimelineBuilder {
    let spec: FilmSpec
    let photos: SagaFilmPhotoLoader

    func timeline(for script: SagaFilmScript) -> FilmTimeline {
        var clips: [FilmClip] = []
        var previous: SagaFilmCard?
        let glides = SagaFilmTiming.glides(
            hasPhoto: script.scenes.map { $0.card.photoID != nil }, reduceMotion: script.reduceMotion
        )
        for (scene, glide) in zip(script.scenes, glides) {
            let card = scene.card
            clips.append(
                FilmClip(
                    frames: SagaFilmTiming.frames(seconds: scene.seconds, framesPerSecond: spec.framesPerSecond),
                    picture: picture(for: card, glide: glide),
                    overlay: overlay(for: card),
                    transitionIn: transition(from: previous, to: card)
                )
            )
            previous = card
        }
        return FilmTimeline(
            spec: spec,
            clips: clips,
            music: FilmMusic(url: script.music, fadeOutSeconds: SagaFilmTiming.musicFadeOutSeconds)
        )
    }

    /// The card, drawn on the main actor when the encoder is about to need it. A photo alone has none.
    private func overlay(for card: SagaFilmCard) -> FilmImageLoader? {
        guard !card.isPhotoAlone else { return nil }
        let pixelSize = CGSize(width: spec.width, height: spec.height)
        return {
            try await SagaFilmRenderer.cardImage(card, pixelSize: pixelSize)
        }
    }

    /// A photo, shown whole and gliding as `SagaFilmTiming.glides` says (one with a child always glides in, ADR-0047
    /// §3); or black, which a card of words covers with its own ground. The glide is aimed once the photo is loaded.
    private func picture(for card: SagaFilmCard, glide: SagaFilmTiming.Glide?) -> FilmPicture {
        guard let photoID = card.photoID else { return .solid(.black) }
        return .image { [photos, spec] in
            try await photos.photo(id: photoID, spec: spec, glide: glide)
        }
    }

    private func transition(from previous: SagaFilmCard?, to card: SagaFilmCard) -> FilmTransition {
        guard let previous else { return .cut }
        return .crossfade(
            frames: SagaFilmTiming.transitionFrames(fromPhotoAlone: previous.isPhotoAlone, toPhotoAlone: card.isPhotoAlone)
        )
    }
}

extension SagaFilmCard {
    /// A photo alone: nothing is drawn over it. Domain's `SagaScene.showsPhotoAlone` says the same of the scene.
    var isPhotoAlone: Bool {
        if case .photo = self { true } else { false }
    }
}
