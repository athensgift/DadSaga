# ADR-0091: Android's copy made and restored: the picked file opened by Data from its Uri's text, the copy in `cacheDir/SagaCopies` as `.dadsaga-android`, photos adopted as they are, the saga replaced in one Room write, an iPhone's copy refused by its first bytes

**Status:** Accepted (2026-12-01; proposed 2026-12-01). The architect drafted it for Android PR 2.3b (`android-plan.md` §5, Phase 2:
"Application, Data: `MakeSagaCopyUseCase`, `RestoreSagaUseCase`; an iOS copy refused calmly by its first bytes"). The
plan is `pr-2.3b-plan.md`, in the owner's planning notes, outside this repository.

It changes three proposed ADRs:
- **ADR-0087:**
  - **§2:** a use case with more than one member, as Swift's `MakeSagaCopyUseCase` and `RestoreSagaUseCase` are, is a
    plain `interface` (§1).
  - **§4:** a restore's writes: each adopted photo, the commit with the old photos' deletion, and every clean-up (§7).
- **ADR-0089:**
  - **§4:** the photo store gains `storedData`, `adopt` and `readablePhotos` (§5).
  - **§5:** the codec reads an image's header from data or a file and says whether it is a JPEG. `longestSide` goes into
    it (§5).
  - **§6:** its instrumented tests read headers too (§8).
- **ADR-0090:**
  - **§5:** the class that owns the copy's file maps what the reader passes through unchanged, and `pbz` is
    `MadeOnIPhone` (§3).
  - **§7:** the copy's file is deleted before a new copy, after an import and at the next start, never when Settings
    closes (§2).
  - **"For the owner":** the file's extension (§2).
  - **§9:** a second instrumented suite (§8).
  - **§10:** this pull request is the one that first writes a copy's file (§9).

It writes for Android what ADR-0057 §6 and §7, ADR-0075 §1 and §2 and ADR-0048 §6 decide about making and restoring a
copy. Those stay as they are; iOS doesn't change.

## Context
- **What 2.3a left** (ADR-0090):
  - `SagaCopyZipWriter` and `SagaCopyZipReader`, `internal`, on an `OutputStream` and an `InputStream`;
  - `CopyStart`, which parses the first local header;
  - `SagaCopyError` with `NotACopy`, `Incomplete`, `Damaged`, `NewerFormat` and `Failed`.

  The reader passes through, unchanged, an I/O error of its input and whatever `adopt` throws, "for 2.3b to map".
- **What the Swift core does** (ADR-0057 §6, §7):
  - **The port:** `SagaCopyFiles` writes to a temporary folder and reads a file at a `URL`.
  - **Reading:** `AppleArchiveSagaCopyFiles` copies the picked file in first, because Apple Archive reads a path and
    iCloud Drive must download it.
  - **Photos:**
    - `PhotoStore.adopt` keeps a JPEG byte for byte when its header gives a size of at most 8192 px a side
      (`adoptedPixelLimit`), and never decodes it.
    - `readablePhotos` makes the same check on stored files.
  - **The commit:** `WholeSagaRepository.replaceAll` deletes every row and inserts the copy's in one save.
  - **Errors:** `SagaCopyError.init(_:)` turns `CocoaError.fileWriteOutOfSpace` or `POSIXError.ENOSPC` into
    `notEnoughSpace`, and anything else into `failed`.
- **What Android has:**
  - `:application` is pure JVM, so `android.net.Uri` can't be in a port.
  - `PhotoStore` has no `storedData`, `adopt` or `readablePhotos`, and `WholeSagaRepository` has no `replaceAll`.
  - The film answers come in 4.1b and the reminder in 3.1a (ADR-0090 §3, ADR-0087 §2). `AppContainer.kt` comes in 2.5a.
  - Every Android use case so far has one member.
- **What Google documents** (read 2026-12-01):
  - **`ContentResolver.openInputStream(Uri)`** (API 1):
    - it takes the `content`, `android.resource` and `file` schemes;
    - it returns "InputStream or `null` if the provider recently crashed";
    - it throws `FileNotFoundException` "if the provided URI could not be opened".
  - **`openAssetFileDescriptor(Uri, String, CancellationSignal)`** (API 19): "If the operation is canceled, then
    OperationCanceledException will be thrown."
  - **The Storage Access Framework:**
    - "When your app opens a file for reading or writing, the system gives your app a URI permission grant for that
      file, which lasts until the user's device restarts."
    - The picker shows the MIME types the intent names.
  - **`FileProvider`:** "Permissions granted in an Intent remain in effect while the stack of the receiving Activity is
    active." Android gives the receiving app no copy of its own, unlike iOS's `SentTransferredFile`.
  - **Cache files:**
    - "When the device is low on internal storage space, Android may delete these cache files to recover space."
    - "You aren't required to check the amount of available space before you save your file. You can instead try
      writing the file right away, then catch an IOException."
  - **`BitmapFactory.Options.outMimeType`** (API 1): "If known, this string is set to the mimetype of the decoded image.
    If not known, or there is an error, it is set to null." With `inJustDecodeBounds` no pixels are allocated.
  - **A full disk** (libcore's source):
    - `ErrnoException`'s message is `<function> failed: ENOSPC (No space left on device)`;
    - `rethrowAsIOException` throws an `IOException` with that message, the `ErrnoException` as its cause;
    - `java.nio`'s errors carry `strerror`'s text, `No space left on device`.

    `android.system`'s classes can't run in a host JVM test.
- **What ADR-0006 asks of a copy:** it is never asked for and earns nothing, and nothing records that one was made
  (ADR-0057 §1).

## Decision

### 1. The port and its types, in `:application`
- **`SagaCopyFiles`** has Swift's three members, with only `URL` replaced:
  - `write(copy, photo: suspend (String) -> ByteArray, progress): MadeSagaCopy`;
  - `read(file: PickedFile, adopt: suspend (ByteArray) -> String, progress): SagaCopy`;
  - `discardTemporaryFiles()`, which never throws.
- **`PickedFile`** is a value class holding the picked document's Uri as text (`Uri.toString()`). Only Data parses it,
  with `Uri.parse`, so the text goes back to the same Uri.
- **`MadeSagaCopy(file: File, byteCount: Long)`:** 2.9b shares `file` through `FileProvider`.
- **`progress` is called on the file's thread.** A view model that shows it posts it (2.9b).
- **The other ports gain Swift's members:**
  - `PhotoStore`: `storedData(id)`, `adopt(jpeg)` and `readablePhotos(among)`;
  - `WholeSagaRepository`: `replaceAll(saga)`.
- **`SagaCopyError`** gains `NothingToCopy`, `Unreadable`, `NotEnoughSpace` and `MadeOnIPhone`, each with the code that
  throws it. `SagaCopyException` keeps the cause it maps.
- **Two use cases with several members, as in Swift** (changes ADR-0087 §2): plain `interface`s with a `Default…` class.
  - `MakeSagaCopyUseCase` has `execute(date, progress)` and `discardCopies()`.
  - `RestoreSagaUseCase` has `open(file, progress)`, `restore(opened, date)` and `discard(opened)`.
  - `OpenedSagaCopy` (the copy, the adopted photo ids, `madeAt`, `childNames`) is a data class.
  - A view model's test stubs them with an `object`.

### 2. The copy's file
- **Where:** `cacheDir/SagaCopies/<UUID>/DadSaga <yyyy-MM-dd>.dadsaga-android`.
  - The day is the one where the phone is when the copy is made, read on each call (ADR-0087 §5).
  - The file name carries no name of a person, as on iOS.
  - The UUID folder means two copies never share a name.
- **The extension is `dadsaga-android`** (ADR-0090's "For the owner"). The reader never reads the name, so it isn't
  part of format 1.
  - iOS's importer takes only `.dadsaga`, so it greys this file out rather than calling it "not a complete copy".
  - The name tells a dad which phone the copy is for.
  - It isn't `.zip`, which file managers offer to extract.
- **How it is written:**
  - straight to its name, in its own folder, through a buffered stream;
  - the stream is closed before the size is read, so a failure at close surfaces;
  - any failure, or a cancellation, deletes the folder.

  There is no `.part` file: nothing reads the folder but the share, which comes after the copy is whole.
- **One copy at a time:** `write` deletes the earlier copies first.
- **When it is deleted** (changes ADR-0090 §7, which said "as ADR-0057 §6 says"):
  - before a new copy;
  - after an import;
  - at the next start of the app's screens (2.5a).

  It is never deleted when Settings closes. The app that received the copy may read it after the share sheet has closed
  (`FileProvider`, Context), and deleting it then would break a share in progress. The system may also delete it when
  space runs low.
- **No free-space check** (ADR-0057 §6): a full disk fails the write, which §4 recognises.

### 3. Reading the picked file
- **Straight from its provider.** `ContentResolver.openInputStream` runs inside the IO block that reads the copy, and the
  stream is closed whatever happens. Nothing is copied in first: ADR-0090 rejected `ZipFile` because that copy takes
  twice the space.
- **Behind a seam:** `internal fun interface PickedFileOpener`.
  - `ContentResolverOpener` is the only Android code, and the emulator checks it (§8).
  - The JVM tests open files and failing streams.
- **What is mapped where:**

  | What fails | Error |
  |---|---|
  | Opening: `FileNotFoundException`, another `IOException`, `null`, `SecurityException` or another unchecked exception a provider sends across Binder | `Unreadable` |
  | The input while it is read, which the reader passes through raw | `Unreadable` |
  | `adopt` refusing the data (`PhotoFileException(NotAnImage)`) | `Damaged`: DadSaga never wrote it |
  | `adopt` on a full disk (§4) | `NotEnoughSpace` |
  | `adopt`, anything else but a cancellation | `Failed` |

  `adopt`'s failures are mapped where Data wraps the use case's `adopt`. So the only raw `IOException` that can leave the
  reader is the input's. A failure to close the input after a whole read changes nothing.
- **An iPhone's copy:** a file whose first three bytes are `pbz` is `MadeOnIPhone`.
  - `CopyStart` says so before any entry is read, so no photo is handed on.
  - iOS writes an LZFSE stream (`pbze`); a later iOS compression starts with `pbz` too, so any of them is refused the
    same way.
  - A shorter start is `NotACopy`.

### 4. A full disk
- **The check:** a failure is a full disk when its message, or a cause's, holds `ENOSPC` or
  `No space left on device`. These are libcore's `ErrnoException` message and `strerror`'s text.
- **Where it applies:** the copy's output (`NotEnoughSpace` from `write`) and `adopt` (§3).
- **The commit's own failure stays `Failed`,** as Swift's. Adopting the photos fills the disk long before the rows do.
- **It doesn't import `android.system`,** so the host JVM tests run it. An app can't open `/dev/full` on Android 16
  (SELinux, `EACCES`), so the check rests on the JVM tests and libcore's source (Verification).

### 5. The photo store
- **`storedData(id)`:** the file's bytes as stored. A missing file, or an id that isn't a UUID, throws.
- **`adopt(jpeg)`:** a JPEG whose header gives its size, the longest side from 1 to 8192 px (ADR-0075 §1).
  - It is stored byte for byte under a new id. It is never decoded or re-encoded (ADR-0042 §1).
  - It goes through `save`'s path: a `.part` file forced to disk, a rename, the folder forced.
  - The file has today's date, so the sweep leaves it for a day.
  - Anything else throws `PhotoFileException(NotAnImage)` before the folder is made.
- **`readablePhotos(among)`:**
  - lists the folder as `storedPhotos` does, so a folder that can't be listed throws;
  - then reads only the headers of those ids;
  - checks for a cancellation between files and never returns part of the answer.
- **`PhotoCodec`** (changes ADR-0089 §5):
  - `header(data)` and `header(file)` return `ImageHeader(isJpeg, longestSide)`, from `BitmapFactory`'s bounds and
    `outMimeType == "image/jpeg"`;
  - they replace `longestSide(file)`, and `thumbnail` reads `header(file)?.longestSide`.

  Which header can be adopted (`isJpeg`, 1 to 8192 px) is `FilePhotoStore`'s rule, tested on the JVM.

### 6. Replacing the saga in Room
- **One `withWriteTransaction`:**
  1. `eraseAll`'s deletes, shared as one private function;
  2. the profile row with the copy's id and kept standing, a `null` kept `null`;
  3. the children through `familyRows`: the family, then the removed, numbered from 0;
  4. each entry with its photo rows, through the insert `RoomProgressRepository.add` uses, moved beside the mapping;
  5. each outfit slot that isn't automatic.
- **No DAO, column or identity hash changes.**
- **A throw anywhere rolls the whole write back** (ADR-0088 §3).

### 7. The use cases, and what a cancel or a kill leaves (changes ADR-0087 §4)
- **Making a copy**, in Swift's order:
  1. `readAll`: `null` is `NothingToCopy`;
  2. `readablePhotos`;
  3. `SagaCopyRules`: a refusal is `Failed`;
  4. the photo ids replaced;
  5. the answered offers, empty until 4.1b;
  6. `write`.

  How it ends:
  - a cancellation and a `SagaCopyException` pass through, and anything else is `Failed` with its cause;
  - there is no `NonCancellable` around it: the file is temporary, and `write` deletes it, outside its own IO block and
    in `NonCancellable`, so a cancel that lands as the write ends leaves no whole copy in the cache.
- **Opening a copy:**
  - each `adopt` runs in its own `withContext(NonCancellable)` and records its id, so a photo whose file was written is
    always on the list;
  - on any failure or cancellation the adopted photos are deleted, in `NonCancellable`.
- **Restoring an opened copy:**
  - **Before the commit:** its checks stay cancellable: every adopted photo is still stored, then the old photo ids are
    read. A failure or a cancel before the commit discards the adopted photos; a restore cancelled while it waits for
    its turn (below) leaves them to the sweep.
  - **The commit and after:** `replaceAll`, then the deletion of the old photos, run in one `NonCancellable` block,
    followed there by the film answers (4.1b-ii) and the reminders' renewal (3.1a), in Swift's order. The copy's answers
    replace the phone's in one write, where Swift deletes all and marks each: DataStore writes its whole file every
    time, so a copy with very many answers would hold the restore, and a kill between two writes would lose some.
  - **A failed `replaceAll`** discards the adopted photos and is `Failed`.
- **Restores and discards take turns** on one `Mutex`: a discard that read the old saga's photos while a restore
  committed would delete the photos the restored saga points to. A discard waits for a restore under way.
- **Discarding an opened copy:**
  - runs in `NonCancellable`;
  - deletes only the adopted photos the saga doesn't point to;
  - deletes nothing when the references can't be read.

What a kill leaves:

| Killed | Left | Who removes it |
|---|---|---|
| Making a copy | a partial file in `cacheDir/SagaCopies` | the next start, or the system |
| Opening, or waiting for the dad's answer (on Android the process may die while the question is shown) | adopted `<id>.jpg` files, maybe one `.part` | the sweep, a day later, once there is a profile (ADR-0048 §6); the `.part` at the next start over (ADR-0089 §3) |
| Inside the commit | nothing: SQLite rolls the transaction back at the next open; the adopted photos as above | the sweep |
| After the commit | the old saga's photos, unreferenced | the next sweep |

A sweep at launch during a restore is safe: it lists the files before it reads the references, and it never deletes a
file younger than a day.

### 8. Tests
- **`./gradlew check`:**
  - the Swift suites, ported: `SagaCopyUseCaseTests`, `SagaCopyFilesTests`, `UniqueRowsTests`, `RemovedChildTests`'
    three copy tests, `FilePhotoStoreTests.readablePhotos` and its folder test, and `SagaCopyDamagedFilesTests`' file that
    isn't there and two `adopt` tests;
  - the lines on the film answers and the reminder are left out until 4.1b and 3.1a;
  - Kotlin-only tests for cancellation, the mapping tables and the iPhone's copy.
- **Instrumented, by hand on `spike36`** (ADR-0089 §6, ADR-0090 §9):
  - `AndroidPhotoCodecTests` reads the headers of a real JPEG, a PNG and data that isn't an image;
  - a new `SagaCopyFilesDeviceTests`:
    - a copy made by `ZipSagaCopyFiles` with real photos, read back through `ContentResolverOpener`;
    - a missing Uri, which is `Unreadable`;
    - an iPhone's copy, refused with no photo stored.

### 9. Privacy
- **This pull request first writes a copy's file** (ADR-0090 §10), though no screen calls it until 2.9b. So
  `docs/play/data-safety.md` and both privacy pages change in it:
  - the file in the app's cache, and what it holds;
  - when it is deleted;
  - that it has no password;
  - that an import reads only the file the dad picks and replaces the saga;
  - that copies don't move between an iPhone and an Android phone.
- **The allow-list doesn't change.**
  - `java.util.zip`, `MessageDigest`, `BitmapFactory` and `ContentResolver` are the platform's, and the copy's text goes
    through `kotlinx-serialization-json`, already listed: no new library. The pages widen what that library does, from
    the cards to the cards and the copy's text.
  - There is no new component. The `FileProvider` that shares the copy comes with 2.9b, which changes all three again.
- **Data safety stays "No".** A copy the dad sends is a transfer he starts.

## Rejected
- **`java.net.URI` in the port:** its parser isn't Android's, so a provider's text might not round-trip.
  **`android.net.Uri`:** `:application` is pure JVM.
- **A stream supplier in the port:** Presentation would open files and tell `Unreadable` from `Damaged`.
- **Copying the picked file into `cacheDir` first:** twice the space (ADR-0090, Rejected), for nothing the stream
  doesn't give.
- **A `CancellationSignal` on opening:** a watcher coroutine around a blocking call, for a download the view model can
  already walk away from; the reader stops at its next entry.
- **Reading `ErrnoException.errno`:** it can't run in a host test, and `java.nio`'s failures have no errno. **A
  free-space check** (`getAllocatableBytes`, `usableSpace`): Google says to write and catch, and iOS doesn't check
  (ADR-0057 §6).
- **Decoding, or re-encoding, adopted photos:** ADR-0057 rejects it, and ADR-0075 defines "can be read" by the header.
- **Deleting the copy when Settings closes** (§2).
- **`.zip`, or `.dadsaga`:** file managers offer to extract a `.zip`, and iOS would take a `.dadsaga` and call it not
  whole.
- **`noBackupFilesDir` for the copy:** it is for files the app keeps. The cache is Android's place for a file that
  can be made again, which the system may reclaim when space runs low. Both are left out of every transfer (ADR-0089).
- **`fun interface`s for each member** (`OpenSagaCopyUseCase`, …): they part from Swift's use cases and tests for no
  gain. The opened copy passes between the members.
- **`replaceAll` returning the old photo ids:** Swift reads them before the commit (ADR-0087 §1). On Android nothing
  writes between the two (ADR-0087 §7).

## For the owner
- **The extension:** `dadsaga-android` is recommended (§2). The other choice is `dadsagacopy`, which names no platform.
- **When the copy is deleted:** recommended at the next start, before a new copy and after an import (§2). The other
  choice is iOS's moment, when Settings closes, which risks a share still in progress.

## Deferred
- **4.1b:** the film answers, in a copy and on a restore.
- **3.1a:** the reminders renewed after a restore.
- **2.5a:** the deletion at start (`discardCopies()` when the app starts).
- **2.5a:** the container hands out one `DefaultRestoreSagaUseCase`, since its turns hold within one instance.
- **2.9b:**
  - the screens;
  - the picker opened with `*/*`, so an iPhone's copy can be picked and refused in calm words;
  - `ACTION_SEND` with the `FileProvider`'s `cache-path` for `SagaCopies/`;
  - the messages, `MadeOnIPhone`'s in Android's own catalog because it names the iPhone (ADR-0085);
  - `discardCopies()` after an import, restored or discarded;
  - the support pages saying a copy doesn't move between an iPhone and an Android phone (ADR-0084 §6).
- **Opening a copy with DadSaga directly** (ADR-0084, Deferred).

## Verification status
Built in 2.3b (2026-12-01). Google's pages and AOSP's source read that day:
- https://developer.android.com/reference/android/content/ContentResolver (`openInputStream`,
  `openAssetFileDescriptor`)
- https://developer.android.com/training/data-storage/shared/documents-files (the grant, the picker's types)
- https://developer.android.com/reference/androidx/core/content/FileProvider (the grant to the receiving app,
  `cache-path`)
- https://developer.android.com/training/data-storage/app-specific (cache files, free space)
- https://developer.android.com/reference/android/graphics/BitmapFactory.Options (`outMimeType`,
  `inJustDecodeBounds`)
- https://android.googlesource.com/platform/libcore/+/refs/heads/main/luni/src/main/java/android/system/ErrnoException.java

Checked:
- on the JVM, in `check`: Swift's use-case, copy-file, unique-rows and removed-child tests ported; every refusal of
  ADR-0090 §5 and of this ADR through the real stack, each leaving the saga and the photo folder as they were; a cancel
  while a photo is adopted, before the commit and after it (taking out the `NonCancellable` of the adopt, of the
  open's clean-up or of the commit fails a test);
  the full-disk messages of libcore, `java.nio` and a cause two deep;
- on `spike36` (Android 16), by hand: `:data:connectedDebugAndroidTest`, 16 of 16 (`AndroidPhotoCodecTests` 8 with the
  headers, `BitmapFactory` reporting `image/jpeg` for the store's JPEGs; `SagaCopyFilesDeviceTests` 3;
  `SagaCopyZipDeviceTests` 5).
- the turns: a discard while a restore waits to commit keeps the restored saga's photos (removing the discard's lock
  fails that test); a provider's `IllegalArgumentException` and `IllegalStateException` on open are `Unreadable`; a
  cancel landing as the write ends, from its last progress, leaves no copy (it fails on the cleanup of 981d79e).
- `/dev/full`: an app can't open it (`FileNotFoundException`, `EACCES (Permission denied)`), so that test was dropped.
  The full-disk check rests on the JVM tests and libcore's `ErrnoException` source.

Still to check: a restore of 500 photos, timed on the emulator, at two forced writes a photo. If it is slow, the folder
is forced once before the commit rather than after each photo.

## Consequences
- **A dad on Android can make a copy and bring it back,** whole or not at all. His saga changes only at the commit, and
  what a failure, a cancel or a kill leaves is deleted at once or swept.
- **An iPhone's copy is refused before anything is touched,** with its own message (2.9b).
- **A copy stays in the app's cache until the next start, a new copy or an import.** The privacy pages say so.
- **Android has its first use cases with several members,** as plain interfaces.
- **The photo codec reads headers from data too.** A pull request that changes it, or anything in `data/sagacopy`, runs
  the instrumented tests (`.claude/rules/android.md`).
- **2.9b inherits:** the picker opened with `*/*`, the share's `cache-path` and the deletion moments.
