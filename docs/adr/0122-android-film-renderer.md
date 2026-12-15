# ADR-0122: Android's film renderer: the script and the clips are `:presentation`'s, the glide plan and the music fade are Domain rules with goldens, no photo is rated, the faces are looked at one clip ahead, the cards are drawn on `Canvas` with a scrim chosen for encoded blending, and the opening's family is the hero art drawn still, with no composition

**Status:** Accepted (2026-12-11; proposed the same day with Phase 4.4a). Changed by ADR-0126 (§3 and §8: the film's
file is `DadSaga-<the child's name in Latin letters>.mp4`, ASCII only, so a mail client doesn't encode it), and by
ADR-0123 (§1 and §10: the film's screens, wiring and privacy pages, left to 4.4b by §7 and §9, are built there: the root
hosts the sheet, `soundtracks` and the photo choice are wired with the film's query, and the pages are not changed), and
by ADR-0135 (§3: a film touches no other; the folder is emptied at launch alone). It
changes (Swift's production behaviour is untouched; what Swift gains is named in §2):
- **ADR-0121** §1 (4.4a decides: Android never asks for a rating, and the port has no `rating`) and §5 (the container's
  `photoAnalyzer`, `soundtracks` and `bundledMusic` are read by the renderer and the film's use cases).
- **ADR-0047** §5, on Android only (the `PhotoAnalyzer` port has two members, `faces` and `salientObjects`;
  `ChooseSagaFilmPhotosUseCase` only leaves out the photos that can't be read).
  And §3 on both platforms: the glide, the 1.4 limit and the close-up are `SagaFilmMotion`'s, with a golden.
- **ADR-0118** §5 (`saga-film-timing.json` also records each clip's glide and the music's fade) and §7 (the cards'
  alpha, which it left to 4.4a, is chosen here).
- **ADR-0119** §5 (the 3 seconds become `SagaFilmTiming.musicFadeOutSeconds` in both Domains, as it said they would;
  this ADR does change Swift files, which it said it did not).
- **ADR-0084** §7 (Film: the opening's family is `:heroart`'s art drawn still into a bitmap through a graphics layer,
  with no composition; the rest of the cards are `Canvas` and `StaticLayout`) and §3's film-timing row (the golden
  grows; a camera golden joins it).
- **ADR-0086**, its deferred item "Android PR 4.4a": `DSFilm`'s type and layout ratios join `design-tokens.json`.
- **ADR-0037** §2, on Android only: the scrim is not 0.84 opaque but a ramp of alphas that gives the same light over a
  white photo (§4); §3 on both platforms: the order of the glides is Domain's `SagaFilmTiming.glides`.

## Context
- 4.4a is the film's renderer with no screen: a `SagaFilm` becomes a finished MP4 on the phone. iOS's pieces are
  `SagaFilmScript`, `SagaFilmScriptBuilder`, `SagaFilmTimelineBuilder`, `SagaFilmPhotoLoader`, `SagaFilmCardView` and
  `SagaFilmRenderer` (ADR-0036, ADR-0037, ADR-0047). The writer, the music and the analyzer exist (ADR-0118, ADR-0119,
  ADR-0121).
- **Rating.** On Android `PhotoAnalyzer.rating` is always `null` (ADR-0121 §1). `DefaultChooseSagaFilmPhotosUseCase`
  still reads a 512 px thumbnail of every candidate of an entry with more further photos than places, for a rating
  that is never given. ADR-0121 left to this ADR whether Android calls it.
- **The faces** cost about 0.1 s a photo with a face and 0.2 to 0.3 s without one on the Galaxy A32, at 640 px, with
  the rotated tries (ADR-0121 §6): fifty photos are five to ten seconds. The film's pictures are paced at 30 fps
  (ADR-0118 §2), so a clip is on the screen for its whole length, and `FilmTrack` starts loading the next clip when
  the current one has faded in (ADR-0118 §4).
- **The camera, the glide and the fade.** `SagaFilmTimelineBuilder` alternates the photos' glides in and out, starts
  with in, and keeps still under Reduce Motion; `SagaFilmPhotoLoader` aims a glide at the subject, up to 1.4, always in
  on a child, else 1.12 towards (0.5, 0.45). The music fades over `musicFadeOutSeconds` 3.0. None of it is a Domain
  rule today, and `contract/` holds none of it. `FilmCamera.closest` is `FilmKit`'s and was ported with its tests, not
  with a golden.
- **The cards.** `ImageRenderer` draws SwiftUI. Android has `Canvas` and `StaticLayout`. The look is `DSFilm`: colours
  already in `design-tokens.json` as `DSFilmInk`, sizes and spacing as fractions of the frame's shorter side, which
  are not (ADR-0086 deferred them to this phase). SwiftUI's `minimumScaleFactor(0.6)` with `lineLimit` has no
  `StaticLayout` equivalent.
- **The scrim.** iOS puts the film together in linear light, where the scrim of 0.84 lets `0.16` of a photo's light
  through (ADR-0037 §2, its `DSFilmContrastTests`). `Canvas` blends encoded values (ADR-0118 §7), where the same alpha
  lets `0.16` of the encoded value through: far darker.
- **The opening's family** is `FamilyStage`: the dad and the child drawn by `HeroArt`. On Android they are `:heroart`'s
  composables. Their gear's glow is a `GraphicsLayer` with a `RenderEffect` (`ArtCanvas`), which needs a hardware
  canvas. A `GraphicsContext` can be made without a composition (`GraphicsContext(ViewGroup)`), and a layer recorded
  outside one is read back with `toImageBitmap()`, which renders it through a `Picture` on the platform's renderer.
- **Dates.** The film's dates are `Date.FormatStyle(date: .long)` and a month interval ("March 2025 – March 2026", "March
  – November 2026"). `LocalizedText.Day` is abbreviated, and nothing writes an interval.

## Decision

### 1. Android never asks for a rating: the port loses `rating`
- `PhotoAnalyzer` (`:application`) has `faces` and `salientObjects`. `rating` is deleted, with
  `FaceDetectorPhotoAnalyzer.rating`, its device tests' two `assertNull`, `FakePhotoAnalyzer.ratings` and
  `DefaultChooseSagaFilmPhotosUseCase`'s `analyzer`, `ratings()` and `RATING_PIXEL_SIZE`.
- `DefaultChooseSagaFilmPhotosUseCase(photoStore)` reads the headers of the photos shown alone
  (`PhotoStore.readablePhotos`), leaves out those that can't be read and refills their places
  (`choosingPhotos(emptyMap(), unreadable)`): ADR-0075, unchanged. It reads no thumbnail. The interface and its name
  stay, since the film sheet asks it and Swift's name is the Kotlin suite's.
- **`PhotoRating`, `photoChoices` and `choosingPhotos(by:)` stay in `:domain`:** the storyboard golden records them
  with ratings and Kotlin replays them. They are Domain's, not the analyzer's.
- **Why not keep the call:** "a port member that is `null` by design" is a lie the use case pays for with a decode per
  candidate. A phone that could rate photos would need an ADR (ADR-0121 rejects a model written for Android) and would
  bring the member back with it.

### 2. The film's rules that both platforms must agree on are Domain's, and recorded
- **`SagaFilmTiming.musicFadeOutSeconds`** (3.0) in Swift's `Domain` and Kotlin's `:domain`, one field in
  `contract/rules/saga-film-timing.json` (as bits). Swift's `SagaFilmTimelineBuilder.musicFadeOutSeconds` is deleted.
- **The glide plan.** `SagaFilmTiming.Glide` (`inward`, `outward`), `SagaScene.photoID` (a photo scene's, or an
  entry's cover, `nil` for the rest) and `SagaFilmTiming.glides(hasPhoto:reduceMotion:)`: the scenes with a photo
  alternate, in first; with Reduce Motion none glides, though each still counts. The golden's clips gain a `glide`
  key, from `glides(hasPhoto: scenes.map { $0.photoID != nil }, reduceMotion: false)`, missing for a clip with no
  photo (Reduce Motion is tested by value in Kotlin's `:domain`). `SagaFilmTimelineBuilder` asks it, on both
  platforms, with the script's `card.photoID != nil`, instead of its own counter, as ADR-0118 §5 has it ask for frames;
  Kotlin's script test holds each card's `photoID` to its scene's over a film with every kind of scene.
- **The motion.** A pure `SagaFilmMotion` (Swift `Presentation`, Kotlin `:presentation`): the default close-up
  `FilmCamera(1.12, 0.5, 0.45)`, `subjectZoomLimit` 1.4, and `motion(glide, framing?, pictureSize, spec)`, the
  `FilmMotion` (a child's framing makes the glide `inward`). `SagaFilmPhotoLoader.photo`
  calls it, so Swift's behaviour is the same. **Golden** `contract/rules/saga-film-camera.json`, recorded by
  `ContractSagaFilmCameraTests` (PresentationTests): the constants, then cases of photo size (4:3, 3:4, square,
  panorama, 2048 px, a few pixels) × both formats × subject (none; small; at each edge and corner; large; a group
  that overflows 1.4) × a child or not × glide, 360 cases, with the camera's start and end as bits. Kotlin replays it in `:presentation`'s tests
  through `:contractreplay`, a new test-only arrow in `ModuleRules` (`:presentation` may test with it) and the
  `dadsaga.contract-replay` plugin.
- **No golden for:** the script (its text is localized; its structure is the storyboard's, already recorded in
  `saga-storyboard.json`, and its few rules (credits count the hero's entries, a zero count is left out, no ages) are
  tested by value in both suites, ported by name), the dates (locale data), the cards (pixels; ADR-0118 §6's
  read-back and §8's card tests), the file name (tested by value on both).
- **Swift gains behaviour-keeping code only:** `SagaFilmTiming.Glide`, `glides`, `SagaScene.photoID`,
  `musicFadeOutSeconds`, `SagaFilmMotion`, `DSFilmLayout` (§4) and tests. iOS's film is the same film.

### 3. The script and the clips are `:presentation`'s, in the shape of iOS's
- Package `app.dadsaga.presentation.film`: `SagaFilmScript`, `SagaFilmScene`, `SagaFilmCard`, `SagaFilmFamily`,
  `SagaFilmCredits`, `SagaFilmCreditLine`, `SagaFilmFormat`, `SagaFilmScriptBuilder`, `SagaFilmTexts`, and the
  `SagaFilmRendering` interface. Subpackage `rendering`: `SagaFilmRenderer`, `SagaFilmTimelineBuilder`,
  `SagaFilmMotion`, `SagaFilmPhotoLoader`, the card painter and the family capture.
- **The script carries `LocalizedText`, not strings** (ADR-0096 §2): the builder is JVM-testable, and the card painter
  resolves with `resourcesInAppLanguage()` where it draws. Its music is the `Soundtrack`; the renderer turns it into a
  `MusicSource` with `(Soundtrack) -> MusicSource` (`BundledMusic.source`, ADR-0121 §4).
- **`:presentation` may depend on `:filmkit`:** it already may and does (`ModuleRules`, `build.gradle.kts`). The one
  new arrow is the test-only `:contractreplay` of §2.
- **`SagaFilmRendering.render(script, progress)`** returns the `File` and throws. `progress` is called on the main
  dispatcher, in order, whole percents only, never after `render` returns, as iOS's. The film is written in
  `cacheDir/SagaFilms/<uuid>/<name> – DadSaga.mp4`; the folder is emptied before each film and by `discardFilms()`, and
  a cancel that lands while the file is being finished deletes it. `SagaFilmRenderException.NotEnoughSpace` is
  `FilmError.NotEnoughSpace` named for the sheet; a card can't fail to draw on `Canvas`, so iOS's `cardNotDrawn` and
  `pictureNotDrawn` have no twin. `nothingToShow`, raised by the sheet before a film, and the words for each are
  4.4b's.

### 4. The cards: `Canvas` and `StaticLayout`, sizes from the tokens, a scrim chosen for encoded blending
- **`filmLayout`** is a new fixed group of `design-tokens.json`: `titleSize`, `headlineSize`, `bodySize`,
  `captionSize` and `emojiSize` (fractions of the frame's shorter side), `spacing`, and the margins of a vertical and of
  a wide frame (fractions of its width or height). Swift's `DSFilm` reads them from a new `DSFilmLayout` (package) so the
  numbers have one place; `DesignTokensContract` writes it; `DesignTokens.kt` generates `DSFilmLayout`. The four
  weights (bold, semibold, regular, medium) stay in the painter, as `DSFilm`'s: Android draws iOS's rounded design as
  the default face (ADR-0086 §5).
- **Fitting.** A line is laid out at full size; while it is taller than its `maxLines` it shrinks in steps of 0.02 of
  the size down to 0.6, then ends in an ellipsis: SwiftUI's `minimumScaleFactor` with `lineLimit`. The search is a pure
  function over a "does it fit" predicate and is tested on the JVM; breaking is greedy (`BREAK_STRATEGY_SIMPLE`, no
  hyphenation), as SwiftUI's.
- **An emoji the phone has no glyph for** (`Paint.hasGlyph`) is left out of a first's card: the title stays. A tofu box
  on a film the dad shares is worse than no emoji.
- **The scrim.** A ramp of alphas over `fade` (6 spacings), then solid. At each point of the ramp, `t` from 0 to 1, the
  alpha is `1 − encode(1 − scrimOpacity × t)`, `encode` being sRGB's transfer function: over a white photo the result
  is what iOS's linear light gives. At the solid end that is 0.5634 where iOS's alpha is 0.84; white text on a white
  photo then reaches 5.0:1 as on iOS (4.5:1 is the rule). Over darker photos the result is lighter than iOS's by up
  to about 6 of 255 levels (hand-computed at a tenth to a third of full brightness; the test computes it), never
  darker, so the text is no harder to read. The ramp is eight stops of a linear gradient, from the token, never a
  literal. The text's shadow is `DSFilmInk.shadowOpacity` at a radius of 0.4 spacings.
- **The overlay** is an `ARGB_8888` bitmap of exactly the film's size, drawn where `FilmPlacement.overlay` draws it
  pixel for pixel; a card of words fills it with `DSFilmInk.ground`; a card over a photo is clear but for its words
  and scrim. The film owns and recycles it.
- **The boss's flame** is a Material Symbol drawable (ADR-0092 §5) drawn on the canvas, as is the heart of a child on
  the way (ADR-0053 §2), on its circle and ring as home's `OnTheWayMark`.
- **Dates** are `LocalizedText.LongDay(LocalDate)` and `LocalizedText.MonthSpan(start, end, zone)` in `:localization`,
  resolved with `java.time` and `android.icu.text.DateIntervalFormat` (`yMMMM`).

### 5. The opening's family is the hero art drawn still, with no composition
- **`ArtStill.draw(context, width, height, figures)`** (`:heroart`, public) draws `StillFigure.Hero` and
  `StillFigure.Child` at rest (no clock, no cheer, no grow: iOS's `avatarsAreStill`) at the places and heights the
  painter gives, in the dark appearance, into a software `ARGB_8888` bitmap the caller owns. It walks the same
  description through the same `ArtDrawing` as `ArtCanvas` (ADR-0093 §5), its effect layers made by a
  `GraphicsContext` of its own, records the drawing into a `GraphicsLayer` and reads it back with `toImageBitmap()`:
  the glow's `BlurEffect` is drawn by the platform's renderer as on screen. Text is measured by a `TextMeasurer` with
  the system's font resolver and symbols are their vector drawables, as no composition is there to give them.
- **The painter lays the family out as home's `FamilyStage`** (`FamilyStageSize`: the child at 0.62 of the dad, on his
  ground line, overlapping by 0.06, the row centred, with no glow behind them, as iOS's film draws none) at iOS's size
  for the opening, `heroSize(fitting: width, companions: 1, atMost: min(side × 0.62, height × 0.5))`.
- **Checked on the emulator** (`ArtStillDeviceTests`): a hero with glowing gear and a child, drawn still, against the same
  figures drawn on screen by `HeroFigure` and `ChildFigure` in the dark theme, are within a mean of 6 levels a channel.
- **Nobody hosts a composition:** the renderer works with no screen, as iOS's `ImageRenderer` does, and the sheet (4.4b)
  only calls it.

### 6. When the faces are looked at: in the loader, one clip ahead, as iOS does; no pass before the film
- `SagaFilmPhotoLoader.photo(id, spec, glide)` reads the photo through `GetPhotoUseCase` at 2048 px (the stored file
  as it is), asks `FindPhotoSubjectUseCase` for its subject **first**, then decodes the bitmap as its last step (an
  `ImageDecoder`, software, upright), so no bitmap is alive while it waits on the analyzer, and a cancel before the
  decode has nothing to recycle. Nothing suspends between the decode and the return, so no cancel can drop a bitmap
  unrecycled (a cancelled `withContext` would).
- A photo that can't be read or decoded comes back as a 2 × 2 black bitmap, as iOS's `blank()`; one shown alone was
  already left out (ADR-0075).
- Reduce Motion looks for no subject at all (ADR-0047 §3).
- **Why not a pass before the film:** it adds five to ten seconds of nothing on the screen to a film that takes its own
  length, needs progress for a phase the dad has no word for, and keeps every subject for the film. The clip before a
  photo lasts 2.5 s or more (`SagaPacing.PHOTO`; a first's 3 s at the least) less the fade it takes to start the load
  (0.3 to 0.4 s), against 0.1 to 0.3 s of work, and a photo
  that is late only delays the film's next frame (ADR-0118 §2 moves the clock, never loses a frame). **The measurement
  decides** (§8): if the A32's film takes more than 3 s longer with the analyzer than without, or a frame is posted
  late more than once in a film, the pass before the film is the fall-back and `render`'s progress gets a share for it.
- The progress is the frames' as the film's (`written / (frameCount + 1)`): there is no phase of looking.
- **Measured** on the Galaxy A32 (§8's film, 91.5 s, 21 photos of 2048 px, ten with faces): 93.6 s without the analyzer,
  93.9 s and 94.4 s with it, the analyzer's own time 4.0 to 4.5 s hidden behind the clips; every frame written, thermal
  status 0. Under the 3 s bar: no pass before the film.

### 7. Wiring
`AppContainer` gains `sagaFilmRenderer: SagaFilmRendering` (lazy, once): `getPhoto`,
`DefaultFindPhotoSubjectUseCase(photoAnalyzer)`, `bundledMusic::source` and `cacheDir/SagaFilms`; `photoAnalyzer` and
`bundledMusic` become private to it. `soundtracks` and `DefaultChooseSagaFilmPhotosUseCase(photos)` are wired with the
film's query in 4.4b. No screen, no film card, no sharing, no privacy page: all 4.4b's.

### 8. The tests
- **JVM (`check`):** the script builder over `SagaFilmFixture`'s film (now in `:application`'s test fixtures: each card
  kind and its photo, dates only with the switch and in the sheet's zone, the note trimmed, credits by the hero's
  entries with a zero count left out, the child's stage at the film's end, the file name's replacements, as Swift's
  `CharacterSet` replaces them, and its cut at a whole character); the glide plan and the fade (`:domain`); the clip
  builder (frames and fades by `SagaFilmTiming`, black under words, no card over a photo alone, the music's track and
  fade); the scrim's alphas (0.5634 at the solid end, 5.0:1 over white, never darker than iOS's and at most 6.4 levels
  lighter, over every grey and every stop) and the fit search; `ContractSagaFilmTimingTests` (the new fields),
  `ContractSagaFilmCameraTests` (`:presentation`), the token reader; the use case without `rating`.
- **Instrumented, by hand on `spike36`:** `:heroart`'s `ArtStillDeviceTests` (§5); `:presentation`'s
  `SagaFilmCardPainterDeviceTests` (every card of words on its ground with nothing in the outer half of its margins, in
  Greek and English, vertical and wide; Greek and English differing; a card over a photo clear in its upper half, the
  solid scrim at 0.5634 at its bottom, white words in its lower third; the family's colours on the opening; a child on
  the way's mark; an emoji with no glyph left out) and `SagaFilmRendererDeviceTests` (a film of every card kind at a
  third of the size, with a generated photo, a tone and no subject, read back with `MediaMetadataRetriever` at each
  scene's middle in Greek and English: the ground and light words on each card of words, the photo above the scrim and
  light words on it, no scrim under a photo alone, the two languages differing on the chapter, the photo's card and the
  credits; sound in the file; progress rising to 1; a cancel during the film and one that lands as the file is
  finished leave no file).
- **`SagaFilmMeasurementTests`**, in `:presentation`'s test package, by hand on a phone, with its command in its comment:
  a sample family's first year (§6's numbers), with the platform's face detector and without. It runs from
  `:presentation`, not `:app`, because `:app`'s tests install `app.dadsaga` itself, which on the A32 holds the owner's
  saga; so `:presentation`'s tests may use `:data` (a test-only arrow in `ModuleRules`) for `FaceDetectorPhotoAnalyzer`.

### 9. The declarations
No permission, component, library or stored field: the film is a temporary file in the cache, the faces and the
subjects are in memory for one film (ADR-0121 §1). `android/app/manifest-allowlist.txt`, `docs/play/data-safety.md` and
the privacy pages don't change; 4.4b writes what the pages say about the film (ADR-0115). `.claude/rules/android.md`
adds the renderer and the card painter to what runs `:presentation:connectedDebugAndroidTest`, and
`SagaFilmMeasurementTests` to the phone's measurements. The widget links none of it.

## Rejected
- **Keeping `rating` and skipping the loop when it is `null`:** a member nothing on the platform can fill, and a test of
  a rule (ADR-0047 §2) that Android can't reach.
- **A golden of the script or the cards:** the text is localized and the cards are pixels; the script's structure is the
  storyboard's, which is recorded.
- **Leaving the glide plan in `:presentation` as iOS has it:** two platforms' alternations could drift with nothing to
  notice it but two films side by side. ADR-0118 §5 gave the same reason for the frames.
- **The scrim at 0.84:** a photo almost black under every card; **at the white-photo match only for the solid part,
  with a linear ramp:** the ramp's middle is about 0.07 of a white photo's value too dark.
- **`TextView` or `Layout` in a hidden window, or `AGSL` shaders, for the cards:** `StaticLayout` and `Canvas` give a
  bitmap with no window; a shader would match linear light exactly but ADR-0118 §7 left that to the owner.
- **Drawing the hero by a second, software, implementation of `ArtCanvas`:** a second renderer to keep equal to the
  first for the one card that shows the family.
- **A Compose capture of the family behind a port the sheet hosts** (this ADR's first draft): a composition the
  renderer can't make for itself, kept alive by the screen; drawing the same description still needs none.
- **Analyzing every photo in a pass before the film:** §6.
- **The renderer in `:app` or its own module:** it needs `:presentation`'s mappings from a hero and a child to the art
  (ADR-0037 §1's reason, unchanged).

## Consequences
- An Android film has iOS's cards, glides and fades from the same numbers, recorded; the one visible difference by
  design is the blending, with the scrim matched at the white photo.
- Swift gains about 100 lines of Domain and Presentation, two goldens' worth of tests and a `design-tokens.json` group.
  `saga-film-timing.json` is recorded again, and `saga-film-camera.json` and the token group are new, with their
  Kotlin in the same PRs: `contract-pending.json` stays `[]`.
- Android loses `PhotoAnalyzer.rating` and its use-case loop: about 40 lines and four tests.
- `:heroart` has `ArtStill`, and `ArtCanvas`'s drawing is shared with it; `:localization` two new `CalendarText`
  variants, which its resolver's read-back (`:app:connectedDebugAndroidTest`) covers; `ModuleRules` two test-only
  arrows for `:presentation` (`:contractreplay`, `:data`).
- Memory on the A32: the film's peak was PSS 165 MB with 133 MB of dma-bufs in one run, and PSS 350 MB with the dma-bufs
  unread in two (Samsung counts the GPU's memory in PSS or not, run to run): above ADR-0118's 231 MB for a film of
  plain clips, from the cards' and photos' bitmaps and their textures. Nothing failed or was lost; the A32 has 4 GB.
- 4.4a is one pull request: the rules and tokens, the cards, the loader, the renderer, the use case and the
  measurements together.

## Verification status
Read on 2026-12-11: Compose's `GraphicsLayer.toImageBitmap()` (1.13, `LayerSnapshotV28`: a `Picture` and
`Bitmap.createBitmap(Picture)`), `android.icu.text.DateIntervalFormat` (`getInstance(skeleton, Locale)`,
`format(DateInterval, …)`) and `Typeface.create(family, weight, italic)` (weights 1 to 1000). **Verified on the
emulator:** `ArtStill` against the figures on screen, the glow included (§5); the cards and a film read back in Greek and
English (§8). **On the A32:** §6's times, every frame written, thermal 0. **Not verified:** `StaticLayout`'s greedy
breaking and ellipsis against SwiftUI's on Greek text, and the scrim's look over real photos (the owner's eye on both
films of one saga, once 4.4b gives the film a screen); the analyzer's faces on real photos (ADR-0121's open item).
