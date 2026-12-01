# Play Console: Data safety

The answers DadSaga for Android gives in the Play Console's Data safety form, and the reasons for them. It is one of
Android's two privacy declarations; the other is `android/app/manifest-allowlist.txt` (ADR-0083 §7, ADR-0084 §6).

**Status:** version 6, with Android PR 2.4a-i (Compose and the theme). Nothing is published: there is no Play listing
yet, and these answers apply from Android 1.0.

A pull request that changes what the Android app stores, asks for or links changes this file, the allow-list and both
privacy pages (`web/privacy`, `web/el/privacy`) together, and adds a row to the log below.

## The answers
| Question in the form | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Data collected | None |
| Data shared | None |
| Is all of the user data collected by your app encrypted in transit? | Not asked: nothing is collected |
| Do you provide a way for users to request that their data is deleted? | Not asked: nothing is collected |
| Privacy policy | `https://dadsaga.app/privacy/` |

The form is required of every app, even one that collects nothing, and it needs the privacy-policy link.

## Why "No" holds
Google's definitions, as read on 2026-11-28 (ADR-0084, Context):
- "Collect" means sending data off the device. Data processed only on the device isn't disclosed.
- A transfer the user starts himself isn't sharing.

What keeps the answer true, and where it is checked:
- **No internet permission.** `:app:checkMergedManifest` fails the build if the release build's merged manifest asks
  for `android.permission.INTERNET`, whichever library brought it.
- **No Google Play services, Firebase, ML Kit or Play Core.** The same task fails on any manifest entry named under
  `com.google.android.gms`, `com.google.firebase`, `com.google.mlkit` or `com.google.android.play.core`.
- **Nothing new without a decision.** Every permission, component, package query, start-up initializer and system
  library in the merged manifest must have a line in `android/app/manifest-allowlist.txt`.
- **No cloud backup.** `data_extraction_rules.xml` excludes every domain from `<cloud-backup>`. The same task checks
  that it does, that the manifest names that file, that no other file of that name in the sources replaces it and
  that there is no backup agent. Device-to-device transfer is left as the system does it and isn't promised; it is a
  transfer the user starts, between his own phones.

All of it runs in `android-tests`, on every pull request and push; `develop` requires it from the merge of PR 1.1.

## What the app handles today
| | |
|---|---|
| Stored on the device | The saga's database, `DadSaga.db` in the app's private databases folder (with Room's lock file `DadSaga.db.lck`, and SQLite's `DadSaga.db-journal`, which holds data only while a write runs, or until the next open after an interrupted one, and is empty otherwise), made the first time the app opens it; no screen does yet, so nothing is stored. From Android 1.0 it holds the hero and his look, the children (removed ones until deleted for good), the partner answer, every entry with its date, note and photo ids, the wardrobe, the titles kept, and the random ids that tell them apart. Only DadSaga can open it; cloud backup excludes it (`data_extraction_rules.xml`, the `database` domain). The cards ship inside the app, as files of the app itself, and are read-only. The photos of entries, from Android 1.0: JPEG files in the app's private files folder (`MomentPhotos/<id>.jpg`), each a copy the app makes of a photo the dad picks or takes: upright, at most 2048 pixels on its longest side, with none of the original's metadata (no location, no camera details). A save writes `<id>.jpg.part` and renames it into place. The preferences, from Android 1.0: the appearance (Automatic, Light or Dark) and whether haptics are on, in `datastore/preferences.preferences_pb` in the same folder (with DataStore's `preferences.preferences_pb.tmp`, which holds a save while it is written and is then renamed into place). Start over deletes the photo folder and keeps the preferences. Cloud backup excludes both (`data_extraction_rules.xml`, the `file` domain). No screen saves either yet, so nothing is stored. A copy of the saga, from Android 1.0, only when the dad asks for one: one ZIP file, `cache/SagaCopies/<id>/DadSaga <date>.dadsaga-android` in the app's private cache, holding the hero and his look, the children (removed ones until deleted for good), the partner answer, every entry with its note and photos, the wardrobe and the titles kept, with a SHA-256 checksum of each part. It has no password. Cloud backup and device transfer leave the cache out. It stays there, also after he saves or shares it through Android's share sheet (from 2.9b), and is deleted when he makes another, after an import (from 2.9b) or at the next start (from 2.5a); Android may delete it sooner when space is low. Importing reads only the file he picks, straight from where it is, keeps its photos as they are under new ids in `MomentPhotos`, and replaces the saga. No screen makes or imports one yet. |
| Permissions | None. `androidx.core`'s own signature permission, `app.dadsaga.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, which it uses only below API 33, is removed in `:app`'s manifest (ADR-0092 §2) |
| Components (activities, services, receivers, providers) | `androidx.startup`'s `InitializationProvider`, not exported, which runs two libraries' start-up code in the app's own process: lifecycle-process's `ProcessLifecycleInitializer` (follows the app's own activities) and the profile installer's `ProfileInstallerInitializer` (copies the app's compiled-code profile from the APK to Android's runtime, on the phone; it says nothing about the user). Removed in `:app`'s manifest: emoji2's `EmojiCompatInitializer`, which would ask another app, usually Google Play services, for an emoji font; the profile installer's exported `ProfileInstallReceiver`, for benchmarks and `adb`; and Room's `MultiInstanceInvalidationService` (ADR-0088 §9, ADR-0092 §2). Shared libraries: the phone's own `androidx.window.extensions` and `androidx.window.sidecar`, both optional (`required="false"`). The debug build's showcase activity is never in the release build |
| Libraries in the app | The Kotlin standard library (`kotlin-stdlib`, with JetBrains' `annotations`), which the build adds to every Kotlin app. It stores and sends nothing. `kotlinx-serialization-json` with its `kotlinx-serialization-core` (JetBrains, Apache-2.0), which parses the bundled cards on the device, and writes and reads the text of a copy of the saga: no permission, no manifest entry and no network code. `kotlinx-coroutines-core` (JetBrains, Apache-2.0), which the app's own code runs on and which handles no data of its own, with `kotlinx-coroutines-android`: no permission, no manifest entry and no network code. Room 3.0.3 (`androidx.room3:room3-runtime` with `room3-common`, Google, Apache-2.0) and androidx.sqlite 2.7.1 (`sqlite`, `sqlite-bundled`, `sqlite-async`, `sqlite-framework`, Google, Apache-2.0), which keep the saga in a SQLite database in the app's private storage, with SQLite's own native library: no permission, no component (Room's one service is removed) and no network code. They bring `androidx.annotation`, `annotation-experimental`, `androidx.collection` and `jspecify`, which are annotations and collections: no data, no manifest entry. DataStore 1.3.0 (`androidx.datastore:datastore-preferences-core` with `datastore-core`, `datastore-core-okio`, `datastore-preferences-proto` and `datastore-preferences-external-protobuf`, Google, Apache-2.0), which keeps the two preferences in one small file in the app's private storage, with a small native library for files shared between processes, which the app doesn't use: no permission, no component and no network code. It brings Okio 3.17.0 (`com.squareup.okio:okio`, Square, Apache-2.0), which DataStore links and the app's file path doesn't use (it opens no connection); atomicfu 0.28.0 (JetBrains, Apache-2.0), atomic counters; and `androidx.tracing` 2.0.1 (Google, Apache-2.0), markers for the system's trace tool, which record nothing unless a developer traces the app. The photos use only Android's own image classes (`ImageDecoder`, `BitmapFactory`, `Bitmap`), no library. The copy of the saga uses the platform's `java.util.zip`, `MessageDigest` and `ContentResolver`, and `kotlinx-serialization-json` for its text: no new library. Jetpack Compose 1.13.0 (`androidx.compose.ui`, `foundation`, `animation`, `runtime` and `material:material-ripple`) and Material 3 1.5.0 (`androidx.compose.material3`, with `material3-ripple`), from the Compose BOM 2026.11.01 (Google, Apache-2.0), which draw the screens on the device. They bring `androidx.activity` 1.8.2 with `activity-compose`, `core` 1.19.0 with `core-ktx` and `core-viewtree`, `lifecycle` 2.10.0 (`common`, `runtime`, `process`, `viewmodel`, `livedata-core`, `savedstate` and their Compose and `ktx` parts), `savedstate` 1.5.0, `emoji2` 1.7.0 (configured to load no font: its initializer is removed), `startup-runtime` 1.1.1, `profileinstaller` 1.4.0, `window` 1.5.0, `autofill` 1.0.0, `navigationevent` 1.1.0, `customview-poolingcontainer` 1.0.0, `graphics-path` 1.1.0, `graphics-shapes` 1.0.1, `arch.core` 2.2.0, `concurrent-futures` 1.1.0, `interpolator` 1.0.0, `versionedparcelable` 1.1.1 and Guava's `listenablefuture` 1.0, an empty marker artifact (all Apache-2.0): each draws or supports the screens and stores and sends nothing; their manifest entries are the components above |
| Sent off the device | Nothing |

The libraries are what `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` lists, as read on
2026-12-01.

## Log
| PR | What changed | Allow-list | Privacy pages |
|---|---|---|---|
| 1.1, the skeleton | This file; the manifest check; cloud backup off | Empty | Not changed: the app stores nothing, asks for no permission and has no component; its one library is the Kotlin standard library, which handles no data. The Android section of both pages arrives with the first PR that adds a stored field, a library of its own, a permission or a component, saying from which version it applies |
| 1.2b, the content | The cards packaged as read-only files of the app; `kotlinx-serialization-json` 1.13.0 with `kotlinx-serialization-core`, which parses them | Empty: the library is a jar with no manifest | Both changed: a section "DadSaga for Android" that separates what holds from Android 1.0 from what today's build does, and promises 1.0's stored data before it reaches Google Play. Before 1.0: what 1.0 stores, its export through the share sheet, and Play's crash reports (Android vitals), as the iPhone part has "Information from Apple" |
| 2.1a, the recording use cases | `kotlinx-coroutines-core` 1.11.0, so that a save that has started finishes (ADR-0087) | Empty: a jar with no manifest | Both changed: the Android section names two libraries |
| 2.2a-i, the saga's database | Room 3.0.3 and androidx.sqlite 2.7.1 with the bundled SQLite; the database file in the app's private storage, out of cloud backup; nothing opens it yet (ADR-0088) | Empty: Room's service is removed in `:app`'s manifest | Both changed: what the database holds from Android 1.0, where it lives, that only DadSaga opens it, and the two libraries |
| 2.2b, the photo files and the preferences | The photos as JPEG files in `filesDir/MomentPhotos` and the preferences in DataStore 1.3.0, both in the app's private storage, out of cloud backup; nothing saves either yet (ADR-0089) | Empty: DataStore and its libraries add no manifest entry | Both changed: the photos (copies, at most 2048 px, without the original's location) and the two preferences from Android 1.0, start over keeping the preferences, and DataStore |
| 2.3b, a copy made and restored | The copy's file in the app's cache, and reading the file the dad picks, with the platform's own ZIP, checksum and file classes and the `kotlinx-serialization-json` already listed; nothing makes or imports one yet (ADR-0091) | Empty: no component; the `FileProvider` that shares the file comes with 2.9b | Both changed: export and import from Android 1.0, what the file holds, that it has no password, where it waits and when it is deleted, that an iPhone's copy doesn't cross; kotlinx.serialization described as writing and reading the copy's text too |
| 2.4a-i, Compose and the theme | Jetpack Compose 1.13.0 and Material 3 1.5.0 from the Compose BOM, with the AndroidX libraries they bring; the theme; a showcase in the debug build only (ADR-0092) | Five lines: the `androidx.startup` provider, the lifecycle-process and profile-installer initializers, and the phone's two optional window libraries; emoji2's initializer, the profile installer's exported receiver and `core`'s own permission removed. `ManifestRules` also lists initializers and `<uses-library>` from now on | Both changed: the screens drawn with Compose and Material 3, which store and send nothing; the two start-up libraries, which say nothing about the dad; the emoji-font request to another app turned off |

## To check in the Console
When the listing is created: that the form's questions still read as above, and that an app declaring no collected data
is asked nothing more.
