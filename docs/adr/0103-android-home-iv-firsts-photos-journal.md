# ADR-0103: Android's home, part four: firsts in two steps and their pages, the note and photos on every sheet with the last journal, photos from the system picker and from the camera app through the app's own `FileProvider` (no permission), each made a draft copy as it arrives, a first's date read from its photos with the platform's `ExifInterface`, and the unsaved-changes question on every way out; in three pull requests

**Status:** Accepted (2026-12-04; proposed 2026-12-03). The architect drafted it for Android PR 2.6d (`android-plan.md` §5, Phase 2:
"Presentation | home IV: firsts in two steps, photos (picker, camera), note, a first's page, the photo viewer, the
unsaved-work guard (ADR-0050); the privacy pages (camera, picker) | L"), on `feature/android-home-iv`. The owner
chose (2026-12-03) three pull requests (§1) over the architect's five, for fewer reviews and session starts; the
wording of `photos_couldnt_be_opened` without the cloud (§13); and the loss of an open sheet's draft when Android ends
the app under the camera (Risks). 2.6d-i is planned in full (§6–§8); the others are in outline (§9–§12), and each adds
what it built under Verification status, as ADR-0100 did.

Changed by ADR-0123 (§5: the `FileProvider` of this ADR's §3 is no longer the camera's alone: `CameraShotProvider`
becomes `SharedFileProvider`, and its authority and paths file are renamed).

It answers ADR-0098 §8's, ADR-0099 §9's and ADR-0100 §14's 2.6d rows and changes:
- **ADR-0099:**
  - §3: `HomeSheet` gains the sheet's `journal` draft and `isAskingToDiscard`. `SheetCard` gains `MomentCapture`, with
    its step. `QuestDetail` and `BossDetail` gain `lastJournal`.
  - §4: `dismissSheet()` asks when something would be lost. `completeSelectedQuest` and `defeatSelectedBoss` record the
    draft's note and photos in place of `JournalInput.EMPTY`, and wait while photos load.
  - §5: the host's `confirmValueChange` also refuses Hidden while something would be lost, and asks.
  - §9's 2.6d row is decided.
- **ADR-0100:** §14's 2.6d items are decided (§11).
- **ADR-0098:**
  - §4: `MomentCard` gains its cover and photo count, and `Moments` gains whether a first can still be captured.
  - §8's 2.6d row is decided.
- **ADR-0101,** §7 on Android: the reader is the platform's `android.media.ExifInterface`. It reads a cached copy of the
  pick, not bytes in memory, inside the Data class that brings the photo in. ADR-0101 §4's rule is
  `DefaultLoadPhotosUseCase.takenDate` (§5).
- **ADR-0042,** on Android:
  - §3: the system photo picker; the camera app through `CameraShotProvider`; a pick kept as a draft copy, not as it
    came (§4).
  - §4: the viewer, a full-screen dialog (§12).
- **ADR-0050,** §4 on Android: `UnsavedWork` comes with links in 3.2. Until then the modal sheet is the only editor and
  nothing from outside can hide it (§10).
- **ADR-0089,** §5: the codec's `jpeg` takes its JPEG quality: 82 for the store, 95 for a draft copy (§4).
- **ADR-0091:** `PickedFileOpener` and `ContentResolverOpener` move from `data.sagacopy` to `data.files`. The copy's
  import and the photos brought in share them.
- **ADR-0096,** §2: `LocalizedText` gains `DayMonth`, a day and abbreviated month with no year (2.6d-ii, §9).

## Context
- **What exists:**
  - `:application` has every write 2.6d needs: `CaptureMomentUseCase`, `UpdateMomentUseCase`, `DeleteEventUseCase`,
    `UndoRecordUseCase`, `GetPhotoUseCase`, `CompleteQuestUseCase` and `DefeatBossUseCase` taking a
    `JournalInput(note, photos: List<ByteArray>)`, `EntryPhoto.Kept` and `EntryPhoto.Added`, and
    `DadProgress.lastJournal`.
  - `:data` has `FilePhotoStore` and `AndroidPhotoCodec` (ADR-0089), plus `PickedFile`, read through
    `PickedFileOpener` (ADR-0091).
  - `AppContainer` already builds `captureMoment` and `updateMoment` "for home's moments in 2.6d".
  - Nothing brings a photo in, reads a taken time, or draws a first's sheet, a journal or a viewer.
- **iOS** keeps a pick's original bytes (`Data`) in `PhotoDrafts` until Save, then the store decodes them at 2048 px
  and writes JPEG 0.82. It reads the taken time from those bytes with ImageIO (ADR-0101).
- **Android's facts, read on 2026-12-03** (Verification status):
  - **`PickMultipleVisualMedia(maxItems)`:**
    - It requires more than one item: `require(maxItems > 1)`.
    - It launches with the smaller of its own limit and the request's `maxItems`.
    - It uses the system picker on Android 13, which needs no permission. Access to a pick lasts until the app's
      process ends or the phone restarts.
    - `PickVisualMediaRequest` has `maxItems` and `isOrderedSelection` from activity 1.10.0; the app has 1.13.0.
  - **`TakePicture`:**
    - It is `ACTION_IMAGE_CAPTURE` with `EXTRA_OUTPUT` and both URI grant flags.
    - It returns `true` on `RESULT_OK`.
    - An app that declares `CAMERA` without holding it gets a `SecurityException`; an app that doesn't declare it
      needs nothing.
    - The camera app writes the full-size photo to the Uri, which must be one it can write. A file in the app's
      private storage needs a `content://` Uri from a `FileProvider`.
  - **`FileProvider`** (androidx.core, already in the release at 1.19.0):
    - The docs advise a subclass: used directly "this is not reliable and will causes crashes on some devices".
    - It maps only the folders its XML names, and `getUriForFile` throws `IllegalArgumentException` for any other file.
    - An intent's grant lasts while the receiving activity's stack is active.
  - **`android.media.ExifInterface`:**
    - It reads JPEG, HEIF and others from a `File` or a stream, with `TAG_DATETIME_ORIGINAL` (API 24) and
      `TAG_DATETIME`.
    - Its page says the class "has known issues on some versions of Android" and recommends the AndroidX library.
    - The app's minSdk is 33.
- **Memory:** a `ByteArray` lives in the Java heap.
  - The owner's Samsung A32 (Android 13) takes 64 MP photos, which are several megabytes each.
  - Five originals held until Save, then decoded, come near a mid-range phone's heap limit.
- **Process death:** the camera app covers DadSaga, and Android may end DadSaga's process while it is open, more likely
  on a 4 GB phone. Home's view model keeps no saved state (ADR-0098), so an open sheet and its draft would be gone on
  return.

## Decision

### 1. Three pull requests (the owner's choice)
Built bottom-up. Each is shippable on its own and reviewed on its own. The architect proposed five (the journal's and
the firsts' model and screens apart); the owner chose three, the model and its screens together:

| PR | What | Size | Privacy |
|---|---|---|---|
| **2.6d-i**, photos in | Application, Data and App below the screens: the picked photo and the camera shot made draft copies, the taken time read, `CameraShotProvider`, the leftovers swept at start; this ADR (§6–§8) | ~1,500 | Allow-list line for the provider; `data-safety.md` v11; both privacy pages (the picker, the camera app, the cache folders, the taken time) |
| **2.6d-ii**, the journal | `PhotoDrafts`, `JournalDraft`, the last journal, `LocalizedText.DayMonth`, the question's state, quest and boss recording their draft; the folded "Note or photos (optional)" section, the note, the photos field with the picker and camera launchers, the last journal, the viewer, the question on every way out (§9, §10, §12) | ~3,500 | `data-safety.md` v12 and both pages: notes and photos are kept on quests and bosses |
| **2.6d-iii**, the firsts | `MomentCapture`'s two steps, `EntryDateDraft`, capture, edit, save, delete, the in-sheet Undo, the first's celebration, the moments section's cover and count; step 1, step 2 (a first's page), the "+" and the empty prompt, the cards' cover, count and viewer (§11) | ~3,200 | `data-safety.md` v13 and both pages: firsts with their date, note and photos; a first's date read from picked photos |

### 2. Photos in: the system picker
- **The library:**
  - The contract is `PickMultipleVisualMedia(5)`, launched with `PickVisualMediaRequest(ImageOnly, maxItems = room,
    isOrderedSelection = true)`, so photos keep the order he tapped them in (ADR-0042 §3).
  - With one place left, it is `PickVisualMedia`, since the multiple contract refuses one.
  - At five, the buttons go and the "Up to 5 photos" line shows.
  - Each launcher is `rememberLauncherForActivityResult` in the screen, which hands the view model each `Uri` as a
    `PickedFile`.
- **No permission, no `<queries>` and no Google service:** the picker is the system's on minSdk 33. The GMS backport's
  manifest service isn't added, and the allow-list check would refuse it.
- **Each pick is read at once (§4),** so nothing reads a picked Uri after its grant could end. No
  `takePersistableUriPermission`.

### 3. Photos in: the phone's camera app, through `CameraShotProvider`
- **No `CAMERA` permission and no camera library.** "Take a photo" opens the phone's own camera app through
  `TakePicture`, for one photo at a time (ADR-0042 §3).
- **Where the shot is written:**
  - `cacheDir/CameraShots/<UUID>.jpg`, given to the camera app as
    `content://app.dadsaga.camerashots/camera_shots/<UUID>.jpg`.
  - The Uri comes from `CameraShotProvider`, a `FileProvider` subclass that maps only `CameraShots/` and is not
    exported. The camera app gets read and write access through the intent's grant, while its activity runs.
  - The cache is out of cloud backup and device transfer.
- **The shot's lifetime:**
  - Made by `newCameraShot()` before the camera opens.
  - Read and deleted by `cameraShot(shot)` when the camera returns `true`, or deleted by `discard(shot)` on `false`.
  - Anything left, a shot cut off by the app's end, is deleted at the next start.
  - The camera never dates a first (ADR-0101 §1).
- **Which phones:** "Take a photo" shows only when `PackageManager.hasSystemFeature(FEATURE_CAMERA_ANY)`, which needs no
  `<queries>`. An `ActivityNotFoundException` on launch is caught and changes nothing. Since Android 11 only a
  preinstalled camera app answers `IMAGE_CAPTURE`.

### 4. A draft copy as each photo arrives, not the original (ADR-0042 §3 on Android)
- **Each pick, in order and one at a time:**
  - It is copied once, streamed, into `cacheDir/PickedPhotos/<UUID>`, refused past 128 MiB.
  - Its taken time is read from that copy when asked (§5).
  - It is decoded upright at most 2048 px by the codec and written as a JPEG at quality 95 with no metadata.
  - The cached copy is deleted before the call returns, however it ends.
- **The draft holds only that copy,** about 1–2.5 MB, and only one 2048 px bitmap is decoded at a time. Save gives the
  copies to the existing use cases as `JournalInput.photos` and `EntryPhoto.Added`. The store decodes them again and
  writes its quality 82 (ADR-0089), so 82 is the one loss that counts. No Application signature changes.
- **What it costs:** iOS's "picked photos stay as they came until Save" becomes "as the store will keep them, at a
  higher quality". Previews decode the draft copy at the size shown, off the main thread.
- **Unreadable:** a pick that can't be opened (a cloud item, a revoked grant), is over the limit, or isn't an image the
  phone decodes is counted as not read, as iOS's `finishLoading` counts it. The field says how many (§13).

### 5. A first's date from its photos: the platform's `ExifInterface` (ADR-0101 on Android)
- **The reader:** `ExifTakenTimeReader` opens `android.media.ExifInterface(File)` on the cached copy, a seekable file,
  which HEIF needs. It takes the first of `TAG_DATETIME_ORIGINAL` and `TAG_DATETIME` that parses, as Swift's
  `ImageIOPhotoTakenTimeReader` does. A damaged file reads as no time. It is never decoded for this.
- **The parse:** `PhotoTakenTimeText.parse`, a port of Swift's `components`: `yyyy:MM:dd HH:mm:ss` exactly, with the
  same trimming and the same refusals (zeros, blanks, other forms).
- **The rule,** ADR-0101 §4, is `DefaultLoadPhotosUseCase.takenDate(time, zone)`:
  - Swift's range checks: year ≥ 1, month 1–12, day 1–31, hour 0–23, minute 0–59, second 0–60.
  - `LocalDateTime.of` with `plusSeconds(second)`; an impossible day throws and gives no date.
  - `ZonedDateTime.ofLocal(local, zone, null)`: a gap moves forward and an overlap takes the earlier offset.
  - Then the same-day check: a time a clock change moved off its day gives no date.
  - The zone is read on every call (`ZoneId.systemDefault()` injected).
  - ADR-0101 §1–§3 and §5–§6 (which photos, the earliest in range, never clamped, the caption, Save waiting) are
    Presentation's, in `EntryDateDraft` (2.6d-iii).
- **Only when asked:** the time is read only for library picks into a first's page that may still be dated (ADR-0101
  §1). Quest and boss sheets, camera shots and a first already dated read nothing.
- **Why the platform's:** no new library, as ADR-0089 keeps the photos to Android's own image classes. On minSdk 33
  the platform reads HEIF. The "known issues" note is about older versions. §7's HEIC fixture gates it on the emulator,
  and on the A32 when it's at hand. If the gate fails, the reader becomes `androidx.exifinterface`, a library, with its
  privacy change in that PR.

### 6. Where the code goes in 2.6d-i
**`:application`** (pure JVM):
- `Ports.kt` gains:
  ```kotlin
  /** One shot the phone's camera app writes: [uri] is our provider's Uri as text, parsed only where the camera opens. */
  data class CameraShot(val id: UUID, val uri: String)

  /** A photo's taken time as written in it, unchecked (ADR-0101 §4). */
  data class PhotoTakenTime(val year: Int, val month: Int, val day: Int, val hour: Int, val minute: Int, val second: Int)

  /** A photo brought into an entry as its draft copy (ADR-0103 §4), with its taken time when asked. */
  class IncomingPhoto(val data: ByteArray, val takenTime: PhotoTakenTime?)

  /** Photos the dad picks or takes, read into draft copies (ADR-0103 §2–§4). */
  interface IncomingPhotoFiles {
      /** `null`: it can't be read, is over 128 MiB, or isn't an image the phone decodes. Its cached copy never stays. */
      suspend fun picked(photo: PickedFile, readsTakenTime: Boolean): IncomingPhoto?
      suspend fun newCameraShot(): CameraShot
      /** The shot as a draft copy, never with a time; its file deleted either way. `null`: nothing usable written. */
      suspend fun cameraShot(shot: CameraShot): ByteArray?
      suspend fun discard(shot: CameraShot)
      /** Both folders emptied, at start. Never throws. */
      suspend fun discardLeftovers()
  }
  ```
- `LoadPhotosUseCase.kt`: a plain interface with several members (ADR-0091 §1), `picked(photo, readsTakenDate):
  LoadedPhoto?`, `newCameraShot()`, `cameraShot(shot)` and `discard(shot)`. It also holds `class LoadedPhoto(val data:
  ByteArray, val takenDate: Instant?)` and `DefaultLoadPhotosUseCase(files, timeZone: () -> ZoneId =
  ZoneId::systemDefault)`, with `companion fun takenDate(time: PhotoTakenTime, zone: ZoneId): Instant?` (§5). No
  `GetPhotoTakenDateUseCase` or `PhotoTakenTimeReader` port: on Android the time is read while the photo loads, inside
  Data, so the use case keeps only the rule.

**`:data`:**
- `data/files/PickedFileOpener.kt`: `PickedFileOpener` and `ContentResolverOpener`, moved from `data/sagacopy`.
  `ZipSagaCopyFiles` imports them from there.
- `data/incoming/CachedIncomingPhotoFiles.kt`, the `IncomingPhotoFiles`:
  - `internal constructor(picked: Path, cameraShots: Path, opener, codec: PhotoCodec, times: TakenTimeReader,
    uriFor: (File) -> String)`, and `companion fun inCache(cacheDir: File, resolver: ContentResolver, uriFor)`.
  - Public `const val CAMERA_SHOTS_FOLDER = "CameraShots"`; `PickedPhotos`; `MAX_PICKED_BYTES` = 128 MiB;
    `DRAFT_JPEG_QUALITY` = 95; the store's 2048.
  - All on `Dispatchers.IO`. The copy loop checks `ensureActive()` between 64 KiB chunks. `IOException` and
    `SecurityException` from the opener read as `null`. Deletion is quiet, in `finally`.
- `data/incoming/TakenTimeReader.kt`: `internal fun interface TakenTimeReader { fun takenTime(file: Path): PhotoTakenTime? }`.
- `data/incoming/ExifTakenTimeReader.kt`: the platform reader (§5). It catches `IOException`, and as one
  `RuntimeException` (detekt's rule suppressed, with the reason) what a damaged file raises.
- `data/incoming/PhotoTakenTimeText.kt`: the pure parse (§5).
- `PhotoCodec.jpeg(data | file, maxPixelSize, quality: Int)`. `AndroidPhotoCodec`'s `JPEG_QUALITY` leaves it, and
  `FilePhotoStore` passes `STORED_JPEG_QUALITY = 82` (ADR-0084 §4).

**`:app`:**
- `CameraShotProvider.kt`: `class CameraShotProvider : FileProvider(R.xml.camera_shots)`.
- `res/xml/camera_shots.xml`: `<paths><cache-path name="camera_shots" path="CameraShots/" /></paths>`.
- `AndroidManifest.xml`, inside `<application>`:
  ```xml
  <!-- The phone's camera app writes the one photo the dad takes here, granted per shot (ADR-0103 §3). -->
  <provider
      android:name=".CameraShotProvider"
      android:authorities="${applicationId}.camerashots"
      android:exported="false"
      android:grantUriPermissions="true">
      <meta-data
          android:name="android.support.FILE_PROVIDER_PATHS"
          android:resource="@xml/camera_shots" />
  </provider>
  ```
  The meta-data stays beside the constructor's resource, as the class overview shows both.
- `manifest-allowlist.txt`, under "The app":
  `provider app.dadsaga.CameraShotProvider exported=false        # the phone's camera app writes the photo the dad takes into the app's cache, granted per shot (ADR-0103)`
- `libs.versions.toml` gains `androidxCore = "1.19.0"` and `androidx-core`, which `:app` names, since it now calls
  `FileProvider` itself. The version is the one Compose already brings, so `releaseRuntimeClasspath` doesn't change; the
  PR checks it with `:app:dependencies`.
- `AppContainer`:
  - `incomingPhotos by lazy { CachedIncomingPhotoFiles.inCache(cacheDir, contentResolver) { file ->
    FileProvider.getUriForFile(context, "${context.packageName}.camerashots", file).toString() } }`.
  - `val loadPhotos: LoadPhotosUseCase` "for home's sheets in 2.6d-ii".
  - `startOnce()` gains `logged(…) { incomingPhotos.discardLeftovers() }` beside the copies' discard.

### 7. Tests in 2.6d-i
- **`:application`, JVM:** `LoadPhotosUseCaseTests`, on a `FakeIncomingPhotoFiles`:
  - Ported from Swift's `GetPhotoTakenDateUseCaseTests`: `wallClockInTheDevicesZone` (Athens, Auckland),
    `impossibleDays` (30 February, month 13, hour 24), `noTime`, and `skippedTimeStaysOnItsDay` (Athens 2026-03-29
    03:30 on the 29th; Pacific/Apia 2011-12-30 12:00 gives none).
  - Android's own: second 60 rolls into the next minute, and at 23:59:60 gives none; `readsTakenDate` false asks the
    files for no time; the zone is read on each call; a camera shot passes through.
- **`:data`, JVM:**
  - `PhotoTakenTimeTextTests`: Swift's `parsesOnlyTheExactForm` and `noTime` cases (zeros, blank).
  - `CachedIncomingPhotoFilesTests`, on a temporary folder with a fake opener, codec and reader:
    - a pick reaches the codec at (2048, 95), with its time only when asked, and no file stays;
    - a stream past 128 MiB (generated, never held) gives `null` and leaves no file;
    - an opener's `FileNotFoundException` or `SecurityException`, and a codec's refusal, give `null`;
    - a cancelled copy leaves no file;
    - `newCameraShot` makes the folder, gives a new id and passes `CameraShots/<id>.jpg` to `uriFor`;
    - `cameraShot` decodes and deletes; a missing or empty file gives `null`;
    - `discard` deletes the shot;
    - `discardLeftovers` empties both folders, and doesn't throw when they're missing.
  - `FilePhotoStoreTests`: its fake codec sees quality 82.
- **`:data`, instrumented, by hand on `spike36`** (`:data:connectedDebugAndroidTest`, required since the codec
  changes):
  - `ExifTakenTimeReaderTests`:
    - a JPEG made in the test (`Bitmap.compress`, then `ExifInterface.setAttribute` and `saveAttributes`) with
      `DateTimeOriginal` and an `OffsetTimeOriginal` of +09:00 reads the wall clock, the offset ignored;
    - only `DateTime` reads it; both read the original;
    - a zero original beside a good `DateTime` reads `DateTime`;
    - none, and a file that isn't an image, read nothing;
    - the HEIC fixture reads its time.
  - The fixture is `androidTest/assets/taken-2026-11-29.heic`: 64 × 64, `DateTimeOriginal 2026:11:29 18:04:05`, made
    once with ImageIO on the Mac. How it was made is in the test's KDoc.
  - `AndroidPhotoCodecTests` gains: quality 95 is larger than 82 for the same picture, and the HEIC fixture decodes to
    a JPEG.
  - `CachedIncomingPhotoFilesDeviceTests`, through the real `ContentResolverOpener` on a `file://` Uri:
    - a 4000 × 3000 JPEG with orientation 6, GPS and a `DateTimeOriginal` becomes an upright 1536 × 2048 JPEG;
    - `ExifInterface` finds no GPS and no time in that result;
    - the HEIC fixture gives a JPEG and its time.
- **`:app`, instrumented** (`:app:connectedDebugAndroidTest`): `CameraShotProviderDeviceTests`, through the
  container's own `incomingPhotos`:
  - the shot's authority is `app.dadsaga.camerashots`;
  - a JPEG written through `contentResolver.openOutputStream(uri, "rwt")`, as the camera app writes through its grant,
    comes back from `cameraShot` as a JPEG, and its file is gone;
  - `getUriForFile` on a file in `PickedPhotos/` throws `IllegalArgumentException`: the provider maps only
    `CameraShots/`.
- **`checkMergedManifest`** passes with the new line and fails without it. The PR description gives every suite's
  result. If the A32 is at hand, the `:data` suite runs on it too, for Samsung's HEIF.

### 8. Privacy in 2.6d-i (ADR-0051, ADR-0083 §7)
- **What is new:**
  - a component, `CameraShotProvider` (allow-list line, §6);
  - two cache folders that hold a file for moments: `cache/PickedPhotos/<id>` and `cache/CameraShots/<id>.jpg`;
  - a picked photo's taken time, read for a first's date and kept only as that date;
  - the platform's `ExifInterface`.
- **No new permission, library or `<queries>`;** `androidx.core` is already listed. No screen uses any of it yet, as
  2.2b and 2.3b shipped their code first.
- **`docs/play/data-safety.md` version 11:**
  - *Stored:* the two folders: what each holds, for how long (a pick until its copy is made, a shot until it is read
    or discarded), emptied at each start, out of cloud backup and transfer.
  - *Permissions:* none; no `CAMERA`, since the phone's camera app takes the photo.
  - *Components:* `CameraShotProvider`, not exported, granting the camera app read and write access to one file per shot.
  - *Libraries:* "The photos use only Android's own image classes (`ImageDecoder`, `BitmapFactory`, `Bitmap`, and
    `ExifInterface` for when a photo was taken)".
  - *Log:* the 2.6d-i row: the allow-list's one line, both pages changed.
- **Both privacy pages,** in the Android section's paragraph on today's build, after the sentence on the copies the
  app makes of photos: the code for adding photos exists and no screen uses it; a pick from the photo picker (no
  permission, only the photos chosen) is copied for a moment into the private cache, made the app's own copy and
  deleted; for a first, its taken date and time are read to suggest the first's date, which he can change, nothing
  else in it is used and nothing more than the saved date is kept; a photo taken is taken by the phone's own camera
  app, written into the private cache, made the app's copy and deleted; no camera permission; what is left there is
  deleted at each start. The Greek page says the same in the Greek page's own words. "Notes and photos on entries are still to come" stays
  until 2.6d-ii.

### 9. The journal on the quest and boss sheets (2.6d-ii; outline)
- **Model, in `:presentation`, pure, JVM-tested:**
  - **`PhotoDrafts`,** a port of iOS's with its tests: limit 5, `loadingCount`, room, `startLoading` and
    `finishLoading` (giving the unread count), `makeCover`, `remove`, `entryPhotos()` and `pickedPhotos()`.
  - **`PhotoDraft(key, source, takenAt)`,** where `source` is `PhotoSource.Stored(id)` or `Picked(data)`.
  - **`JournalDraft`:** the note, `photos`, `unreadCount`, `camera: CameraRequest?` (the shot and whether it has been
    launched, so a recreation doesn't open the camera again) and `hasUnsavedChanges`. Its pure transitions are reused
    by the timeline's note sheet in 2.7.
- **`HomeSheet(card, error, journal, isAskingToDiscard)`:**
  - Loads run in the view model's scope, one batch at a time and in pick order. A close or discard cancels them, and
    the cached copies go (§4).
  - `completeSelectedQuest` and `defeatSelectedBoss` pass `JournalInput(note, pickedPhotos)` and do nothing while
    photos load, as iOS's `.disabled(isCompleting || photos.isLoading)`.
- **Actions:**
  - `HomeActions` gains `noteChanged`, `photosPicked(files)`, `takePhoto()`, `cameraLaunched()`, `cameraClosed(saved)`,
    `makeCover(key)`, `removePhoto(key)`, `discardChanges()` and `keepEditing()`.
  - The screen reads stored photos through a `PhotoLoader`, which is `GetPhotoUseCase`.
  - `HomeUseCases` gains `loadPhotos` and `getPhoto`.
- **The last journal:**
  - `QuestDetail.lastJournal` and `BossDetail.lastJournal` hold `LastJournal(day, note, photoIDs)`, made by
    `HomeSheetMaker` from `progress.lastJournal(kind, childID)`.
  - The day is `LocalizedText.DayMonth`: `android.icu.text.DateFormat.getInstanceForSkeleton(ABBR_MONTH_DAY, locale)`,
    the day and abbreviated month with no year, as iOS's `Strings.day`. It is resolved in the language shown, and the
    resolver's change runs `:app:connectedDebugAndroidTest`.
  - It reads "Last time (3 Nov) you wrote:" with a note, and "Last time (3 Nov)" without, with "Show photos" when it
    has some.
  - `remakeOpenSheet` makes it again after an Undo (ADR-0100 §14).
- **Screens:**
  - `JournalSection`: the folded "Note or photos (optional)", in the slot between the reading and the actions
    (ADR-0099 §9).
  - `JournalNoteField`: a screen-owned `rememberTextFieldState`, reported through `snapshotFlow`, as `ChildEditorCard`
    does.
  - `JournalPhotosField`:
    - the cover whole, then square thumbnails with the cover first and marked, then "+";
    - each thumbnail's tap opens the viewer, and its menu and its TalkBack custom actions offer "Make cover" and
      "Remove";
    - the two launchers (§2, §3), the limit line, and the unread line.
  - `LastJournalView`.
  - Previews decode off the main thread at the size drawn.
  - The camera launch is keyed so a recreated screen never launches it twice.

### 10. The unsaved-changes question (ADR-0050 on Android; 2.6d-ii)
- **Every way out asks while something would be lost:** Close, Back, the scrim and a swipe.
  - `dismissSheet()` sets `isAskingToDiscard` in place of closing.
  - The host's `confirmValueChange` refuses Hidden, so the sheet springs back, and the question shows.
  - iOS can only refuse a swipe; Android has no reason to treat the swipe differently from Back.
  - While saving, nothing closes and nothing asks (ADR-0099 §5).
- **The question is a Material `AlertDialog`:** "Discard the changes you just made?", with Discard and Keep editing
  («Συνέχισε την επεξεργασία», ADR-0050 §3). Save is added only on a first's page, where saving doesn't record
  (ADR-0050 §2), and it waits while photos load. On a quest or boss, only the sheet's own button records (ADR-0006).
- **`UnsavedWork` waits for 3.2,** where links come: the sheet is modal, and nothing outside it can hide it before
  then. Start over ending every hold comes with it in 2.9b.

### 11. Firsts in two steps and their pages (2.6d-iii; outline)
- **`SheetCard.MomentCapture(childID, step)`:**
  - The id is fixed, so step 1 → 2 is one sheet, as ADR-0099 §9 planned.
  - `MomentStep.Choice` holds the firsts not yet captured for the child and the date row's draft.
  - `MomentStep.Details` holds the event, its first, `EntryDateDraft`, whether it is new, and the in-sheet Undo.
- **`EntryDateDraft`:** a port of iOS's, with its tests: the opened date, the range, `photosMayDate`, `setByHand`, and
  the earliest `takenAt` within the range, never clamped (ADR-0101 §1–§3).
- **View model:**
  - `startCapture()`, from the "+" and the empty prompt's tap.
  - `captureMoment(firstID, date, dateSetByHand)`: `CaptureMomentUseCase`, then step 2 with the Undo offered in the
    sheet, timed as home's (6 s, 15 s with TalkBack, never under the accessibility timeout).
  - `editMoment(eventID)`: a card's tap, straight to step 2 with Delete.
  - `setMomentDate`, and `saveMomentDetails()` through `UpdateMomentUseCase`.
  - `undoMoment()` (`UndoRecordUseCase`): deletes it and closes, with no celebration.
  - `deleteMoment()` after its confirmation (`DeleteEventUseCase`): ends home's Undo offer (ADR-0100 §14).
- **The first's celebration:** set at capture, played once the sheet has closed however it closed, never after an
  Undo. It lasts 3.2 s (`MOMENT_CELEBRATION_TIME`), with the first's name and `star` in the legendary tint, the
  legendary burst, and `SUCCESS` → `Confirm` (ADR-0100 §7).
- **Home's moments:**
  - `MomentCard` gains `cover: String?` and `photoCount`; the cover is drawn through `GetPhotoUseCase`.
  - "Show photos" is a TalkBack action as well as the thumbnail's tap.
  - `Moments` gains whether a first can still be captured.
  - The "+" and the empty prompt become buttons.
- **`HomeUseCases`** gains `captureMoment`, `updateMoment` and `deleteEvent`.
- **Screens:**
  - Step 1: "When did it happen?", the grid, "Next, if you like: photos or a few words.", ✓.
  - Step 2: "Saved! Want to keep something more?", its line, the photos field reading times for library picks while
    `photosMayDate`, the note, and the date row with "Date from your photo" and its polite announcement.
  - Step 2's buttons are Save and Not now; "Not now" hides while something is unsaved. An edited first has Save and
    Delete.
  - `UndoBar` in the sheet.
  - Nothing asks later, and no XP shows on step 2 (ADR-0055).

### 12. The photo viewer (2.6d-ii)
- **`PhotoViewer`, a full-screen `Dialog`** on black, with no view model (ADR-0042 §4):
  - a `HorizontalPager` at the photo tapped, with "2 / 5" at the top and Close always shown;
  - pinch and double-tap zoom up to 4×; a swipe down closes it, only when not zoomed;
  - photos load through `GetPhotoUseCase` at 2048 px, or from the draft's bytes, only the shown page and its
    neighbours.
- **What it keeps:** which photos and the page, in `rememberSaveable`, so it survives a rotation. The bytes are loaded
  again.
- **TalkBack:** each page is an image, "Photo 2 of 5, «entry»". The pager turns with TalkBack's scroll actions, and
  Back and Close close it. "This photo can't be shown" appears in place of a photo that won't load.
- **Opened from:** a draft thumbnail or cover, the last journal's "Show photos", and a moment card's thumbnail or
  action.

### 13. Strings
- **2.6d-i: no new string.** 2.6d-ii and -iii use names `names.json` already has: `add_photos`,
  `take_a_photo`, `cover`, `make_cover`, `remove`, `photo_limit`, `that_photo_couldnt_be_kept`, `photo_of`,
  `photos_count`, `show_photos`, `this_photo_cant_be_shown`, `close`, `note_or_photos_optional`, `what_to_remember`,
  `what_happened_optional`, `hide_keyboard`, `discard_changes_question`, `discard`, `keep_editing`, `save`,
  `last_time`, `last_time_you_wrote`, `capture_a_moment`, `when_did_it_happen`, `next_photos_or_words`,
  `saved_keep_more`, `photos_or_a_few_words`, `not_now`, `delete_moment`, `delete`, `cancel`,
  `delete_from_timeline_question`, the three `delete_entry_…_warning`s, `title_kept_note`, `badge_removed_warning`,
  `delete_failed`, `date_from_your_photo`, `date_from_your_photo_on`, `legendary_moment`, `saved`, `undo`,
  `undo_failed`.
- **One Android string in 2.6d-ii:** iOS's "%lld photos couldn't be opened. If they're in iCloud, try again in a
  moment." names iCloud, so it isn't generated (ADR-0085). Android says it in `android/strings/Android.xcstrings` as
  `photos_couldnt_be_opened`, a plural. The owner chose the wording without the cloud:

  | | en | el |
  |---|---|---|
  | one | %lld photo couldn't be opened. Try again. | %lld φωτογραφία δεν άνοιξε. Δοκίμασε ξανά. |
  | other | %lld photos couldn't be opened. Try again. | %lld φωτογραφίες δεν άνοιξαν. Δοκίμασε ξανά. |

## Risks
- **Coroutines:**
  - Loads run in the view model's scope and are cancelled with their sheet.
  - The copy loop checks for cancellation, and its `finally` deletes without suspending.
  - A record or a save that has started finishes in its use case's `NonCancellable` (ADR-0087).
  - Two batches never run at once for one sheet: the second waits for the first, so pick order is kept.
- **Android ends the app while the camera is open** (likely on the A32):
  - The sheet and its unsaved note and photos are gone on return. A first is already saved at step 1, so the loss is
    its page's draft, or a quest's or boss's note not yet recorded.
  - The shot is deleted at the next start.
  - Keeping the draft would need saved state for photos, which a `Bundle` can't carry. It is left out unless the owner
    asks.
  - To try: `adb shell am kill app.dadsaga` while the camera shows.
- **Memory:** five draft copies (≤ ~12 MB) and one 2048 px decode at a time (16 MB). Five of the A32's own 64 MP shots
  are measured on it in 2.6d-ii, with `dumpsys meminfo`.
- **HEIF:** the platform's reader and decoder on API 33 are gated by the fixture (§7). The A32 is Samsung's build. If it
  fails, §5's fallback applies.
- **The picker's order:** `isOrderedSelection` is a request; an older picker may return its own order. The cover stays
  the dad's to choose.
- **A camera app that returns OK without writing:** the empty file gives `null`, and "That photo couldn't be kept"
  shows.
- **The experimental sheet API:** a veto that springs the sheet back and then asks relies on `confirmValueChange`'s
  behaviour in Material 3 1.5.0. Device tests cover Back, the scrim and Close; the swipe is checked by hand.
- **ADR-0006:**
  - Nothing asks for a photo or a note, and nothing counts firsts without them.
  - No XP shows on a first's page; the celebration names the first, not points.
  - The question never records.

## Rejected
- **AndroidX `exifinterface`:** a library for what the platform reads on minSdk 33. It stays the fallback (§5).
- **MediaStore's `DATE_TAKEN` from the picked Uri:**
  - It is an instant the media scanner made from the offset, or from the zone it scanned in, not ADR-0101 §4's wall
    clock.
  - It is missing for some cloud items.
  - It means a query on another app's provider.
- **Keeping originals until Save,** as iOS does: the heap (Context). Changing `JournalInput` to carry files instead
  would change Application's ported signatures for one platform's memory.
- **Reading a pick straight from its stream:** HEIF's reader needs to seek, and a cloud item would be fetched twice. The
  cached copy lives for one call.
- **The `CAMERA` permission, CameraX or an in-app camera:** a dangerous permission, a library and a screen, for what the
  phone's camera app already does.
- **`FileProvider` named directly in the manifest:** its docs call that unreliable.
- **Camera shots in `files/`:** a shot that never arrives would sit beside the saga's photos. The cache is the right
  place for a file that lives for minutes.
- **`takePersistableUriPermission`:** each pick is read at once.
- **The GMS photo-picker backport:** not needed on minSdk 33, and a Google service the build refuses.
- **`SavedStateHandle` for the draft:** photos don't fit a `Bundle` (Risks).

## Deferred
- **`UnsavedWork` and a link waiting:** 3.2. Start over ending every hold: 2.9b.
- **The timeline's note sheet** reuses `JournalDraft`, the photos field and the viewer in 2.7.
- **A thumbnail cache,** if the A32's scrolling asks for one.

## Verification status
Sources read on 2026-12-03:
- `ActivityResultContracts.kt` (androidx-main): `PickMultipleVisualMedia`'s `require(maxItems > 1)`, `min(maxItems,
  input.maxItems)` and `MediaStore.getPickImagesMaxLimit()`; `TakePicture`'s `ACTION_IMAGE_CAPTURE` with
  `EXTRA_OUTPUT` and both grant flags, `RESULT_OK` → `true`.
- `PickVisualMediaRequest`: `maxItems` and `isOrderedSelection`, from activity 1.10.0.
- The photo picker guide: no permission; access until the phone restarts or the app stops.
- `MediaStore.ACTION_IMAGE_CAPTURE`: the `SecurityException` for a declared, ungranted `CAMERA`.
- `FileProvider` (androidx.core):
  - the subclass advice and the protected `FileProvider(@XmlRes int)`, from 1.8.0;
  - `<cache-path>`; the meta-data;
  - `getUriForFile`'s `IllegalArgumentException`; the grant's lifetime; `openFile`'s modes.
- `android.media.ExifInterface`: its constructors, formats and tags, and the note recommending the AndroidX library.
  AndroidX's: HEIC from API 28.
- `android.icu.text.DateFormat`: `getInstanceForSkeleton(skeleton, locale)` and `ABBR_MONTH_DAY` ("MMMd"), API 24.

**2.6d-i, as built:**
- `./gradlew check` green; `releaseRuntimeClasspath` the same as 2.6c-ii's (`androidx.core` 1.19.0, now named by
  `:app`).
- Changed from §6 by the review:
  - `newCameraShot()` gives `null` when the cache can't hold a shot (an `IOException`, or a provider that maps no
    such file), so the screen never crashes on a full cache.
  - `cameraShot` and `discard` delete under `NonCancellable`: a cancel, even before the read starts, never leaves the
    camera's full-size original (with its place) in the cache.
  - The opener's failures read as `null` for any `RuntimeException`, not only `SecurityException`, as
    `PickedFileOpener` allows; a cancel is rethrown. `AndroidPhotoCodec` reads a decoder's `RuntimeException` as no
    image too, since it now meets arbitrary picks.
  - `CameraShotProvider.authority(packageName)` names the authority once; the constructor takes `maxPickedBytes`, so
    the limit is tested with a small one.
  - `PhotoTakenTimeText` trims Swift's `.whitespaces` (the space separators and the tab), not line breaks.
- The date rule has no contract golden: it depends on the zone data of each platform's runtime, not on DadSaga's
  rules. Android pins it with Swift's cases and its own: a gap's 04:30, a repeated hour's earlier offset, a leap
  second rolling over and at midnight giving none.
- The instrumented suites: see the pull request.

**2.6d-ii, as built:**
- Sources read on 2026-12-04, from the sources jars of the versions the build uses:
  - Material 3 1.5.0's `ModalBottomSheet` and `SheetState`: every way the dad closes the sheet asks
    `confirmValueChange(Hidden)` first. The scrim and the drag handle's dismiss action ask it before hiding, a swipe
    settles through the `AnchoredDraggableState` that holds it, and Back (the predictive handler and the dialog's)
    goes through `hide()`, which asks it too. So the "restore after Back" effect the plan kept in reserve isn't
    needed and isn't there.
  - Foundation 1.13's `Modifier.transformable(state, canPan, lockRotationOnZoomPan, enabled)`. With
    `canPan = { zoomed }`, one finger at 1x never passes the transform's slop, so the pager turns the page; no
    hand-written gesture loop.
  - Activity 1.13's `PickVisualMediaRequest.Builder`: `setMediaType`, `setMaxItems` (2 or more, so the last place
    uses `PickVisualMedia`) and `setOrderedSelection`.
- D1 `JournalActions` (shared) is the journal's part of `HomeActions`, which adds `discardChanges` and `keepEditing`;
  a first's page (2.6d-iii) and the timeline's note sheet (2.7) reuse it.
- D2 `LastJournal(title, note, photoIDs)` carries the made title (`Strings.lastTime` or `lastTimeYouWrote` of
  `DayMonth`), as iOS's; `HomeSheetMaker.quest/boss` take the phone's `ZoneId`.
- D3 `LocalizedText.DayMonth(date)`: ICU's `ABBR_MONTH_DAY` on a GMT formatter over UTC midnight, so the calendar day
  never moves with the phone's zone.
- D4 `PhotoDrafts.finishLoading(reserved, readable, picked)` returns `PhotosArrived(drafts, unread)` and gives back
  only its own batch's places; batches take turns on a `Mutex` in a per-sheet `SupervisorJob` (`endSheetWork`), and
  an epoch keeps a late finish out of a newer sheet.
- D5 `PhotoSource.Picked` is a class equal by content; `PhotoDraft.key` ("picked-<uuid>") names a photo to the
  actions and the viewer.
- D6 `JournalDraft` holds `cameraFailed` and `CameraRequest(shot, isLaunched)`; a shot's place is kept when the
  camera comes back with `true`, not when it opens; a `newCameraShot()` of `null` reads "That photo couldn't be kept."
  Changed in review: `isPreparingShot` is in the draft too (it was a private flag of the view model), so the save
  and the screen see a shot being made on IO.
- D7 Adding photos is ignored while the camera is out; every edit (note, pick, camera, cover, remove) is ignored while
  the sheet saves. Changed while building: the camera's two reports (`cameraLaunched`, `cameraClosed`) still count
  while a save runs, as they say what the camera app did and an ignored one would lose the shot. The save waits for
  an open camera as it waits for photos loading. Changed in review: it waits for a shot being made too (a save that
  started then left the shot to open the camera over a saving sheet), and the button and the view model read one
  predicate, `JournalDraft.canRecord` (no photo loading, no shot being made, no camera out).
- D8 The sheet's `confirmValueChange` asks the view model (`dismissSheet()`) when it vetoes a close with unsaved
  work, which is also what makes the scrim ask. Only that guard stays (see the sources above); the device tests show
  Back, the scrim and Close asking with the sheet kept. Changed in review: with unsaved work
  `shouldDismissOnBackPress` is off and the sheet's own `BackHandler` asks, as Material 3 1.5.0 may leave a predictive
  Back gesture it vetoed with the sheet half scaled; on `spike36` an edge swipe asks with the sheet at full size.
- D9 One viewer per sheet; its `PhotoViewerRequest(keys, startIndex)` is kept over a rotation, never bytes. Changed
  in review: kept by `rememberForThisRun`, saved state tagged with the process's run, so a request restored after
  Android ended the app (its draft keys dead) is dropped. The note field is `remember { TextFieldState(note) }`, not
  saveable: the unsaved note is never in saved state, and the view model carries it over a rotation (Risks). The
  Material 3 `AlertDialog` has Discard (confirm) and Keep editing (dismiss); Back or a tap outside is Keep editing.
- D10 No TalkBack zoom action in the viewer (no string; §12 asks for page turns and Close only). The iOS fold panes of
  the cover (ADR-0043) aren't ported: the sheet is one column. Changed while building: the viewer's counter chip is
  hidden from TalkBack with `hideFromAccessibility()` (each page's label already says "Photo 2 of 5, …").
- D11 The note isn't offered to autofill (`withoutAutofillMenuItem` + `NotForAutofill`) and has a "Hide keyboard"
  button while focused (`keyboard_hide`). Changed in review: while focused, the whole field is brought above the keyboard each
  time the keyboard's inset moves (a `BringIntoViewRequester`), not only the cursor's line.
- D12 The section starts open when the draft isn't empty (`rememberForThisRun`, so a rotation or the camera's return
  keeps it as it was, and after Android ended the app it starts again from the draft); all of it is disabled while
  the sheet saves.
- D13 `HomeViewModel.photoLoader` (= `getPhoto`), `HomeScreen(…, photos: PhotoLoader, …)`,
  `typealias PhotoLoader = GetPhotoUseCase`, `AppContainer.getPhoto`.
- D14 Ten Material Symbols Rounded drawables (weight 400, 24 px, from `google/material-design-icons`).
- Also changed in review: a decoder's `RuntimeException` in `decodePhoto` is a photo that can't be shown, as in
  `AndroidPhotoCodec`; the draft's squares are keyed by `PhotoDraft.key`; the viewer's page writes the photo's size
  in a `SideEffect`, not during composition; the viewer's counter and Close sit on an opaque grey with a light rim
  over a dark top scrim, so they and the status bar read on a light photo; the thumbnail's count badge is a capsule
  whose font stops growing at 1.3x, so it stays inside the square.
- Also changed while building: the last journal's thumbnail opens the viewer through a tap gesture, not a clickable,
  so it adds no TalkBack node of its own ("Show photos" is the row's action). The journal's device tests are their own
  suite, `HomeJournalDeviceTests`, beside `HomeSheetDeviceTests`.
- `./gradlew check` green (`:presentation`'s JVM tests 265, 63 of them new); on `spike36`,
  `:presentation:connectedDebugAndroidTest` 91 (22 new in `HomeJournalDeviceTests`) and
  `:app:connectedDebugAndroidTest` 15, with the `DayMonth` read-back. No library, permission, component or manifest
  line: the allow-list and `libs.versions.toml` are unchanged.
- By hand, still open: a swipe down with an unsaved note; a rotation with the picker open, with the camera open and
  with the viewer zoomed; `am kill` while the camera shows; on the A32 a real pick, a real shot, five 64 MP shots with
  `dumpsys meminfo`, and a HEIC pick; `ui-check-android` on both sheets.

**2.6d-iii, as built:**
- §11's two steps are ADR-0104 §8's, which replaces them: the grid lists only the firsts not yet captured, a tile
  pushes that first's page, and a recorded first opens at its own page from its card. The three names ADR-0104 §8
  takes out of `names.json` were already gone when this step began.
- D1 A day from the date row becomes an instant: that day at the opened instant's time of day
  (`ZonedDateTime.ofLocal`), limited to the range's end, so today on a recorded first never gives a future time
  `UpdateMomentUseCase` refuses. Only the row's choice is limited; a photo's date never is. iOS's picker keeps the
  time of the date it shows, so a day picked after a photo dated the page keeps the photo's time there and the opened
  time here; only the day is shown, so the two agree on everything the dad sees. The date dialog's years reach back to
  the shown day's when an old photo dated a first before birth earlier than 1900, since the dialog refuses a day
  outside its years.
- D2 `MomentCard` carries `photoIDs` (the viewer needs all of them) and `photoCount`, not §11's `cover: String?`;
  the cover is the first id.
- D3 The grid is a `LazyVerticalGrid` that is the sheet's body: a lazy grid can't sit in the quest and boss sheets'
  scrolling column.
- D4 `JournalDraft` has a saved baseline (`JournalDraft.saved(note, ids)`), so a recorded first's own note and
  photos aren't "unsaved"; `HomeSheet.isAskingToDiscard` became `discardAsk` (`CLOSE` or `BACK`, Back on a new
  page going to the grid), and `HomeSheet.hasUnsavedChanges` adds a page whose date (the instant, not only the day) differs from the one it opened at.
- D5 A first's celebration stays 3.2 s, a quest's or boss's 2.2 s: `MOMENT_CELEBRATION_TIME` beside
  `CELEBRATION_TIME`.
- D6 Taken dates aren't read once the dad set the day by hand (`EntryDateDraft.mayReadPhotos`); Swift reads them
  anyway and drops the result.
- `CaptureMomentRequest` takes the `JournalInput`, so a first is one write with its note and photos;
  `ProgressChange.moment` is gone (the recorder returns the event's id).
- `MomentPage` holds `earliestDay`, `latestDay` and the `zone` the days are shown in; the instants' range is
  `EntryDateDraft`'s.
- For detekt's class size, the view model's pure steps live outside it: `HomeMomentMaker` (the grid and pages),
  `HomeMomentSheets` (pick, edit, a day, what Save writes), `MarkWaits` (the skill marks held until a celebration
  ends) and `HomeSheetMaker.card/remade`. Quest, boss, capture, update and delete share one `saving` path; a photo
  read that fails for any reason is one `orNull`.
- `DateRow` takes `earliestDay`, `caption` and `enabled`; `BirthDayLimit` became `DayLimit(earliest, latest)`.
- Tests: `HomeMomentCaptureTests` (the 2.6d-iii part of Swift's `HomeMomentsTests`, whose 2.6a part is Kotlin's
  `HomeMomentsTests`), `HomeMomentCelebrationTests`, `HomeMomentPhotoDateTests`, `EntryDateDraftTests`,
  `HomeMomentMakerTests`, `MomentDeletionPromptTests`, `DayLimitTests`; `HomeMomentDeviceTests` on `spike36`. The
  undo sequences of `UndoSequencesTests` now count 10,381.
- By hand, still open: a real library pick whose EXIF day is in range (HEIC too), Back and swipe with unsaved work
  including the predictive Back from page to grid, `am kill` with the camera open on a page, a rotation with the date
  dialog open; `ui-check-android` on the grid, both pages, the caption and the card's cover.

To confirm: the HEIC gate (§7) on API 33, on the A32 (`spike36` is API 36); on the A32, a real camera shot and a real
pick (2.6d-ii).

## Consequences
- The dad adds photos from the library or the camera with no permission prompt. The app sees only what he picks and the
  one photo he takes.
- A first takes its date from its photos as on iOS, read by the platform with no library.
- Every sheet that holds his words or photos asks before losing them, however it is closed.
- A pick costs a moment longer to arrive than on iOS, since it is made a draft copy at once; memory stays bounded.
- 2.6d lands in three reviews. The privacy pages change three times, each with what that PR makes real.
