# ADR-0088: Android's saga store: Room 3 on the bundled SQLite, one connection with every call one transaction, and a store that doesn't open refused, never replaced

**Status:** Accepted (2026-11-30; proposed 2026-11-30). The architect drafted it for Android PR 2.2a (`android-plan.md` §5, Phase 2: "Room
`DadSagaDatabase` v1, exported schema, one writer, `StoreConnection` → the calm screen, repositories; the privacy pages
and `data-safety.md`"). The plan is `android-2.2a-plan.md`, in the owner's planning notes, outside this repository. It
lands in two pull requests: 2.2a-i (the database, its connection and its schema) and 2.2a-ii (the five repositories).

It changes one accepted ADR, ADR-0084:
- **§4:** Room v1 is Room 3 (`androidx.room3`) on the bundled SQLite driver, with one connection and every repository
  call one transaction; its schema is §5's; a store that doesn't open is refused and never recreated (§4, §7).
- **§9:** `android-tests` also fails when the build leaves an exported Room schema that isn't committed (§6).

It writes for Android what ADR-0026 §1–§3, ADR-0048 §1 and §4, ADR-0060 §2 and ADR-0068 §1 and §3 decide for iOS. Those
stay as they are; iOS doesn't change.

## Context
- **What iOS does.** SwiftData's `SchemaV1` holds four records (ADR-0060 §2, ADR-0065 §5). `StoreConnection` opens the
  store on first use, off the main actor; if opening fails, that call throws, the next one tries again, and nothing is
  created, deleted or reset (ADR-0026 §1). One context and one serial executor are shared by every repository, so one
  write runs at a time and checks what it reads in its own turn (ADR-0068). Every write saves all or nothing
  (`saveAllOrNothing`, ADR-0048 §1). The root shows "We couldn't open your saga" for any error of its first read, and
  only "no profile" opens onboarding (ADR-0026 §1).
- **What Android has.** The ports, their doubles and the use cases are in `:application` (ADR-0087), and §8 there says
  what start over and the sweep ask of Room. ADR-0084 §4 asks for Room v1 with its exported schema committed, one
  writer, no destructive fallback and the calm screen. Android's store freezes with its first Play production release
  (ADR-0083 §4); until then it changes in place, as `SchemaV1` does until the first App Store release (ADR-0060 §2).
- **What Google documents** (read 2026-11-29 and 2026-11-30):
  - **Room 3.0** (`androidx.room3`, a new package, Maven group and artifacts) is stable since 3.0.0 (1 July 2026); 3.0.3
    is the latest stable (9 September 2026). It generates Kotlin only, needs KSP, needs a `SQLiteDriver`, has no
    SupportSQLite API, and its DAO functions are `suspend`. Its package is new "to prevent compatibility issues with
    existing Room 2.x implementations and for libraries with transitive dependencies to Room (for example,
    WorkManager)". Room 2.8.5 (9 September 2026) is 2.x's latest.
  - **Transactions:** `withWriteTransaction` acquires the WRITE connection and starts an IMMEDIATE transaction;
    `withReadTransaction` a READ connection and a DEFERRED one. "A `RoomDatabase` will have only one WRITE connection."
    A connection is confined to the coroutine that acquired it, and a call from that coroutine uses it.
  - **The pool:** `setSingleConnectionPool()` uses one connection for reading and writing; with
    `JournalMode.TRUNCATE` that is also the default. With `WRITE_AHEAD_LOGGING`, four readers and one writer.
  - **Migrations:** without a `Migration` or a `fallbackToDestructiveMigration…` call, a version Room can't reach
    "will throw an `IllegalStateException`". `allowDataLossOnRecovery` (3.1.0-alpha04) lets Room delete and recreate a
    corrupt file; its default, false, "rethrows the exception without attempting recovery".
  - **The framework driver deletes a corrupt store.** `AndroidSQLiteDriver.open` calls
    `SQLiteDatabase.openOrCreateDatabase(fileName, null)`; with no error handler `SQLiteDatabase` uses
    `DefaultDatabaseErrorHandler`, whose `onCorruption` deletes the database file (AOSP source).
  - **The bundled driver** (`androidx.sqlite:sqlite-bundled`, 2.7.1 stable, 9 September 2026) is SQLite compiled from
    source, "the exact same version of SQLite on your host machine, Android devices, and iOS devices". Its Android loader
    loads the library from the system properties `androidx.sqlite.driver.bundled.path` and `.name` when both are set,
    else `System.loadLibrary`. Its JVM artifact carries the host libraries under `natives/<os>_<arch>/`.
  - **Testing:** "We don't recommend Android local unit tests with Robolectric. Use local JVM tests using Room KMP
    instead", with `BundledSQLiteDriver`.
  - **The schema:** the Room Gradle plugin (`androidx.room3`) needs a `schemaDirectory`; its files "should be checked
    into the repository to be used for validation and auto-migrations".
  - **KSP:** from 2.3.0 its version "is no longer tied to the Kotlin compiler version"; 2.3.1 supports AGP 9's built-in
    Kotlin; 2.3.14 (13 November 2026) is the latest. AGP 9.0–9.5 constrain KSP's Gradle plugin to at least
    `2.2.10-2.0.2`; AGP 9.6 drops that constraint.
- **What ADR-0006 asks of a store:** nothing the dad recorded is lost by the app. Losing the whole saga to a silent new
  store is the worst way to break that (ADR-0048 §4).

## Decision

### 1. Libraries
- **Room 3.0.3** (`androidx.room3:room3-runtime`, `room3-compiler` through **KSP 2.3.14**, and the Room Gradle plugin
  `androidx.room3`), and **androidx.sqlite 2.7.1's bundled driver** (`androidx.sqlite:sqlite-bundled`).
- In `:data` only, through one convention plugin in `android/build-logic` (`dadsaga.room`). Every version is exact, in
  `android/gradle/libs.versions.toml`.

### 2. The driver: the bundled SQLite, in the app and in the tests
- `BundledSQLiteDriver`, never `AndroidSQLiteDriver`: the framework's error handler deletes a store it finds corrupt,
  which is the silent new store ADR-0048 §4 forbids.
- The tests run the same SQLite the phone runs (§8).

### 3. One connection, and every repository call one transaction (Android's ADR-0068)
- **`JournalMode.TRUNCATE` and `setSingleConnectionPool()`:** one connection, so one transaction at a time, reads
  included, as the Swift store's one queue runs one call at a time.
- **Every write is one `withWriteTransaction`**, and its checks read inside it, against the rows as stored:
  - no child left in the family, and the limit of four on adding (a family edit, bringing a child back);
  - one player per phone (`create`);
  - a child deleted for good only while removed;
  - a kept title never lower (`keep`, through `KeptStanding.keeping`);
  - a boss or a first recorded once (`addUnlessRecorded`);
  - an entry edited only while it exists (`update`).
- **A throw anywhere in the block rolls the whole write back** (Android's `saveAllOrNothing`, ADR-0048 §1). The checks
  throw the use cases' exceptions (ADR-0087 §8).
- **A read of more than one statement is one `withReadTransaction`**, so it never sees half a write.
- **A write that changes nothing writes nothing:** a row is updated only when a value in it differs, as the ports say
  (`ProgressRepository.update`).
- No `Mutex`, lock or dispatcher of our own around the database: Room's one writer connection is the queue. Room's
  query context is `Dispatchers.IO` (ADR-0087 §2). Nothing starts another coroutine inside a transaction.

### 4. `StoreConnection`: opened on first use, refused calmly, never replaced
- **It opens on the first call that needs the store,** under a `Mutex`, so two callers never open it twice:
  1. it creates the store's folder if it is missing;
  2. it builds the database with no `Context`, on the driver and the pool of §2–§3;
  3. it forces the open with one read, in which Room creates version 1, or checks the stored version and identity
     hash.
- **If any step throws,** it closes what it built, keeps nothing and throws the error unchanged; the next call tries
  again. It never calls `fallbackToDestructiveMigration…` or `allowDataLossOnRecovery`, and never deletes, renames or
  moves a file.
- **An open that has started finishes, and is kept,** even when its caller is cancelled (`NonCancellable`, as a write
  that has started finishes, ADR-0087 §4). Room 3.0.3's pool loses a connection it opened for a caller cancelled before
  it got it, and that connection would stay open on the file; the next call gets the database opened.
- **No reason kinds.** The Swift `StoreConnection` has none, and the calm screen has one message. Every repository
  member throws what the open threw. 2.5a's root shows the calm screen for any throw of its first read; only `null`
  opens onboarding. The root logs it.
- **The file** is `DadSaga.db` in the app's databases folder (`Context.getDatabasePath`), app-private and outside cloud
  backup (ADR-0084 §4). `AppContainer.kt` (2.5a) passes it.

### 5. The schema, version 1
| Table | Columns (all `NOT NULL` but where marked) | Keys |
|---|---|---|
| `profile` | `id`; `hero_class_id`; `skin_tone`; `hair`, `hair_color`, `beard`, `glasses`; `has_partner`; `held_title_id` (null: none kept); `seen_title_id` (null: none closed) | `id` |
| `child` | `id`; `name`; `birth_day` (null: not born yet); `gender`; `skin_tone`; `position`; `is_removed` | `id` |
| `event` | `id`; `author_id`; `kind`; `content_id`; `child_id`; `date_second`, `date_nano`; `note` (null: none) | `id` |
| `event_photo` | `event_id`; `position`; `photo_id` | (`event_id`, `position`); `event_id` references `event(id)` on delete cascade; `photo_id` unique |
| `outfit` | `skill`; `choice` (`hidden` or `item:<id>`; an automatic slot has no row) | `skill` |

- **Ids are Swift's uppercase `uuidString`,** as `TEXT`, written through `:domain`'s `uuidString` and read through
  `uuidOrNull`; an id that doesn't read is a damaged row, and the read throws. Orders compare these strings, as Swift
  compares `uuidString`s, never `UUID.compareTo` (the children by `position`, then `id`; the entries by date, then
  `id`).
- **An entry's date is two integers,** the epoch second and the nanosecond, so the `Instant` written is the one read,
  and the order is the date's.
- **A birth day is `yyyy-MM-dd`, or null while the child is not born yet.** A text that isn't a day the Gregorian
  calendar has is a damaged row, and the read throws, as Swift's partly filled day columns do.
- **Values are the strings the Domain names** (`rawValue`s, `quest`, `boss`, `first`). An unknown one reads as Swift
  reads it: an entry of an unknown kind is left out of `fetchEvents` and kept everywhere else; an unknown look part is
  the standard one for the skin tone; an unknown gender or skin tone is the default; an unknown outfit row is automatic.
- **An entry's photos are rows of their own,** in the dad's order. A photo id is one entry's: the deletion paths delete
  an entry's files.
- **What only sync needs isn't stored** (ADR-0084 §8): no history, no `sync` author, no tombstones, no `Sync.store`, no
  `gone` marker, no `childMap`. A primary key gives each id one row, as `#Unique` does on iOS. **What the ports carry
  is stored:** the profile id, each entry's author and each child's removed mark (ADR-0065 §3–§5, ADR-0067).

### 6. The exported schema, committed
- `exportSchema = true`. The Room Gradle plugin writes `android/data/schemas/`, and the file is committed.
- **Version 1 changes in place until Android's first Play production release** (ADR-0083 §4). The pull request says
  so, and devices running `develop` uninstall DadSaga before installing (as ADR-0060 §6).
- **`android-tests` fails when the build leaves that folder different from the commit:** an entity changed without its
  schema.
- **After that release,** a change to a stored column is a new version with a `Migration` and a test that opens the
  previous version, never a destructive fallback.

### 7. A store that doesn't open is refused, untouched
A file that isn't a database, a newer version, or version 1 with another identity hash (a phone running an earlier
`develop` build) makes the open throw. The file stays byte for byte, and the app stops at the calm screen.

### 8. Tests on the host JVM, over the same SQLite
- **`:data`'s unit tests, JUnit 5, in `./gradlew check`,** on `ubuntu-latest` and on the Mac. No Robolectric: Google
  advises against it for Room, it would run the framework's SQLite, and it runs JUnit 4. No instrumented test for a core
  check.
- **The Android classes as shipped,** with the host build of the same SQLite: `dadsaga.room` takes the host's library
  from `sqlite-bundled-jvm` and passes it to the driver's two path properties. If Room's Android runtime calls an
  Android API on the host, the unit tests take Room's and the driver's JVM variants instead. If neither runs, this
  decision comes back before the pull request.
- **A failed write is made by the test,** never by a seam in the code: a SQL trigger that raises on the write's last
  statement, so the rollback of the statements before it is what is checked.

### 9. The merged manifest stays empty
Room declares a `MultiInstanceInvalidationService`. Nothing enables multi-instance invalidation, so `:app`'s manifest
removes it (`tools:node="remove"`) and the allow-list stays empty. Every other library adds no manifest entry.

## Rejected
- **Room 2.8.x.** Room 3 is where Room goes, coroutine-only and driver-only as this store would be anyway. WorkManager
  (3.1a) will bring Room 2.x for its own database; the two don't meet (Consequences).
- **The framework driver** (§2).
- **Write-ahead logging.** Its readers are of no use with one writer and a few hundred rows, and a refused open would
  already have switched the file's header to WAL.
- **A `Mutex` or a single-thread dispatcher around Room.** Room's one writer connection already orders the writes; a
  lock of ours would be a second order to keep in step.
- **`clearAllTables()` for start over.** It vacuums after its deletes, outside the write; `eraseAll` deletes the five
  tables in one transaction of its own (ADR-0087 §8).
- **A date in one integer of milliseconds** (it would change the `Instant` the store is given) **or ISO text** (it
  doesn't sort as the date). **Ids as blobs, or ordered by `UUID.compareTo`** (the UUID traps in ADR-0084, Context).
- **Robolectric, or instrumented tests, for the store** (§8). **A KMP or JVM module for the store:** KMP for Android
  alone is rejected by ADR-0084, and a JVM module would ship JVM-compiled Room code on Room's Android runtime.
- **A destructive fallback in debug builds**, or a reset on the calm screen: the same rule as ADR-0060 (Rejected).
- **A reason kind on `StoreConnection`** (§4).

## Verification status
Read on 2026-11-29 and 2026-11-30:
- Room 3's release notes, `RoomDatabase` and `RoomDatabase.Builder` references, and Room 2's release notes:
  https://developer.android.com/jetpack/androidx/releases/room3,
  https://developer.android.com/reference/kotlin/androidx/room3/RoomDatabase,
  https://developer.android.com/reference/kotlin/androidx/room3/RoomDatabase.Builder,
  https://developer.android.com/jetpack/androidx/releases/room
- androidx.sqlite's release notes: https://developer.android.com/jetpack/androidx/releases/sqlite
- Room's testing page: https://developer.android.com/training/data-storage/room/testing-db
- `DefaultDatabaseErrorHandler`, its reference and its AOSP source; `AndroidSQLiteDriver` and the bundled driver's
  `NativeLibraryLoader` (Android and JVM) in androidx's source.
- KSP's releases (2.3.0, 2.3.14) and AGP's built-in Kotlin and 9.6 notes:
  https://github.com/google/ksp/releases, https://developer.android.com/build/migrate-to-built-in-kotlin,
  https://developer.android.com/build/releases/agp-9-6-0-release-notes

Built in 2.2a-i (2026-11-30): `./gradlew check` is green with `StoreVersioningTests`' two ported tests and six
Kotlin-only ones, and `HostSqliteTests`.
- The refused opens leave no connection open, counted through a test driver that wraps the bundled one. Room closes
  the connection of an open that throws itself; `StoreConnection` closes the `RoomDatabase` it built, on
  `Dispatchers.IO`.
- Without `NonCancellable` around the open, the cancellation test leaves one connection open on the file (Room's pool,
  above).
- KSP 2.3.14 and the Room plugin run under AGP 9.5.3's built-in Kotlin; `Room.databaseBuilder<DadSagaDatabase>(name)`
  needs no `Context` and no `@ConstructedBy`. ktlint and detekt don't read KSP's output.
- The schema is `android/data/schemas/app.dadsaga.data.persistence.DadSagaDatabase/1.json`.
- The tests' SQLite came by §8's first way: the driver's Android classes, with `sqlite-bundled-jvm`'s host library
  (`linux_x64`, `linux_arm64` or `osx_arm64`; the jar has no Intel Mac build), found when the tests run, so a build
  that runs none works on any machine. Two checks in `check` fail when a resolved `androidx.sqlite` artifact isn't at
  the catalog's version: `:data:checkSqliteVersionDebug` on the tests' classpath (also before the tests) and
  `:app:checkSqliteVersion` on what the release build ships. androidx moves the group together, so a library that needs
  a newer SQLite fails them until the catalog follows (checked with the catalog at 2.7.0, and with another module asking
  for 2.8.0-alpha04).
- With `fallbackToDestructiveMigration(true)` added, the newer-version test fails (the store is wiped); the
  other-identity test still passes, because Room refuses a version 1 store with another identity hash whatever the
  fallback. The fallback was then taken out.
- The release build's merged manifest is empty: Room 3's `MultiInstanceInvalidationService` is removed in `:app`
  (lint's `MissingClass` is ignored on that line, since Room is `:data`'s dependency).
- In a local release build, `libsqliteJni.so` is 16 KB-aligned in all four ABIs (`zipalign -c -P 16`, and every `LOAD`
  segment at `2**14`). ADR-0084 §9's `android-release-build` job doesn't exist yet: until it does, a change to
  `androidx.sqlite` or Room repeats this check by hand.

Built in 2.2a-ii (2026-11-30): `./gradlew check` is green with 65 of the Swift store tests ported (`LocalStoreTests`,
`StoreVersioningTests`, `ChangedColumnsTests` with its beard test at row level, `FailedSaveTests`, `TitlesStoreTests`,
`StoredBirthDayTests`, `OrphanPhotoSweepTests`' store test, and `RemovedChildTests`' seven that copy nothing) and six
Kotlin-only ones. Not ported: `unknownFolderThrows` (no App Group), the name and birth-day column lists (Room writes
whole rows), the sweep over files (2.2b), and `RemovedChildTests`' two that copy the saga again and the restore
preview's child names (2.3b). The committed schema didn't change: DAOs don't move the identity hash.
- A failed write is made by a SQL trigger that refuses one statement. In a write of several statements it refuses a
  later one, so what is tested is the rollback; a write of one statement shows the throw and the rows unchanged.
  `failedEraseKeepsTheSaga` fails with `eraseAll`'s deletes taken out of `withWriteTransaction` (checked).
- The two-removals test fails, two children removed at once with none left, when the family's no-child check is read
  in a transaction of its own before the write (with a `yield` between them, so the race shows in 50 runs), and passes
  with the check back in the write (checked).
- Room turns foreign keys on: an entry's photo rows go with it by the cascade, and a delete the cascade makes fires the
  photo rows' triggers.
- Swift's column-level change lists are row-level here: Room writes whole rows, and a write of equal values runs no
  statement.

## Consequences
- **On Android, a saga that can't be opened stays on the phone** and the app says so calmly; nothing recreates it.
  A phone running an earlier `develop` build stops at that screen until DadSaga is uninstalled.
- **Every rule a write keeps holds whatever runs at the same moment,** and a write that fails leaves nothing behind.
- The store's calls run one at a time. A screen's read can wait for a write of a few rows.
- **The app carries SQLite's own library,** about a megabyte per ABI.
- **The app carries Room 3 and, from 3.1a, WorkManager's Room 2.x:** two Room runtimes, each with its own database.
  Both privacy pages and `docs/play/data-safety.md` list both then.
- **Android's schema has a committed file** that changes in place until the first Play production release and is then
  migrated, as `SchemaV1` is on iOS.
- `reviewer-android` reads 2.2a's repositories against §3 and ADR-0087 §8.
