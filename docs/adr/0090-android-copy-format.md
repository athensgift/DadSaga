# ADR-0090: Android's copy of the saga: a ZIP that names itself in its first entry, read front to back trusting no header, every photo stored, checksums last

**Status:** Accepted (2026-12-01; proposed 2026-11-30). The architect drafted it for Android PR 2.3a (`android-plan.md` §5, Phase 2:
"Android's copy format: ZIP writer and reader, limits and refusals, checksums, Android-only fixtures"). 2.3b adds the
port, the use cases, the copy's file and the refusal of an iPhone's copy.

It changes two accepted ADRs:
- **ADR-0084:**
  - **§4:** the ZIP's entries, their order and methods, a `mimetype` entry first, the kind, dates as text, the
    limits, and a reader that goes front to back and never reads the central directory (§1–§5).
  - **§9:** the copy's writer and reader also get instrumented tests on the emulator, run by hand, on the path ADR-0089
    §6 made (§9).
- **ADR-0083 §4:** what freezes with the first Play production release gains format 1 of Android's copy (its marker,
  kind, entry names, keys, value names and limits) and its fixture (§8).

It writes for Android what ADR-0057 §2–§4 and §7 and ADR-0065 §5 decide about a copy. Those stay as they are; iOS
doesn't change.

## Context
- **What ADR-0084 §4 decided:**
  - Android's copy is a ZIP "with a manifest, `saga.json`, the photos and SHA-256 checksums, with a `kind` and a
    `formatVersion` of its own, written and read with `java.util.zip`".
  - Every older Android format is read and a newer one refused.
  - An iOS copy, recognised by its first bytes, is refused in a calm sentence.
  - Its Rejected list names "one copy format for both platforms (a shared ZIP, or Android reading Apple Archive)".
    The ZIP work `android-plan.md` dropped on 2026-11-28 was that shared ZIP, which iOS would also have written.
    Android's own ZIP stands.
- **What iOS's copy is** (ADR-0057 §3):
  - an Apple Archive inside an LZFSE stream, whose first bytes are `pbz`;
  - its entries `manifest.json`, `saga.json`, the photos and `checksums.json`, checked in order as they come;
  - limits of 64 KiB, 16 MiB and 64 MiB a photo.
  - Apple Archive refuses a cut stream before any entry. A ZIP read as a stream doesn't.
- **What Android has:**
  - **1.4b:** `StoredSaga` and `SagaCopyRules` in `:domain`, which leave "the file's own limits … the format's kind
    and version, the values' names" to "each format's".
  - **2.2a, 2.2b:** `WholeSagaRepository.readAll()`, and `FilePhotoStore`, whose photos are upright JPEGs at most
    2048 px.
  - **1.2b:** `:data`'s strict JSON reading (`JsonFields`, `strict()`, `rejectDuplicateKeys`) on
    kotlinx-serialization-json.
- **What a ZIP lets a file say:**
  - A local header's sizes may be unknown (a data descriptor follows the data) or false.
  - A deflated entry may inflate a thousandfold.
  - A name is free text: `..`, `/x`, `\`, a NUL, a directory.
  - A link is marked only by a Unix mode in the central directory, which may also disagree with the local entries.
  - EPUB and ODF name their kind of file in a first entry, `mimetype`, stored, with no extra field, so the first bytes
    say what the file is.
- **What Google documents** (read 2026-11-30):
  - **`ZipInputStream.getNextEntry`:** "If the app targets Android U or above, zip file entry names containing '..'
    or starting with '/' passed here will throw a `ZipException`" (`ZipPathValidator`). "The UTF-8 charset is used to
    decode the entry names."
  - **`ZipEntry`:**
    - `setTimeLocal` and `getTimeLocal` are API 35;
    - `setTime(long)` (API 1) converts through `TimeZone.getDefault()`;
    - `setLastModifiedTime` also writes an extended-timestamp extra field;
    - a `STORED` entry needs its size and CRC before it is written.
  - **`MessageDigest` "SHA-256":** API 1+. **`java.util.HexFormat`:** API 34, above minSdk 33.
- **What ADR-0006 asks of a copy:** it is how the dad keeps his photos. It is never asked for, and earns nothing. A
  copy that can't come back is worse than none (ADR-0057 §6).

## Decision

### 1. The container
- **A ZIP made with `java.util.zip` only:** `ZipOutputStream` writes it, and `ZipInputStream` reads it front to back,
  once. No library.
- The central directory is written, so any unzip tool opens the file. DadSaga never reads it.

### 2. The entries, in this order
1. **`mimetype`:** stored, holding exactly `application/vnd.dadsaga.android-copy+zip` (ASCII, no newline). The file
   starts with `PK\x03\x04`, then method 0, then `mimetype` at byte 30 and the type at byte 38.
2. **`manifest.json`:** deflated.
   `{"app":"1.0.0 (7)","formatVersion":1,"kind":"app.dadsaga.android-copy","madeAt":"2026-11-30T10:15:30.123456789Z","photoCount":3}`.
   `app` is the versionName and versionCode that wrote it.
3. **`saga.json`:** deflated (§3).
4. **`photos/<id>.jpg`:** stored, one per photo, its bytes as the photo store holds them, in the saga's order.
5. **`checksums.json`:** deflated. `{"sha256":{"<entry>":"<lowercase hex>",…}}`, covering every entry before it,
   `mimetype` included.

How the file is written:
- **Nothing else goes in,** and there are no directory entries.
- **The entries carry no time or place:** every entry's DOS time is 2000-01-01 00:00, whatever the phone's zone. It is
  set through `setTime` from that local time, since `setTimeLocal` is API 35. No entry has an extra field. `madeAt`
  says when the copy was made.
- **The JSON:** UTF-8 with no BOM, compact, keys sorted.
  - A key whose value is absent is left out, and the reader takes absent and `null` alike.
  - An unknown key is ignored, as on iOS (ADR-0060 §1).

### 3. `saga.json`, format 1
The same meaning as iOS's format 1 (ADR-0057 §3, ADR-0065 §5):
```json
{ "answeredOccasionIDs": [],
  "children": [ { "birthDay": "2026-03-14", "gender": "girl", "id": "6F1C…", "name": "Λένα", "removed": false, "skinTone": "medium" } ],
  "entries": [ { "author": "0B7E…", "childID": "6F1C…", "contentID": "f-first-smile", "date": "2026-05-02T08:15:00Z",
                 "id": "…", "kind": "first", "note": "…", "photos": ["3D2E…", "77AA…"] } ],
  "hero": { "beard": "full", "classID": "h-chef", "glasses": "none", "hair": "short", "hairColor": "brown",
            "hasPartner": true, "id": "0B7E…", "skinTone": "mediumLight" },
  "standing": { "seenTitleID": "t-steady-hands", "titleID": "t-steady-hands" },
  "wardrobe": [ { "choice": "hidden", "skill": "play" }, { "choice": "item", "itemID": "g-duck", "skill": "care" } ] }
```
- **Children:** the family in order, then the removed. A removed child is read wherever it stands.
- **Ids:** `:domain`'s uppercase `uuidString`, read through `uuidOrNull`.
- **A date:** `Instant.toString()`'s text, in UTC and exact to the nanosecond. It is read only when `Instant.parse`
  reads it and writes it back the same. A birth day is `yyyy-MM-dd`, through the helper the Room store uses.
- **Every value is named by format 1's own table** (`SagaCopyNamesV1`, an exhaustive `when`), never by `rawValue` or
  an enum's name. A value the table doesn't have makes the copy damaged (ADR-0057's rejection of lenient reading).
- **`answeredOccasionIDs` is in format 1 now,** though Android keeps no film answers until 4.1b. Until then a copy
  carries `[]`, and a restore drops what it reads: at worst a film is offered once more. 4.1b wires both ends, with
  no format change.

### 4. Limits, and why a copy needs no total
- **Per entry:**
  - `manifest.json`: 64 KiB;
  - `saga.json` and `checksums.json`: 16 MiB each;
  - each photo: 16 MiB.

  iOS allows 64 MiB a photo. Android's photos are 2048-px JPEGs of a few MiB at most, and each is held in memory once,
  on the way to the photo store.
- **No cap on the whole copy:** it would refuse a large saga at export, the one thing a copy is for.
- **What a file can make the phone handle is bounded anyway:**
  - **Photos are stored, never deflated,** and the reader refuses a deflated one. So every photo byte handed on is a
    byte the file itself holds.
  - **Only the three JSON entries are inflated,** and each is capped. A file can make the phone handle at most its own
    size plus about 32 MiB.
  - **The number of entries is the saga's:** after `saga.json`, only a photo it names, once, or `checksums.json` may
    come.
  - **The bytes alone don't bound a JSON tree:** 16 MiB of `[0,0,…]` is 8 million values, which held more than a
    256 MiB heap in review. So each JSON entry may hold at most 400,000 values (every key, element and container),
    counted outside strings before any tree is built. A saga of 15,000 entries, each with a photo, holds about 270,000.
    For entries with short notes this, not the bytes, is what caps a copy: about 18,000 to 25,000 entries. A dad who
    records one a day takes fifty years to reach it.
- **The writer refuses what its reader would** (ADR-0057 §6), as `Failed`:
  - an entry past its limit, or a JSON entry past its values' limit;
  - text that isn't Unicode (a lone surrogate), never written as `?`; the reader refuses one escaped as `\ud83d` too,
    so a copy that restores exports again;
  - a photo id that isn't a UUID;
  - a saga `SagaCopyRules` refuses.

### 5. Reading: one stream, checked as it comes, nothing extracted
The reader takes one `InputStream`. It writes no file, and no entry name ever becomes a path: each photo goes, as
bytes, to the caller's `adopt`, which stores it under a new id (2.3b, as ADR-0057 §7).
1. **The first bytes.** The reader parses the first local header by hand:
   - the signature;
   - method `STORED`, with no data descriptor and no encryption;
   - the name `mimetype`, then its extra field skipped;
   - content that is exactly the type.

   Anything else is `NotACopy`. 2.3b adds `pbz`, an LZFSE stream as iOS writes one, as `MadeOnIPhone`.
2. **`manifest.json`, second, at most 64 KiB.** `kind` and `formatVersion` are read first:
   - another kind is `NotACopy`;
   - a version above 1 is `NewerFormat`, before anything else is read and before any photo is handed on;
   - a version below 1, or a manifest format 1 can't read, is `Damaged`.
3. **`saga.json`, third, decoded strictly:** text that isn't UTF-8, a key twice in an object, or `"1"` for a number is
   `Damaged`. Its values go through format 1's table, then `SagaCopyRules.checked`. Every photo id must be a UUID, and
   `photoCount` must be the number of photos. All of this runs before any photo is handed on.
4. **The photos, in any order.** Each one's name is exactly `photos/<id>.jpg`, for an id `saga.json` names and no
   earlier entry had. It is stored, not deflated, and goes to `adopt` as it is read. `checksums.json` ends them.
5. **The end.** The copy is whole only when:
   - every photo has been read;
   - `checksums.json` equals the map computed while reading;
   - no entry follows it.

   A file cut inside its central directory still opens: all it holds arrived and matched.

What every entry gets:
- **The header is never trusted:** a declared size over the limit refuses the entry before it is read. The bytes are
  counted as they come, and one byte past the limit refuses it.
- **Names are compared exactly with the list above.** `..`, `/`, `\`, a NUL, another case, a directory or any other
  name is `Damaged`. On Android 14 and later the platform throws first for `..` and `/`, which comes to the same
  refusal.
- **A link can't exist:** only the central directory could mark one, and nothing is extracted.

What the reader throws:
- **`Incomplete` or `Damaged`:** a failure of the ZIP layer after it asked for bytes past the end of the input is
  `Incomplete`; any other is `Damaged`. Both get one calm message (ADR-0057 §8), but the tests tell them apart.
- **Unchanged:** an I/O error of the input itself, and whatever `adopt` throws, for 2.3b to map. Cancellation is
  checked between entries.

### 6. Errors
- **`SagaCopyError`** goes in `:application`, a sealed interface thrown in `SagaCopyException` (ADR-0087 §3).
- 2.3a brings `NotACopy`, `Incomplete`, `Damaged`, `NewerFormat` and `Failed`. 2.3b adds `NothingToCopy`,
  `Unreadable`, `NotEnoughSpace` and `MadeOnIPhone`, each with the code that throws it.

### 7. Where the code goes
- **2.3a:**
  - `SagaCopy` (the saga, the answered offers, when it was made) in `:domain`;
  - `SagaCopyError` in `:application`;
  - the writer, the reader, the format's constants and format 1's JSON in `:data`, package `app.dadsaga.data.sagacopy`,
    all `internal`.
- **2.3b:** the port (`SagaCopyFiles`) comes with its use cases and the class that owns the copy's file.
  - It writes to `cacheDir/SagaCopies/<uuid>/`, which no backup or device transfer carries.
  - The file is deleted as ADR-0057 §6 says.

### 8. Versions, and what freezes
- **Until the first Play production release,** format 1 changes in place (ADR-0083 §4). The fixture
  `android/data/src/test/resources/sagacopy/v1/copy.zip` is recorded again in the pull request that changes it.
- **From that release** format 1, its fixture and everything §2–§4 name are frozen. A change to what a copy holds or
  how is format 2, and format 1 is read forever (ADR-0057 §4).
- **What every later format keeps,** so an older app can say "update":
  - `mimetype` first, with the same type;
  - `manifest.json` second, at most 64 KiB, with `kind` and a whole-number `formatVersion`;
  - a ZIP `ZipInputStream` reads.
- **A test reads the committed Room schema:** every column is covered by format 1 or listed as not in a copy, as
  ADR-0057 §4's test does with `SchemaV1`.

### 9. Tests
- **`:data`'s JVM tests in `./gradlew check`:**
  - the Swift suites `SagaCopyDamagedFilesTests`, `SagaCopyLimitsTests` and `SagaCopyV1FixtureTests`, ported where
    they test the file;
  - Kotlin-only tests for the ZIP itself.
  - A hostile file is built by a test builder that writes correct checksums, so each test's file has one fault only.
- **`SagaCopyZipDeviceTests`:** instrumented, run by hand on the emulator before a pull request that changes the
  writer, the reader or the format, as ADR-0089 §6 runs the codec's.
  - Why: Android's `java.util.zip` isn't the JDK's.
  - They cover: a copy written and read back on the device, the fixture read, a `..` name, a cut file and a deflate
    bomb.

### 10. Privacy
- **Nothing the app handles changes in 2.3a:**
  - no library (`java.util.zip` and `MessageDigest` are the platform's, and kotlinx-serialization-json is listed);
  - nothing stored;
  - no permission or component.
- **The allow-list, `docs/play/data-safety.md` and both privacy pages** change with the pull request that first
  writes a copy's file or shares it.

## Rejected
- **`ZipFile` and the central directory:**
  - it needs a file it can seek in, so the picked file would be copied in first, at twice the space;
  - it trusts a directory that may disagree with the entries;
  - it reads ZIP64 past 4 GiB or 65,535 entries.

  It would find a cut file sooner, but a cut file changes nothing either way: 2.3b deletes what was adopted.
- **A ZIP library** (Commons Compress, zip4j): a dependency, and a line on the privacy pages, for what the platform
  does.
- **Deflated photos:** a JPEG doesn't shrink, and a deflated entry is where a bomb hides.
- **A cap on the whole copy** (§4).
- **The manifest first, with no marker:** JSON has no fixed bytes, so any ZIP and a DadSaga copy couldn't be told
  apart by their start.
- **iOS's seconds since 2001:** the two formats share nothing, and the text is exact and readable.
- **Extracting entries to files:** an entry's name would become a path.
- **`java.util.HexFormat`:** API 34. A small hex function of our own instead.

## For the owner
**The file's extension** (`android-plan.md` §7, question 3) isn't part of format 1: the reader never reads the name.
- Recommended: an extension of Android's own. iOS's importer then greys the file out, rather than calling it "not a
  complete copy", and a later "Open with DadSaga" can name it.
- It is decided in 2.3b, where the file is named.

## Deferred
- Opening a copy with DadSaga directly (ADR-0084, Deferred).
- Registering `application/vnd.dadsaga.android-copy+zip` with IANA; nothing needs it.

## Verification status
Built in 2.3a (2026-11-30). Google's pages read that day:
- https://developer.android.com/about/versions/14/behavior-changes-14 (zip path traversal)
- https://developer.android.com/reference/java/util/zip/ZipInputStream
- https://developer.android.com/reference/java/util/zip/ZipEntry
- https://developer.android.com/reference/java/security/MessageDigest
- https://developer.android.com/reference/java/util/HexFormat

Checked:
- on the JVM, in `check`: every refusal of §5 has its test; the writer's `mimetype` has no extra field and its bytes
  don't change with the time zone; the bomb test reads exactly one byte past the limit;
- on `spike36` (Android 16), by hand: `SagaCopyZipDeviceTests`, 5 of 5;
- in review, on the JVM: a `saga.json` of 5,000 entries (4 MB) goes through the strict parse in 30–85 ms.

Still to check: the same on the emulator.

## Consequences
- **A dad on Android keeps his saga in one file any unzip tool opens.** DadSaga takes it back only whole and
  unchanged, and refuses it calmly otherwise.
- **A hostile file can't make the phone write outside the photo store,** hold more than one entry's limit, its text
  decoded and one bounded JSON tree in memory, or inflate more than about 32 MiB.
- **A cut file is found where it was cut,** not before any entry. The photos adopted until then are deleted.
- **One more frozen file** from the first Play production release, and one more instrumented suite run by hand.
