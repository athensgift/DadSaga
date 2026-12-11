# ADR-0121: Android's film photos are looked at with the platform's `FaceDetector`, from the eyes it finds and nothing else, and its music is the five bundled tracks as uncompressed `:app` assets with the catalog read through `AssetManager`

**Status:** Accepted (2026-12-11; proposed the same day with Phase 4.3). Changed by ADR-0122 (§1: Android never asks for
a rating, so the `PhotoAnalyzer` port has no `rating` and the film's use case reads no thumbnail; §5: the film's
renderer reads the container's analyzer and bundled music). It changes (on Android only; Swift's production code is
untouched):
- **ADR-0047** §2 (no photo is rated, so no entry's further photos are chosen: each keeps the dad's order), §3 (no face
  is a child's, so the camera never favours a child and never always glides in; the subject is every near face), §4
  (the photo is decoded by the analyzer to a small RGB_565 bitmap, one at a time) and §5 (Data's analyzer is
  `FaceDetectorPhotoAnalyzer`).
- **ADR-0084** §3 (Music row: the tracks are `:app`'s assets, read in place from `SagaMusic/Resources`, stored
  uncompressed) and its Data layer's `PlatformPhotoAnalyzer`, named `FaceDetectorPhotoAnalyzer`.

## Context
- ADR-0084 allows one thing to look at photos on Android: `android.media.FaceDetector` (API 1, not deprecated). ML Kit
  sends usage metrics to Google and `INTERNET` is never allowed (ADR-0004, ADR-0083 §7).
- `FaceDetector(width, height, maxFaces)`: "the width of the image must be even"; `findFaces(bitmap, faces)` needs a
  565 bitmap "for now", returns the count, and throws `IllegalArgumentException` when the bitmap's size isn't the
  detector's or the array isn't `maxFaces` long. A `Face` has `confidence()` (0 to 1; `CONFIDENCE_THRESHOLD` is 0.4,
  "above 0.3 is usually good enough"), `eyesDistance()` and `getMidPoint(PointF)`. It has no box, no age, no rating,
  no saliency and no `close()`: only a finalizer frees it. It is reported to find frontal, roughly upright faces
  only; the documentation says neither.
- Vision's `DetectFaceRectanglesRequest` gives a box and ADR-0047 §3 builds on it: `PhotoSubject.framing` grows each
  near face by 35 % and joins them (children's only, when any face looks like one), and drops faces under a third of
  the tallest face's height.
- ADR-0089: a stored photo is one upright JPEG of at most 2048 px, with no EXIF orientation. `:application` already has
  `PhotoAnalyzer`, `DefaultChooseSagaFilmPhotosUseCase` and `DefaultFindPhotoSubjectUseCase` (4.1b), and `:domain` has
  `PhotoSubject`, tested by hand; no golden holds it.
- The film is paced at its own frame rate (ADR-0118 §2), and the photo loader of 4.4a reads one clip ahead of the one
  being written (ADR-0047 §4): a photo's analysis has the length of the clip before it, seconds, for nothing else.
- The five tracks and `soundtracks.json` are in `Packages/DadSagaKit/Sources/SagaMusic/Resources`, outside the content
  folder `:data` reads, so only the app carries them (ADR-0036 §8). They are AAC-LC `.m4a`, 44.1 kHz, 132 to 148 s,
  about 10 MB in all (ADR-0052). `AssetManager.openFd` "must be uncompressed, or an exception will be thrown";
  `AndroidResources.noCompress` is the list of extensions stored uncompressed. `:filmkit` takes a `MusicSource`
  (ADR-0119 §1) and knows nowhere the music is.
- `SoundtrackRepository` is `Soundtrack(…, audio: String)` with Swift's `throws` kept: it is content, and a catalog that
  can't be read is the app broken, as `ContentRepository` (ADR-0087 §1, §3).

## Decision

### 1. What the platform sees, and what that does to the film
| | Vision (iOS) | `FaceDetector` (Android) |
|---|---|---|
| `faces` | boxes; a child or an adult for each near one | eyes; **`isChild` is `null` for every face** |
| `rating` | aesthetics and utility | **`null`** |
| `salientObjects` | attention saliency | **empty** |

- **Ratings `null`:** nothing is rated, so `choosingPhotos` returns the storyboard as it was and each entry keeps
  today's photos in the dad's order (ADR-0047 §6, "without Vision, a film is exactly today's film"). The fifth photo of
  an entry is never in an Android film. `DefaultChooseSagaFilmPhotosUseCase` still loads a thumbnail of each candidate
  to ask for a rating that is never given: 4.4a, which first calls it, decides whether Android calls it at all.
- **No face is a child's:** `framing` frames every near face, with `showsChild == false` (§3 of ADR-0047). So the camera
  goes to a photo's faces together, a baby and the dad in one frame, not to the baby; and the "always glides in on a
  child" rule never fires: glides alternate as they do for adults. A face that is not near (under a third of the
  tallest's height) still never draws the camera.
- **No saliency:** a photo with no face found has no subject and gets today's glide, 1.12 towards the fixed point.
- **Nothing is judged (ADR-0006).** A face is a place in a photo, for one film, in memory; it is never kept, logged,
  shown or sent. Android estimates no age, which ADR-0047 §7 allows only as a guess. The analyzer logs nothing.

### 2. `FaceDetectorPhotoAnalyzer` (`:data`, `app.dadsaga.data.photoanalysis`)
- **The one class that imports `android.media.FaceDetector`**, a `PhotoAnalyzer` that never throws (ADR-0087 §1):
  `rating` and `salientObjects` are `null` and empty and say why in their KDoc; `faces` is the work.
- **Decoding:** `ImageDecoder` (as `AndroidPhotoCodec`, ADR-0089), `setAllocator(ALLOCATOR_SOFTWARE)`,
  `setMemorySizePolicy(MEMORY_POLICY_LOW_RAM)` ("an opaque 8-bit image *may* be" RGB_565) and `setTargetSize` to an even
  width and height with the longest side at most `LONGEST_SIDE`. A bitmap that is not RGB_565 after that is copied to
  it and the first recycled. Stored photos have no EXIF to apply and the decoder applies one if it ever meets it, so
  the bytes' orientation is whatever the dad sees. Bytes that aren't an image give no faces.
- **The size, `LONGEST_SIDE`, is 640 px** (a 1/3.2 scale of a stored photo; 600 KB as RGB_565): a face worth
  framing (a third of the tallest's height or more) is tens of pixels across at that size. 480, 640 and 1,024 were
  measured on the Galaxy A32 (§6): 640 costs about 0.1 s a photo, 1,024 twice that and half a second with the tries.
- **At most 8 faces,** the detector's `maxFaces`. Which eight the detector keeps of a larger group, its
  documentation doesn't say.
- **Confidence:** a face counts at `Face.CONFIDENCE_THRESHOLD` (0.4) or more. A false face moves the camera to nothing,
  a missed one leaves today's camera, so the stricter documented constant is the start; 0.3 is the measured fallback.
- **The region from the eyes** (a pure function, `EyeFace`, tested on the JVM; no Android type in it): for a pair at
  mid-point `(x, y)` and distance `d`, in the bitmap's pixels, the face's box is `2.4 d` wide and `2.8 d` high, its left
  at `x − 1.2 d` and its top at `y − 1.1 d` (the eyes 39 % down a face, as Vision's boxes have them, forehead to
  chin), divided by the bitmap's size and cut to the photo. These are measured by eye on the owner's photos, with the
  film, not derived: the 35 % margin `PhotoSubject` adds and the third-of-the-tallest rule, which scales with `d`, make
  the subject insensitive to each of them by itself. They are constants in one place.
- **Rotated tries, adopted after the measurement (§6):** a photo with no face found upright is tried again turned 90° and 270°, in that
  order, stopping at the first that finds one; the box is made in the turned frame and mapped back, its width and
  height swapping. Babies lie on their sides and `FaceDetector` is reported to need an upright face. It costs a
  rotated copy (recycled at once) and two more detections on the photos with no face, which in a baby's saga is a good
  part: on the A32 such a photo takes about 0.2 s at 640 px instead of 0.1 s. The same threshold holds for the turned
  tries; whether it must rise because they fire on hands or feet is judged on the owner's photos with the film (4.4b).
- **One photo at a time, always freed:** a dispatcher limited to one thread (`Dispatchers.Default
  .limitedParallelism(1)`, injected), a bitmap in a `finally` that recycles it. The native detector has no `close()`
  and is made for one call, so a film of many photos leaves finalizers behind: the measurement (240 looks) showed no
  native heap left behind, so a detector is made for each look and none is kept.
- **Cancellation:** the coroutine is checked on entering the analyzer's dispatcher, after the decode and between tries; a `findFaces` that has started finishes (it can't be interrupted, a fraction of a second), and a cancelled
  analysis returns no faces and throws nothing but `CancellationException`, as the use cases of ADR-0087 §4 expect.
- **Never throws:** `IOException` (a `DecodeException` is one), `IllegalArgumentException` and `IllegalStateException`
  from the decoder give no faces, and so does the detector's `IllegalArgumentException`. Around the tries no
  `IllegalStateException` is caught: a `CancellationException` is one, and a cancel must get through. An `Error` is
  not caught. A picture under 32 px on its shorter side (a sliver, a speck) is not given to the detector.

### 3. `PhotoSubject` gets a golden: `contract/rules/photo-subject.json`
- Android's inputs to `PhotoSubject` are now different from iOS's (faces without ages), and its tests were ported by
  hand with inequalities, not values. The rule both platforms must agree on is the framing and the foreground test, so
  it is recorded like every Domain rule (ADR-0083 §6): the golden holds its cases' inputs and Swift's answers.
- **Cases:** faces with `isChild` true, false and missing in every mix; the foreground boundary at exactly a third of the
  tallest and an ulp either side; a face at each edge and corner (the margin cut to the photo); saliency without a face,
  with one, and none; the empty photo. Regions and results are fractions (hex bits), `isChild` a missing key for `nil`,
  and the answer is the framing (`region`, `showsChild`) or no key, and for every face whether it is near.
- **Swift** (tests only): `Tests/DomainTests/PhotoSubjectContract.swift` records it and
  `ContractPhotoSubjectTests.swift` writes and checks it, `.serialized` like its neighbours. **Kotlin:**
  `ContractReplay.PHOTO_SUBJECT` and its entry in `replayedFiles`, and `ContractPhotoSubjectTests` in `:data`'s tests,
  which answers each case through `:domain`'s `PhotoSubject.framing` and `isInForeground`.
  `contract/README.md` describes its format. The pending list stays empty: the replay is in the same pull request.
- **The eyes-to-box mapping has no golden:** only Android has eyes; Vision has boxes. It is tested on the JVM with
  its own numbers.
- **"Which track a film gets" has none either:** remembered, else the first, else `NoSoundtrack` is
  `DefaultGetSagaFilmUseCase`'s, tested by the ported `SagaFilmUseCaseTests`. The tracks are not contract content: iOS
  keeps them in a target of their own and the frozen fixture catalog has none.

### 4. The music: the folder in place, the catalog through `AssetManager`
- **`:app`'s assets are `Packages/DadSagaKit/Sources/SagaMusic/Resources`** (`sourceSets.main.assets.srcDir`): the five
  `.m4a` and `soundtracks.json`, never copied into `android/`. Only the app carries them; the widget is another module
  and has no assets.
- **`androidResources.noCompress += "m4a"`** in `:app`, so `AssetManager.openFd` works: the files are AAC already, and
  stored they cost the same. AGP already leaves `.m4a` uncompressed by default; the line says that the film depends
  on it. Checked on a release build: the APK lists each track as `Stored`, and the bundle's own configuration names
  `**.[mM]4[aA]` among the files Play's APKs keep uncompressed (a bundle deflates everything inside itself).
- **`BundledSoundtrackRepository(assets: AssetManager)`** in `:data`, a `SoundtrackRepository` that reads
  `soundtracks.json` through `JsonResourceDataSource`'s own strict reader (an internal constructor taking the opener, as
  its tests do, so the JVM reads the real file), validates it and keeps it once, on `Dispatchers.IO`, under a `Mutex`
  like `BundledContentRepository`. `Soundtrack.audio` is the `file` key. It **throws** `ContentDataError`, as Swift's
  repository throws: `MissingResource` for a catalog that isn't there, `Undecodable` for a malformed one, and the new
  `UnknownLicence(itemID, licence)` (`original`, `cc0`), `DuplicateID` and `EmptyText(itemID)` (a blank title, mood or
  artist in either language). A read that fails midway throws that `IOException` itself, as the content catalog's
  does. It never throws `CancellationException` of its own. A file named by a track is checked at load, as on iOS: a
  track whose file isn't among the assets throws `MissingResource(file)`.
- **A track becomes a `MusicSource` in `:app`:** `BundledMusic(assets)`, `fun source(track: Soundtrack): MusicSource =
  MusicSource { assets.openFd(track.audio) }`. `:data` doesn't know `:filmkit` (`ModuleRules` allows it in tests only)
  and `:filmkit` doesn't know the tracks (ADR-0119 §1); `:app` knows both and gives the film's presenter of 4.4a a
  `(Soundtrack) -> MusicSource`. `ModuleRules` needs no new arrow.
- **The `AssetFileDescriptor` of an asset has an offset in the APK**, which `MusicSource.of(File)`'s (offset 0, unknown
  length) never had: `MediaExtractor.setDataSource(AssetFileDescriptor)` takes the offset and the length, and a film
  made from a bundled track is the test that proves it (§6).
- **Every track outlasts the longest film, checked on every `check`** (ADR-0052 §2): a JVM test in `:data` reads each
  file's duration from its `mdhd` box (about 40 lines, test-only), makes the longest film the Kotlin content allows with
  `SagaStoryboard`, the way Swift's test does, and compares. It holds no count of firsts.

### 5. Wiring
`AppContainer` gains `soundtracks` (`BundledSoundtrackRepository(context.assets)`), `bundledMusic` and `photoAnalyzer`
(`FaceDetectorPhotoAnalyzer`), each lazy and once, for 4.4a and 4.4b. Nothing calls them in this pull request: no
screen, no film card, no sharing, no privacy page.

### 6. The tests
- **JVM (`check`):** `EyeFace` (the proportions, the clamps at each edge, a face half out of the photo, rotation by 90°
  and 270° mapped back with width and height swapped, the even size from any aspect, never above the original, an
  odd side and a tiny photo); `ContractPhotoSubjectTests`; `BundledSoundtrackRepositoryTests` (the five ids in order, each
  original by DadSaga with both titles and moods, every `audio` a file of the folder, `UnknownLicence`, `DuplicateID`, a
  blank title or mood or artist, `Undecodable`, `MissingResource`, one load for calls at the same time, a failed load not
  kept); the outlasting test of §4; `DefaultGetSagaFilmUseCase` is already tested.
- **Instrumented in `:data`'s `androidTest`, run by hand on `spike36`** (`FaceDetectorPhotoAnalyzerDeviceTests`):
  bytes that aren't an image give nothing and no exception; generated JPEGs with no face (a plain field, noise, iOS's
  bright square on dark, odd sizes, one pixel, a sliver, a transparent PNG) give no face; a cancelled analysis throws
  only `CancellationException` and the next one is whole; and, on a photo of a face, **one face whose box holds the
  eyes**, a photo of three the three and a subject that holds them all, a face lying on either side found with its box
  lying too, and not found with the tries off. **No photo of a person is committed:** the faces are drawn in the test
  (`DrawnFaces`: two dark eyes under brows on a shaded oval of skin, a nose and a mouth), which the platform's detector
  finds on the emulator and on the A32 alike. What it finds in real photos is judged with the film, on the owner's own.
- **Instrumented in `:app`'s `androidTest`, by hand** (`BundledMusicFilmDeviceTests`): for each of the five tracks, a four-second film of plain clips with the track as its music and a 1 s fade, written through `FilmEncoder`, has one
  video and one AAC track at the spec's rate, two channels, and a sound that is not silent and falls to the end. This
  is the proof for the asset's offset and for `noCompress`.
- **`PhotoAnalysisMeasurementTests`** in `:data`'s `androidTest`, in the test's own package, never the app's, with the
  command in its comment, as `FilmMeasurementTests`: eight generated photos as the store keeps one (2048 px; a face,
  a small one, three, one lying each way, none), each looked at five times at 480, 640 and 1,024 px, upright only and
  with the tries, with the decode timed alone and the PSS sampled. It logs counts and times, never a region.
- **The Galaxy A32, 2026-12-11** (median of five, per photo; the worst look in brackets):

  | Longest side | A face found upright | No face upright, with the tries | Upright only | Decode alone |
  |---|---|---|---|---|
  | 480 px | 48–68 ms (104) | 89–125 ms (137) | 46–65 ms (147) | 31 ms |
  | **640 px** | **85–96 ms (141)** | **158–227 ms (283)** | 77–113 ms (271) | 45 ms |
  | 1,024 px | 166–200 ms (422) | 338–530 ms (648) | 146–186 ms (306) | not kept |

  Every drawn face was found at every size, the lying ones only with the tries, and none in the photos without one.
  Peak PSS over the 240 looks was 160 MB from 144 MB before the first (the test's own photos included), and the native
  heap ended lower than it began. So: 640 px, the tries on, 0.4. Fifty photos with no face in any cost about
  ten seconds on this phone, fifty of faces five; when in a film's making they are looked at is 4.4a's.

### 7. The declarations
- **No permission, component, library or stored field:** `FaceDetector`, `ImageDecoder` and `AssetManager` are the
  platform's, and nothing is written. `android/app/manifest-allowlist.txt` does not change, and
  `:app:checkMergedManifest` shows it. The tracks are the app's own content, not data it handles.
- **`docs/play/data-safety.md`** goes to version 21 with a row for 4.3 that says so (the answers don't change: nothing
  leaves the phone, and a face found in memory for one film is not collected), and its sentence on the photos' classes
  names `FaceDetector`. **The privacy pages don't change** (ADR-0115): the sentence on films in `web/privacy` names the
  iPhone, which stays true, and 4.4b writes what Android's film says when it has one.

## Rejected
- **ML Kit, or any model:** it sends usage metrics, or is a library and a model the app must ship and vouch for
  (ADR-0004, ADR-0084).
- **Guessing a child from the face's size or its position:** an age is not in the eyes; a wrong guess moves the camera
  to the wrong person, and Android has no classifier to guess with (ADR-0047 §3 uses Vision's).
- **Rating by sharpness, brightness or the number of faces:** a score of the dad's photos from nothing a dad would
  recognise, and ADR-0047 §7 says nothing may turn them into one.
- **A rating or saliency model written for Android:** neither exists on the platform and neither can be checked
  against Swift's.
- **`BitmapFactory` for the analysis:** it ignores EXIF orientation (ADR-0089), and its sample sizes are powers of two,
  so an even width and the target size are not reachable without a second copy.
- **The tracks as `res/raw`:** a resource ID and a generated `R` for content that is read by name from a JSON file, and
  `soundtracks.json` would have to be somewhere else.
- **Copying each track to the cache before playing it:** 10 MB written for no reason, and a second path.
- **The catalog as a Java resource of `:data`, beside the content:** the JSON would be in a second place from the audio
  it names. iOS keeps both in one target; here one folder is one `assets.srcDir`.
- **Play Asset Delivery for the tracks:** 10 MB, no reason to split the base.
- **Making `isInForeground` or `framing` platform code:** the rule is Domain's and both platforms run the same one.

## Consequences
- An Android film frames the faces it finds and nothing else: no photo is chosen over another and no child is
  favoured. A dad and a baby in one photo are framed together at up to 1.4, as Swift frames adults.
- A face the detector misses (turned away, in profile, tilted, small) is framed as today; the film is never worse than
  the one with no analyzer.
- `:app` grows by about 10 MB, stored; the widget by nothing. `:data` gains one platform class, the repository and a
  pure function; `ContentDataError` gains `UnknownLicence`, and `ContentDataErrorContract` its line.
- `contract/` gains a file and Swift gains tests only: iOS's behaviour doesn't change.
- 4.4a's film presenter takes a `(Soundtrack) -> MusicSource` and a `PhotoAnalyzer` from the container.
- Rule files: `.claude/rules/android.md` adds `data/photoanalysis` to the files whose change runs
  `:data:connectedDebugAndroidTest`, and `BundledMusic`, the music assets and `noCompress` to what runs
  `:app:connectedDebugAndroidTest`.

## Verification status
Read in the Android reference on 2026-12-11: `FaceDetector` (the constructor's even width; `findFaces`' 565 bitmap and
its `IllegalArgumentException`; no `close()`, only a finalizer), `FaceDetector.Face` (`CONFIDENCE_THRESHOLD` 0.4,
`confidence()`, `eyesDistance()`, `getMidPoint`, `pose` with no stated range; nothing of orientation), `ImageDecoder`
(`setTargetSize`, `setAllocator`, `setMemorySizePolicy` with "may be compressed into RGB_565", the default hardware
allocator), `BitmapFactory.Options` (`inPreferredConfig` is a request), `AssetManager.openFd` (uncompressed only,
`IOException`), `AndroidResources.noCompress` (AGP 9's property, a collection of extensions "stored uncompressed in the
APK"). **Measured on 2026-12-11** (§6): `FaceDetector` runs on the
emulator's image and on the A32 and finds a drawn face, upright only, so the fixtures are generated; the times and the
memory of a detector made for each photo; `noCompress` stores the `.m4a` in the APK and in the bundle (the film made
from each track reads them by descriptor). **Not verified, and what verifies it:** the face's proportions and what the
detector finds in real photos (hands, feet, a poster), by eye with the film on the owner's own photos, in 4.4b.
