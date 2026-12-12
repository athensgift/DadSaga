# ADR-0089: Android's photo files and preferences: JPEGs in `filesDir/MomentPhotos` written whole by a rename, the platform's decoder behind a seam checked on the emulator, and Preferences DataStore whose damaged file reads as the defaults

**Status:** Accepted (2026-11-30; proposed 2026-11-30). The architect drafted it for Android PR 2.2b (`android-plan.md` §5, Phase 2:
"`FilePhotoStore`, DataStore, the sweep, `data-extraction-rules`"). The plan is `android-2.2b-plan.md`, in the owner's
planning notes, outside this repository.

It changes two accepted ADRs and one proposed:
- **ADR-0083 §4:** what freezes with the first Play production release gains the photo folder's name, the photo
  files' names, the preferences file's name and its two keys (§8).
- **ADR-0084 §9:** `android-tests` runs the JVM tests. The platform's image code, which the JVM can't run, is checked
  by instrumented tests on the emulator, run by hand before a pull request that changes it (§6). No Robolectric.
- **ADR-0085, Deferred:** the read-back of every string through Android's resources no longer waits for Robolectric
  in 2.2b. It comes with 2.5a, as an instrumented test in `:app` on §6's path.

It writes for Android what ADR-0016, ADR-0030 §3, ADR-0042 §1, ADR-0048 §6, ADR-0075 §1 and ADR-0087 §1 and §8
decide. Those stay as they are; iOS doesn't change.

## Context
- **What iOS does.**
  - `FilePhotoStore` keeps each photo as `<UUID>.jpg` in `MomentPhotos`. It decodes only a downscaled image, upright,
    at most 2048 px on its longest side, and writes a JPEG at quality 0.82 with `.atomic` and file protection until the
    first unlock (ADR-0016, ADR-0042 §1).
  - `thumbnail` returns the stored file as it is when it is no larger than asked, so nothing is a JPEG of a JPEG.
  - `storedPhotos` lists only regular `<UUID>.jpg` files, dated by their modification time. `delete` and `deleteAll`
    never throw, and an id is cut to its last path component.
  - The preferences live in `UserDefaults` under `preferences.appearance` (`system`, `light`, `dark`) and
    `preferences.haptics`. A value that is missing or unknown reads as the default, field by field (ADR-0030 §3).
- **What Android has.**
  - The ports and the use cases (ADR-0087): `PhotoStore` with `save`, `delete`, `deleteAll` and `storedPhotos`, and
    `PreferencesRepository`, whose two members never throw. §8 there says what start over and the sweep ask of the
    files.
  - ADR-0084 §4 puts the photos in `filesDir/MomentPhotos/<UUID>.jpg`, as JPEG at 82, with EXIF applied when decoded.
    Its "To check" lists `ImageDecoder`'s EXIF handling.
  - `data_extraction_rules.xml` excludes every domain from cloud backup, `file` included. ADR-0088 §8 runs the store's
    tests on the host JVM, without Robolectric.
- **What Google documents** (read 2026-11-30):
  - **`ImageDecoder`** (API 28) decodes JPEG, PNG, WebP, GIF and HEIF. Its byte-array `createSource` is API 31.
    `setTargetSize` "will sample or scale the output", and must be called in `onHeaderDecoded`. `ALLOCATOR_DEFAULT`
    "will typically result in a HARDWARE allocation"; `ALLOCATOR_SOFTWARE` is "useful … for accessing the pixels".
  - **EXIF orientation:** the reference doesn't mention it. CTS does: `ImageDecoderTest#testRespectOrientation`
    decodes the eight EXIF orientations and requires the same upright image from each. AOSP's change "Handle EXIF
    orientation in hwui/ImageDecoder" (2021) keeps that test.
  - **`BitmapFactory.Options.inJustDecodeBounds`:** "the decoder will return null (no bitmap), but the `out...`
    fields will still be set"; `outWidth` "will be set to -1 if there is an error".
  - **`Bitmap.compress`** "may take several seconds to complete, so it should only be called from a worker thread".
  - **Auto Backup:** the `file` domain is "directories returned by `getFilesDir()`". Files under
    `getNoBackupFilesDir()` and `getCacheDir()` are left out of every transfer, device-to-device included.
  - **DataStore 1.3.0** is stable since 21 October 2026. `PreferenceDataStoreFactory.create(…, produceFile: () ->
    File)`: "Never create more than one instance of DataStore for a given file"; the file "must have the extension
    preferences_pb". `ReplaceFileCorruptionHandler` "attempts to replace the on-disk data"; without a handler a
    `CorruptionException` is thrown. `data` and `edit` throw `IOException` when reading or writing fails.
  - **What `datastore-preferences-core` brings on Android:** `datastore-core`, `datastore-core-okio`,
    `datastore-preferences-proto` (with a shaded protobuf), Okio 3.17.0 and atomicfu 0.28.0. `datastore-core` brings
    `androidx.annotation` 1.9.1 and `androidx.tracing` 2.0.1.
  - **DataStore 1.3.0's `DataStore.Builder`** is recommended over `DataStoreFactory`. It takes a hand-built
    `Storage`. `PreferenceDataStoreFactory` isn't deprecated.
  - **AndroidX Test:** runner 1.7.0 and ext.junit 1.3.0 are stable; `AndroidJUnitRunner` runs JUnit 4.
- **What ADR-0006 asks of photos:** a photo the dad added is a memory. The app never loses one by its own act; a lost
  file can't come back.

## Decision

### 1. Where the photos live, and their names
- **`filesDir/MomentPhotos/<id>.jpg`** (ADR-0084 §4). `id` is `:domain`'s `uuidString`, uppercase, as `save` returns
  it.
- **`filesDir`, not `noBackupFilesDir`:** cloud backup leaves out the `file` domain. A device-to-device transfer moves
  the photos with the database, never the database without its photos.
- `filesDir` is credential-encrypted storage, readable after the first unlock: iOS's file protection, with nothing to
  set.
- **An id that isn't a UUID names no file** (`:domain`'s `uuidOrNull`): `delete` deletes nothing and `thumbnail`
  returns `null`. Every id the store gives is one, so nothing outside the folder can be named.

### 2. What `save` takes and writes
- **Any image the phone decodes,** through `ImageDecoder`: JPEG, PNG, WebP, GIF, HEIF and the rest the platform reads.
- **Decoded upright, at most 2048 px on its longest side** (`StoredPhoto.LONGEST_SIDE`, ADR-0016). The size is set
  while decoding, from the header's size, never larger than the image. The bitmap is a software one.
- **Written as JPEG at quality 82** (ADR-0084 §4). Nothing of the original's metadata is copied: no orientation, no
  location, no camera details. So every stored photo is a JPEG whose header gives its size, which ADR-0075 §1's
  "can be read" takes.
- **Data that isn't an image** throws `PhotoFileException(NotAnImage)` before the folder is made. Nothing is written.

### 3. Written whole
- The JPEG is written to `<id>.jpg.part` in the folder and forced to disk. It is then renamed to `<id>.jpg` with
  `ATOMIC_MOVE`, and the folder is forced too, so a power cut just after a save can't keep the entry's committed row
  and lose its photo (the very first save makes the folder, whose own entry in `filesDir` isn't forced). A folder that can't be forced fails nothing: the photo is already whole in place. A write that
  fails deletes its `.part`.
- **The sweep never sees a half-written photo:** it lists only `<UUID>.jpg`. A `.part` left by a process killed
  mid-write is kept, as ADR-0048 §6 keeps any other file. The next start over removes it with the folder.

### 4. Reading, listing and deleting
- **`thumbnail(id, maxPixelSize)`**, new on the port with Swift's signature, for `GetPhotoUseCase`. It returns:
  - the stored file as it is, when its header's longest side is at most `maxPixelSize` (ADR-0042 §1);
  - otherwise a JPEG decoded straight from the file at that size;
  - `null` for a missing file, one that can't be read, or a size below 1 px, which Android's decoder refuses by
    throwing.

  It never throws.
- **`storedPhotos`** reads the folder with `java.nio`:
  - no folder is no photos;
  - a folder that can't be listed throws;
  - it lists regular files only, not links, named `<36-character UUID of either case>.jpg`, the id as written;
  - `savedAt` is the modification time, read with the file's other attributes;
  - a file whose attributes can't be read is left out, as Swift leaves it out.
- **`delete`** removes `<id>.jpg` and never throws.
- **`deleteAll`** walks the folder without following links, deletes what it can, then the folder, and never throws
  (ADR-0087 §1).
- **Every file call runs in `withContext(Dispatchers.IO)`,** fixed, as the store's Room context is (ADR-0087 §2,
  ADR-0088 §3). There is no lock: each photo has a file of its own, and each deletion is whole.

### 5. The platform's image code behind a seam
- **`PhotoCodec`** (`internal`) is the only part of the photo store that needs Android's graphics. It has three
  members:
  - a JPEG made from data;
  - a JPEG made from a stored file;
  - a file's longest side, read from its header.
- **`AndroidPhotoCodec`** implements it with `ImageDecoder`, `BitmapFactory`'s bounds and `Bitmap.compress`. The size
  rule is a pure function, `PixelSize.fitting`.
- `FilePhotoStore`'s files, names, listing and deletions run on the JVM with a test codec (§6).

### 6. Tests: the JVM, and the emulator for the image code
- **`:data`'s JVM tests in `./gradlew check`,** as ADR-0088 §8 runs the store's. They cover:
  - the Swift suites `FilePhotoStoreTests`, `PreferencesRepositoryTests` and `OrphanPhotoSweepTests`' sweep over files,
    ported;
  - `PixelSize.fitting`.
- **`AndroidPhotoCodec` is checked by instrumented tests** in `:data/src/androidTest`, with AndroidX Test (JUnit 4, as
  its runner requires):
  - a photo whose EXIF turns it is stored upright, with its sides fitted and its location gone;
  - a large image is stored as a JPEG no larger than the limit;
  - data that isn't an image is refused;
  - a stored photo's header and its thumbnail;
  - the folder sits in the app's `filesDir`.
- **Run by hand** on the emulator, `./gradlew :data:connectedDebugAndroidTest`, before a pull request that changes the
  codec, `PixelSize` or the store's save path. CI has no emulator. `check` compiles them, so they never rot.
- **No Robolectric** (Rejected).

### 7. Preferences in Preferences DataStore
- **`androidx.datastore:datastore-preferences-core` 1.3.0 only:** no Android artifact, no `Context` and no
  SharedPreferences migration.
- **The file is `filesDir/datastore/preferences.preferences_pb`,** where DataStore's own helper would put it: in the
  `file` domain, out of cloud backup.
- **One DataStore per file, owned by its repository.** `AppContainer.kt` (2.5a) builds that repository once. A later
  port keeps its own file (3.1a, the reminder's settings).
- **One key per field, Swift's:**
  - `preferences.appearance`: `system`, `light` or `dark`, through an explicit mapping;
  - `preferences.haptics`, a Boolean.
- **A value that is missing, unknown or of another type reads as that field's default;** the other field keeps its
  value.
- **A damaged file reads as the defaults and is replaced** (`ReplaceFileCorruptionHandler { emptyPreferences() }`).
  The next save writes again.
  - This is the opposite of the saga's store, which is never replaced (ADR-0088 §7). The preferences belong to the
    phone, not to the saga (ADR-0030 §3): two choices the dad sees in Settings and sets again in a tap.
  - Kept, a damaged file would fail every later save as well.
- **`fetch` returns the defaults on an `IOException`; `save` drops one,** and the screen keeps the value it shows
  (ADR-0087 §1). Anything else, such as two DataStores on one file, is a wiring error and is thrown.
- **Start over doesn't touch the file** (ADR-0030 §8, ADR-0087 §8).

### 8. What freezes
From Android's first Play production release, the photo folder's name (`MomentPhotos`), the photo files' names
(`<UUID>.jpg`), the preferences file's path (`datastore/preferences.preferences_pb`) and its two keys change only with
a migration, as the Room schema does (ADR-0083 §4, which this adds to). Until then they change in place.

So do, from 4.1b-ii, the film's two files, each a port's own (§7): `datastore/saga_offers.preferences_pb` with a key
`sagaOffer.answered.<occasion id>` per answer, which start over empties, and `datastore/saga_film.preferences_pb` with
`sagaFilm.showsDates` and `sagaFilm.soundtrackID`, which start over keeps (ADR-0087 §8). The keys are Swift's. A
damaged file of either is replaced too, though the answers belong to the saga: at worst a film is offered once more.

## Rejected
- **Robolectric for the codec** (§6). It would bring a second test runner (JUnit 4) into `android-tests`, and a host
  build of Android's graphics in place of the phone's. The owner keeps the JVM tests free of it.
- **`BitmapFactory` to decode.** It ignores EXIF orientation, so the app would read and apply the tag itself, with the
  `exifinterface` library.
- **Keeping the original file, or its metadata.** The original stays in the dad's own photo library. A copy at 2048 px
  is what the app shows and films (ADR-0016), and nobody needs its location.
- **`noBackupFilesDir` for the photos** (§1), and **a temporary file in `cacheDir`** (it is another folder the store
  would need to know, and the same rename covers it).
- **Swift's `lastPathComponent` guard** (§1): a UUID check names fewer files.
- **A `Mutex` around the photo store** (§4).
- **Proto or JSON DataStore.** They need a serializer of our own, and a reader that keeps each field's default, which
  Preferences DataStore gives key by key.
- **`datastore-preferences`, the Android artifact.** Its `Context` helpers and SharedPreferences migration aren't
  needed.
- **`DataStore.Builder`** (new in 1.3.0). It needs a hand-built storage, and the factory is the documented
  Preferences entry point.
- **SharedPreferences.** It is synchronous, and the JVM can't run it.
- **A damaged preferences file kept and every read failing** (§7).
- **One DataStore file for every small setting.** Its repositories would share an instance through a holder, and
  start over would delete keys out of a file it otherwise keeps.

## Verification status
Built in 2.2b (2026-11-30):
- `./gradlew check` is green with 16 ported Swift tests and 11 Kotlin-only ones on the host JVM; the five instrumented
  tests in `AndroidPhotoCodecTests` pass on `spike36` (API 36), run by hand.
- DataStore's Android classes (`datastore-*-android`) run on the host JVM as they are: no JVM variants substituted.
- `PreferenceDataStoreFactory.create(…, produceFile)` compiles without a deprecation warning.
- The merged manifest is empty: DataStore and its libraries add no entry.
- `libdatastore_shared_counter.so` is in the APK for all four ABIs, 16 KB-aligned (`zipalign -c -P 16`, every `LOAD`
  segment at `2**14`).
- The emulator found what the JVM couldn't: `ImageDecoder.createSource` throws on an empty array, so the codec reads
  one as "not an image" before making a source; a stored JPEG carries no orientation tag at all.
- Each guard fails its test when broken (checked): without `ReplaceFileCorruptionHandler` the damaged-file test fails;
  a typed get instead of `asMap()` and `as?` fails the other-type test; `File.listFiles()` with its `null` read as `[]`
  fails the port of `unknownFolderCantList`; without `setTargetSize` the turned-photo, large-PNG and thumbnail tests of
  `AndroidPhotoCodecTests` fail; `BitmapFactory.decodeByteArray` instead of `ImageDecoder` fails the turned-photo test
  (sideways).

Read on 2026-11-30:
- `ImageDecoder`, `BitmapFactory.Options` and `Bitmap`:
  https://developer.android.com/reference/android/graphics/ImageDecoder,
  https://developer.android.com/reference/android/graphics/BitmapFactory.Options,
  https://developer.android.com/reference/android/graphics/Bitmap
- CTS `ImageDecoderTest#testRespectOrientation`:
  https://android.googlesource.com/platform/cts/+/refs/heads/main/tests/tests/graphics/src/android/graphics/cts/ImageDecoderTest.java;
  AOSP's "Handle EXIF orientation in hwui/ImageDecoder":
  https://android.googlesource.com/platform/frameworks/base/+/139145be8082f0606045b89feebc9126a9a376d8
- Auto Backup's domains: https://developer.android.com/identity/data/autobackup
- DataStore's releases and API: https://developer.android.com/jetpack/androidx/releases/datastore,
  https://developer.android.com/reference/kotlin/androidx/datastore/preferences/core/PreferenceDataStoreFactory,
  https://developer.android.com/reference/kotlin/androidx/datastore/core/DataStore,
  https://developer.android.com/reference/kotlin/androidx/datastore/core/DataStore.Builder,
  https://developer.android.com/reference/kotlin/androidx/datastore/core/handlers/ReplaceFileCorruptionHandler
- The Gradle module files of `datastore-preferences-core`, `datastore-preferences-core-android`,
  `datastore-core-android`, `datastore-preferences-proto` 1.3.0 and `androidx.tracing` 2.0.1 on Google's Maven.
- AndroidX Test's releases: https://developer.android.com/jetpack/androidx/releases/test

## Consequences
- **On Android, a photo is kept as the iPhone keeps it:** one upright JPEG at most 2048 px, named by its id. It is
  written whole, and swept only by ADR-0048 §6's rules.
- **A save never leaves a half-written photo** the sweep could list. A killed save can leave a `.part` until start
  over.
- **The stored copy carries no location or camera details,** and the privacy pages can say so.
- **A damaged preferences file costs the dad his two choices,** never the saga or an error.
- **The app carries DataStore, Okio and atomicfu.** `docs/play/data-safety.md` lists each; both privacy pages name
  DataStore and count Okio and atomicfu among "the small helper libraries these need".
  `datastore-core` may carry a small native library for files shared between processes, which the app doesn't use.
- **Android code that only the platform can run** has a tested path now: instrumented tests on the emulator, by
  hand. The strings' read-back (2.5a) is the next to use it. A pull request that changes the codec runs them
  (`.claude/rules/android.md`), and its description gives the result.
- `reviewer-android` reads 2.2b's photo store against §1–§4 and ADR-0087 §8.
