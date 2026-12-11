# ADR-0122: Android's film renderer: the script and the clips are `:presentation`'s, the glide plan and the music fade are Domain rules with goldens, no photo is rated, the faces are looked at one clip ahead, the cards are drawn on `Canvas` with a scrim chosen for encoded blending, and the opening's family is a Compose capture

**Status:** Proposed (2026-12-11), for the owner to accept with the first PR of Phase 4.4a. It changes (Swift's
production behaviour is untouched; what Swift gains is named in §2):
- **ADR-0121** §1 (4.4a decides: Android never asks for a rating, and the port has no `rating`) and §5 (the container's
  `photoAnalyzer`, `soundtracks` and `bundledMusic` are read by the renderer and the film's use cases).
- **ADR-0047** §5, on Android only (the `PhotoAnalyzer` port has two members, `faces` and `salientObjects`;
  `ChooseSagaFilmPhotosUseCase` only leaves out the photos that can't be read).
- **ADR-0118** §5 (`saga-film-timing.json` also records each clip's glide and the music's fade) and §7 (the cards'
  alpha, which it left to 4.4a, is chosen here).
- **ADR-0119** §5 (the 3 seconds become `SagaFilmTiming.musicFadeOutSeconds` in both Domains, as it said they would;
  this ADR does change Swift files, which it said it did not).
- **ADR-0084** §7 (Film: the opening's picture of the family is a Compose capture, not text on `Canvas`; the rest of the
  cards are `Canvas` and `StaticLayout`) and §3's film-timing row (the golden grows).
- **ADR-0086**, its deferred item "Android PR 4.4a": `DSFilm`'s type and layout ratios join `design-tokens.json`.
- **ADR-0037** §2 and §3, on Android only: the scrim is not 0.84 opaque but a ramp of alphas that gives the same light
  over a white photo (§4).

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
  canvas, and a `GraphicsLayer` is made by the composition's `GraphicsContext`. The documented way to a bitmap of a
  composable is `rememberGraphicsLayer()`, `record {}` in `drawWithContent`, then `toImageBitmap()`.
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
  alternate, in first; with Reduce Motion none glides. `Clip` gains `glide`, so `clips(for:)` answers it, and the
  golden's clips gain a `glide` key, missing for a clip with no glide (Reduce Motion is recorded by neither side's
  cases, only tested by value on each). `SagaFilmTimelineBuilder` asks it instead of its own counter, as ADR-0118 §5
  has it ask for frames; a Presentation test holds `card.photoID != nil` to `SagaScene.photoID != nil` over a film with
  every kind of scene.
- **The motion.** A pure `SagaFilmMotion` (Swift `Presentation`, Kotlin `:presentation`): the default close-up
  `FilmCamera(1.12, 0.5, 0.45)`, `subjectZoomLimit` 1.4, and `motion(glide, framing?, pictureSize, spec)` which returns
  the glide it ends with (a child's framing makes it `inward`) and the `FilmMotion`. `SagaFilmPhotoLoader.photo`
  calls it, so Swift's behaviour is the same. **Golden** `contract/rules/saga-film-camera.json`, recorded by
  `ContractSagaFilmCameraTests` (PresentationTests): the constants, then cases of photo size (4:3, 3:4, square,
  panorama, 2048 px, a few pixels) × both formats × subject (none; small; at each edge and corner; large; a group
  that overflows 1.4) × glide, with the camera's start and end as bits. Kotlin replays it in `:presentation`'s tests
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
- **`SagaFilmRendering.render(script, family, progress)`** returns the `File` and throws; `family` is the capture of
  §5. `progress` is called on the main dispatcher, in order, whole percents only, never after `render` returns, as
  iOS's. The film is written in `cacheDir/SagaFilms/<uuid>/<name> – DadSaga.mp4`; the folder is emptied before each film
  and by `discardFilms()`. `SagaFilmRenderError` has `cardNotDrawn`, `pictureNotDrawn`, `notEnoughSpace` (also from
  `FilmError.NotEnoughSpace`) and `nothingToShow`; the words for them are 4.4b's.

### 4. The cards: `Canvas` and `StaticLayout`, sizes from the tokens, a scrim chosen for encoded blending
- **`filmLayout`** is a new fixed group of `design-tokens.json`: `titleSize`, `headlineSize`, `bodySize`,
  `captionSize` and `emojiSize` (fractions of the frame's shorter side), `spacing`, and the margins of a vertical and of
  a wide frame (fractions of its width or height). Swift's `DSFilm` reads them from a new `DSFilmLayout` (package) so the
  numbers have one place; `DesignTokensContract` writes it; `DesignTokens.kt` generates `DSFilmLayout`. The four
  weights (bold, semibold, regular, medium) stay in the painter, as `DSFilm`'s: Android draws iOS's rounded design as
  the default face (ADR-0086 §5).
- **Fitting.** A line is laid out at full size; while it is taller than its `maxLines` it shrinks by a twentieth of the
  size down to 0.6, then ends in an ellipsis: SwiftUI's `minimumScaleFactor` with `lineLimit`. The search is a pure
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
- **The boss's flame** is a Material Symbol drawable (ADR-0092 §5) drawn on the canvas.
- **Dates** are `LocalizedText.LongDay(LocalDate)` and `LocalizedText.MonthSpan(start, end, zone)` in `:localization`,
  resolved with `java.time` and `android.icu.text.DateIntervalFormat` (`yMMMM`).

### 5. The opening's family is a Compose capture, behind a port
- **`FamilyPicture`** (`:presentation`, a `fun interface`): `suspend fun draw(family: SagaFilmFamily, widthPx: Int,
  heightPx: Int): Bitmap`, the picture of the dad and the child standing as they were, on a clear ground. Its
  implementation composes `:heroart`'s figures at rest in a composition and returns the pixels of a `GraphicsLayer`
  (`rememberGraphicsLayer`, `record`, `toImageBitmap`). The renderer draws the name and the period on `Canvas` under it.
- **`:heroart` gets two public composables**, `StillHeroAvatar` and `StillChildAvatar`: what `HeroFigure` draws today
  for the reference set (no clock, no cheer, no grow, no haptic): iOS's `avatarsAreStill`.
- **Who hosts the composition** is the caller of `render`: the film sheet (4.4b) in its own, a Compose test rule in the
  tests. The film stops when the app leaves the screen (ADR-0084 §7), so the composition is alive for as long as the
  film is.
- **A spike comes first (4.4a-ii), with its fall-backs, and this ADR records which held:** (a) a hero with glowing gear
  and the child, at rest, off the visible part of the sheet, come back in the right pixels and with the glow; (b) if a
  node placed out of sight is not drawn, the capture host sits under the progress UI at its size; (c) if neither
  works, the opening draws the figures without their glow and without the capture, from `:heroart`'s own still
  description, and this ADR is amended before the PR. A software `ImageBitmap` canvas is **not** an option as it is:
  the glow is a `RenderEffect` on a `GraphicsLayer`.

### 6. When the faces are looked at: in the loader, one clip ahead, as iOS does; no pass before the film
- `SagaFilmPhotoLoader.photo(id, spec, glide)` reads the photo through `GetPhotoUseCase` at 2048 px (the stored file
  as it is), asks `FindPhotoSubjectUseCase` for its subject **first**, then decodes the bitmap as its last step (an
  `ImageDecoder`, software, upright), so no bitmap is alive while it waits on the analyzer, and a cancel before the
  decode has nothing to recycle. The decode and the return have no suspension point between them; a cancel that lands
  there recycles the bitmap in a `catch (Throwable)`, since a cancelled `withContext` drops its result unrecycled.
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

### 7. Wiring
`AppContainer` gains `sagaFilmRenderer: SagaFilmRendering` (lazy, once): `DefaultGetPhotoUseCase(photos)`,
`DefaultFindPhotoSubjectUseCase(photoAnalyzer)`, `bundledMusic::source` and `cacheDir/SagaFilms`.
`soundtracks` is read by the film's query from 4.4b. No screen, no film card, no sharing, no privacy page: all 4.4b's.

### 8. The tests
- **JVM (`check`):** the script builder (each card kind and its photo, dates only with the switch, a quest with no photo
  is dropped, credits by the hero's entries with zero counts and the absent title left out, no age anywhere, the file
  name's replacements and its cut at a whole character, music is the chosen track); the glide plan (alternation over a
  film with every kind of scene, Reduce Motion); the clip builder (frames and fades by `SagaFilmTiming`, the music's
  fade, scenes and script one to one); the motion; the scrim's alphas against the encode function and the white-photo
  contrast (4.5:1) and the dark photos' difference; the fit search; the margins; `ContractSagaFilmTimingTests` (the
  new fields), `ContractSagaFilmCameraTests` and the token reader; the use case without `rating`.
- **Instrumented, in `:presentation`'s `androidTest`, by hand on `spike36`:** the painter's cards pixel by pixel (the
  ground's colour, a clear overlay over a photo, the scrim's alpha at its rows, white pixels only inside the margins, a
  long title on two lines and a title too long even at 0.6 ending in an ellipsis, in Greek and in English, vertical and
  wide, the flame, an emoji with no glyph); the family capture under a Compose test rule; a short film of every card
  kind at a sixth of the size, written by `SagaFilmRenderer` with generated photos (one white, one dark), a tone as its
  music and a fake subject, and read back with `MediaMetadataRetriever` at each card's middle: ground, text and scrim
  rows, the text against its background at 4.5:1 or more over the white photo, the Greek and English films differing
  where the text is; a cancel at every phase leaves no file and no live bitmap; a photo that can't be decoded gives a
  black scene and a film.
- **Instrumented in `:app`'s `androidTest`, by hand:** `SagaFilmAppDeviceTests`, one film from the sample family with
  the real analyzer, a bundled track and drawn photos; and **`SagaFilmMeasurementTests`**, with the command in its
  comment, in the test's own package: a 90 s film of 22 photos on the Galaxy A32, with the analyzer and without, its
  time, the peak PSS with the dma-bufs, the thermal status, the frames posted late and the analyzer's time in the
  loader.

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
  first for the one card that shows the family; only §5's fall-back (c), if the capture can't be had.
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
- `:heroart` has two new public composables; `:localization` two new `CalendarText` variants, which its resolver's
  read-back (`:app:connectedDebugAndroidTest`) covers; `ModuleRules` one test-only arrow.
- The film sheet (4.4b) has to host the family capture, and says what it asks of the caller.
- 4.4a is three pull requests (`.claude/plans/feature-android-film-renderer.md`): the rules and the tokens; the cards
  and the capture; the loader, the renderer, the use case and the measurements.

## Verification status
Read on 2026-12-11: Android's `GraphicsLayer` and the guide's "Write contents of a composable to a bitmap"
(`rememberGraphicsLayer`, from Compose 1.7), `android.icu.text.DateIntervalFormat` (`getInstance(skeleton, Locale)`,
`format(DateInterval, …)`, thread-safe to format) and `Typeface.create(family, weight, italic)` (weights 1 to 1000).
Read in the code: `ArtCanvas`'s glow is a `GraphicsLayer` with a `BlurEffect`, drawn through `LocalGraphicsContext`;
`HeroFigure` is the still figure the reference set draws; `FilmTrack` loads the next clip once the current one has
faded in; `ModuleRules` and `:presentation`'s build file already carry `:filmkit`. **Not verified, and what verifies
it:** that a node placed out of sight is drawn into its layer (§5's spike); `StaticLayout.Builder`'s greedy breaking
and ellipsis against SwiftUI's on Greek text (the card tests, then the owner's eye on both films); whether the
analyzer in the loader costs the A32's film more than 3 s (`SagaFilmMeasurementTests`); the scrim's 6-level bound
(the JVM test computes it).
