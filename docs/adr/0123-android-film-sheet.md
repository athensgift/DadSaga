# ADR-0123: Android's film sheet: one sheet the root hosts, the platform's `MediaPlayer` on a `TextureView`, sharing through the sharesheet and a `FileProvider`, saving to `Movies/` with `MediaStore`, films discarded at launch and on leaving, a film stopped when the app leaves

**Status:** Proposed (2026-12-11, with Phase 4.4b, the last film PR). It changes (Swift's behaviour is untouched):
- **ADR-0084** §7 (Film: "it stops when the app leaves the screen" gets its mechanism, §8, and "never stored" gets the one
  exception the dad starts, §6).
- **ADR-0037** §4 and §5, on Android only: the film is shared through the sharesheet and saved by the app (§5, §6), its
  file is in `cacheDir/SagaFilms` (as ADR-0122 §3 has it), swiping the sheet down is vetoed while it is made, and
  the offer's words say "phone" (§9).
- **ADR-0103** §3 (the app's one `FileProvider` is no longer the camera's alone: its class, authority and paths file
  are renamed, §5).
- **ADR-0096** §7 (the start-up clean-up also deletes the films; the root hosts the film sheet, §1, §7).
- **ADR-0105** §8 and **ADR-0122** §7, §9 ("Make a film" and the film's screens, left to 4.4b, are built here; the
  privacy pages are decided in §10).
- **ADR-0111** §8 (a film offer comes before the weekly reminder's, as iOS's does) and **ADR-0113** (a link closes the
  film sheet, §1).

## Context
- 4.4a made a `SagaFilm` into a file with no screen (ADR-0122). 4.4b is iOS's `Presentation/SagaFilm` (the sheet, its
  view model and state, the player, the music row and its previewer, the setup builder), home's offer and the
  timeline's "Make a film" (ADR-0037 §4 to §6, ADR-0046), so that an Android dad can make, watch, share and save his
  Saga film.
- **minSdk is 33** (`android/build-logic`, `MIN_SDK`). Apple's `ShareLink` with `SentTransferredFile` gives each
  receiver the system's own copy; Android has no such thing, a shared file is read by the receiver from our provider.
- **iOS stops a film when the app leaves** because it may not draw in the background (ADR-0036 §10). Android may,
  while the process lives, but a process with no foreground component is cached and may be frozen or killed at any
  moment, and a screen lock stops the Activity. ADR-0084 §7 already says the film "stops when the app leaves the
  screen".
- Home and the timeline both open the sheet. A rotation recreates `MainActivity` (it has no `configChanges`), and a film
  takes about its own length to make, so the sheet's view model must outlive the Activity.
- No new library, permission or component is wanted: the allow-list and `docs/play/data-safety.md` change with each
  (ADR-0083 §7).

## Decision

### 1. One sheet, hosted by the root, opened through `SagaFilmOpening`
- `SagaFilmSheetHost` (`:presentation`, `film`), one per process like `HomeChoice`, owns the sheet that is open: a
  `StateFlow<SagaFilmSheet?>` of the view model and an id, and a `ViewModelSession` (ADR-0097 §5) of its own, ended
  when the sheet has gone. `open(request)` ends an earlier sheet first, as iOS closes the one still sliding away.
  `close()` runs in the container's process scope, never in the screen's, and ends the session once the view model's
  `close()` has returned.
- Home and the timeline take a `SagaFilmOpening` (`fun interface`: `open(request: SagaFilmRequest)`), which the host
  implements. Neither knows the sheet. `RootScreen` draws it over the tabs, so a tab change never moves it.
- `SagaFilmRequest(childID: UUID?, period: SagaPeriod?)`, iOS's, is the one thing home and the timeline hand over.
- A link that arrives (ADR-0113) closes the sheet, as iOS's sheets close; a start over or an import (`onSagaGone`)
  closes it too.
- `SagaFilmViewModel` is an AndroidX `ViewModel` with one `StateFlow<SagaFilmViewState>` and iOS's members
  (`onAppear`, `reload`, `selectChild`, `selectPeriod`, `selectFormat`, `setShowsDates`, `selectMusic`,
  `listenToMusic`, `stopMusic`, `makeFilm(reduceMotion)`, `cancel`, `appWentToBackground`, `makeAnother`, `close`),
  with iOS's generation counters, save queue and 3-second grace after a failure. It holds `SagaFilmUseCases`,
  `SagaFilmRendering` (ADR-0122), `SagaMusicPreviewing` (§4) and `SagaFilmSaving` (§6), and knows no `Canvas`,
  `MediaPlayer` or `MediaStore`.

### 2. The state machine is iOS's, with one addition
`Loading`, `Unavailable(notice)`, `Ready(setup)`, `Making(making)`, `Made(made)`, moving as iOS's `SagaFilmViewModel`.
The words are `LocalizedText`; the percentage and the player's times are formatted where drawn, with the language's
`NumberFormat` and `DateUtils.formatElapsedTime`, so no `LocalizedText` variant joins the resolver.
**The addition:** `Made.save` (`Idle`, `Saving`, `Saved`, `Failed(message)`), which iOS's system sheet has no need of.
`makeAnother` and `close` end a save under way (§6). No state, text or count says what the dad didn't do (ADR-0006):
an empty period says "Photos and moments you capture will show up here as a film."

### 3. The player is the platform's: `MediaPlayer` on a `TextureView`, controls in Compose, no library
- The film is H.264 and AAC in MP4, written by this app's own encoder (ADR-0118, ADR-0119) for one phone's codecs. The
  platform plays it. Media3 would bring a library (an allow-list and Data safety line, about a megabyte of code) for
  adaptive streaming, DRM and playlists, none of which a local file needs.
- `TextureView`, not `SurfaceView` or `VideoView` (both draw into a separate window): the film sits in a
  `ModalBottomSheet` that slides and is clipped to the tile's corners, which a hole in the window does not follow.
- `SagaFilmPlayerState` owns one `MediaPlayer` on the main thread (`MediaPlayer` is not thread-safe, and its callbacks
  need a looper), prepared with `prepareAsync`, released in `onDispose` and on `ON_STOP`. It plays at once, as iOS's
  player does; a play button and a `Slider` for the position are Compose, as is the time ("0:32 of 1:31"), each with
  TalkBack's own words. The film's size follows `SagaFilmPlayerLayout.filmSize`, iOS's `filmSize` without the fold
  (ADR-0084 §5), tested on the JVM.
- Audio: `AudioAttributes` `USAGE_MEDIA` and `CONTENT_TYPE_MOVIE`, and the player asks for audio focus itself
  (`MediaPlayer` doesn't). Android has no silent switch; the media volume decides, as it does for every video.
- A `MediaPlayer` that fails says calmly that the film can't be played here and leaves Share and Save on screen.
- Position and play state are kept through a rotation with `rememberSaveable`, so a turned phone doesn't restart it.

### 4. The music preview: `MediaPlayer` over the bundled asset
- `SagaMusicPreviewing.play(track: Soundtrack, seconds: Double)`, iOS's, returns once it has played or as soon as its
  coroutine is cancelled, with the sound stopped. `MediaPlayerMusicPreviewer(context, source: (Soundtrack) ->
  MusicSource)` opens `MusicSource.open()` (`BundledMusic.source`, ADR-0121 §4), gives `setDataSource(fd, offset,
  length)` and closes the descriptor, plays the first 20 seconds and fades the last 1.5 by `setVolume` steps, which
  `MediaPlayer` has no call for. Audio focus is asked for as `AUDIOFOCUS_GAIN_TRANSIENT`: when it is refused (a call)
  the preview returns at once and the button offers listening again, as iOS's; when it is given back, the other app
  goes on, which iOS's preview can't do.
- One preview at a time, started and stopped by the view model as iOS's; nothing plays until the dad taps the button.

### 5. Sharing: the sharesheet over a `FileProvider` Uri
- `Intent.ACTION_SEND`, type `video/mp4`, `EXTRA_STREAM` the Uri of the film, `EXTRA_TITLE` its name, the same Uri as
  `ClipData` and `FLAG_GRANT_READ_URI_PERMISSION`, through `Intent.createChooser`. The grant lasts while the receiving
  Activity's stack is active (the `FileProvider` documentation), per Uri: the provider stays `exported="false"`.
- **One provider, not a second:** `CameraShotProvider` becomes `SharedFileProvider`, authority
  `${applicationId}.files`, paths `res/xml/shared_files.xml` with two `cache-path` entries, `CameraShots/` and
  `SagaFilms/`. The allow-list line changes its class name, and no component is added. The camera's and the film's
  folders are each the only files it can name.
- `SagaFilmShareIntent.make(context, file, title)` builds the chooser; the view starts it through
  `SagaFilmActions.share`, so the sheet's tests pass a recorder, and the intent's own test reads what it built.

### 6. Saving: `MediaStore.Video` in `Movies/DadSaga`, no permission
- `MediaStoreFilmSaver` inserts a row with `DISPLAY_NAME` (the film's name), `MIME_TYPE` `video/mp4`, `RELATIVE_PATH`
  `Movies/DadSaga` and `IS_PENDING` 1, copies the file into `openOutputStream` on `Dispatchers.IO`, then sets
  `IS_PENDING` 0. A failure or a cancel deletes the row, in `NonCancellable`, so no half film is left; a full disk
  (the disk-full test `:filmkit` already has) says there isn't enough room.
- **No permission, at minSdk 33:** from Android 10 no storage permission is needed to add or change "media files that
  your app owns", and the app only inserts. `WRITE_EXTERNAL_STORAGE` is for Android 9 and below, which the app doesn't
  run on. `Movies` is a top-level directory `MediaStore.Video` accepts (`DCIM`, `Movies` and `Pictures` are; a path
  outside them is rejected). `Movies/DadSaga` also makes a "DadSaga" album in the gallery.
- The button is "Save to gallery", beside "Share"; the result is said on the sheet ("Saved to your gallery.", or why
  not), never by a toast. A film saved is outside the app and deleted with nothing the app does (the privacy pages
  already say this, §10).

### 7. When films are discarded
- At launch: `AppContainer.startOnce` also calls `discardFilms()`, once per process (iOS does it at launch too), which
  catches what a killed process left. Never from an Activity's creation after a rotation.
- Before each film (the renderer does, ADR-0122 §3), on "Make another", and when the sheet has gone: `close()` stops
  the film, waits for it, then discards. Never when the sheet merely disappears from under the chooser: the film
  being shared is still there.
- The film is deleted on closing even though a receiver may read it later: the same rule as iOS's and what both
  privacy pages say. If a receiver is found that reads late (§12), the film stays until the next launch or film, and
  the pages' "deleted when you close them" changes with it.

### 8. The process stopping mid-film
- **A film stops when the app leaves the screen**, as ADR-0084 §7 says and iOS's does: `ProcessLifecycleOwner`'s
  `ON_STOP`, which the container already observes for the weekly notes (ADR-0111 §6), calls
  `SagaFilmSheetHost.appWentToBackground()`. The platform dispatches it after a delay that survives a rotation
  (documented), so a turned phone doesn't stop the film; a screen lock does, and the sheet keeps the screen on while it
  makes (`View.keepScreenOn`, no `WAKE_LOCK`), as iOS's does.
- The sheet then shows the choices with "The film stopped when you left DadSaga." and "Make it again". A film that
  failed up to 3 seconds before the event gets the same words (iOS's grace, more needed here: the event is delayed).
- **No foreground service:** it needs a permission, a notification and a Play declaration, for a film that takes its
  own length. A dad who leaves loses his film as an iOS dad does; the owner may ask for more later.
- **A process killed anyway** leaves a partial file in the cache and no sheet: nothing is restored, and the file goes
  at the next launch (§7).
- Swiping the sheet down, the scrim and Back are vetoed while it makes (iOS's `interactiveDismissDisabled`), through
  the same sheet state `GuardedSheet` uses (ADR-0105 §4); Close and Cancel stop it.

### 9. The offer and the timeline's button
- **Home:** `HomeViewState.Loaded.sagaOffer` (`SagaFilmOffer`: title, "child · period", message, "Make the film", "Not
  now", the occasion, the request), made from `HomeOverview.sagaOffer` (already read, ADR-0037 §5), hidden for an
  occasion answered this run. Order: title card, film offer, then the weekly reminder's, which waits (ADR-0037 §5, iOS).
  Either answer is stored first (`AnswerSagaOfferUseCase`); "Make the film" then opens the sheet. No word about time, no
  count, no badge (ADR-0006).
- **Timeline:** `TimelineContent.filmTitle` ("Make a film", `null` when the timeline shows no entry) and
  `TimelineActions.makeFilm()`, which opens the film for the child the timeline is filtered to or the first child. The
  button sits with the title and goes under it at large font sizes.

### 10. Declarations
- **Manifest and allow-list:** no permission, component or library is added. The provider's line is renamed.
- **`docs/play/data-safety.md` v22:** the answers stay "No"; the log row says the film is shared by a transfer the dad
  starts and saved to `Movies/` on his tap, with no permission.
- **Privacy pages:** unchanged. They already cover films on both phones ("the app finds faces, never whose they are",
  the child-or-adult guess only on iPhone), say a film is made on the phone and deleted when closed, that "files and
  films you saved or sent" are outside the app, and that Android asks about notifications only. None of it stops being
  true (ADR-0115). The support pages' "tap Share or save" is an iPhone step, and `docs/RELEASE-android.md` already lists
  the Android steps for the owner to check; this PR ticks the two items it settles.

### 11. Strings
iOS's keys already in `names.json` are used as they are ("Saga film", "Child", "Period", "Format", "Vertical", "Wide",
"Music", "Listen to the music", "Stop the music", "Dates in the film", "Make the film", "Make it again", "Make another",
"Making your film…", "Keep DadSaga open while it's made.", "Cancel", "Close", "Try again", "A short film?", "Not now",
"Make a film", "Play"). Those that say iPhone get Android's own in `Android.xcstrings`: the offer's message, the note
under the choices (share it or save it to the gallery) and the full disk (`copy_not_enough_space` is the same
sentence: renamed `not_enough_space`, its callers moved). New: Share, Save to gallery, Saved to your gallery, the save's
failure, Pause, the film's position and "X of Y", the film that can't be played here. The proposals are in the plan.

### 12. Tests
- **JVM:** the view model through its use cases with fakes (iOS's suites by name: choices and the script, making,
  watching and leaving, dates, music, before birth), the setup builder, `SagaFilmPlayerLayout`, the offer and the
  timeline's button, `SagaFilmSheetHost`, the share intent's pieces.
- **Instrumented, by hand on `spike36`** (`:presentation:connectedDebugAndroidTest`): the sheet in each state with a
  recorder for its actions, in Greek and English, with a film played and its position read back; the real sharesheet
  intent read back (action, type, `EXTRA_STREAM`, the grant, `ClipData`) and its Uri read through
  `ContentResolver`; the `MediaStore` insert read back (`IS_PENDING` 0, `RELATIVE_PATH`, size) and removed, a failed copy
  leaving no row; the preview heard to start, fade and stop; a film made by the real renderer and shared to a real
  receiver on the A32 (§7's open question).
- `ui-check-android`: the sheet's states, the offer, the timeline's button, fold-free layouts, dark, Greek, and the font
  at 2.0.

## Rejected
- **Media3 / ExoPlayer:** §3.
- **`VideoView` or `SurfaceView`:** §3; `VideoView` also brings `MediaController`, a legacy popup.
- **A foreground service so a film survives leaving:** §8.
- **A second `FileProvider`:** a component, an allow-list line and a Data safety line, for one more folder.
- **Saving by `WRITE_EXTERNAL_STORAGE`, the Storage Access Framework or `ACTION_CREATE_DOCUMENT`:** the first is for
  Android 9; the second asks the dad where to put a film he wants in his gallery.
- **Saving to `DCIM`:** the camera's folder.
- **The film sheet in home and in the timeline, each as iOS has it:** a sheet of its own in each view model, lost on a
  rotation, with a film running in the Activity's scope.
- **Keeping a shared film until the next launch as the rule:** it breaks "deleted when you close them" for a risk not
  yet seen (§7).
- **A `LocalizedText` percent:** a new variant and the resolver's read-back for one number a view can format.

## Consequences
- An Android dad can make, watch, share and save his film from home's offer or the timeline, in Greek or English,
  on the phone, with nothing sent.
- The root holds one more object and draws one more sheet; a rotation during a film changes nothing.
- A film is lost when he leaves the app mid-way, as on iOS. On a phone that freezes cached apps, nothing worse happens.
- The film's file has a chance to be unreadable to a receiver that opens it after the sheet closes (§7, §12).
- `SharedFileProvider` replaces `CameraShotProvider`: ADR-0103's text, the allow-list line and the camera's device test
  move with it.
- 4.4b is one pull request, since the sheet, the offer, the timeline's button and the host share `HomeViewModel`,
  `TimelineViewModel` and the root; the plan splits it into commits.

## Verification status
Read on 2026-12-11 (developer.android.com): the media store guide (no storage permission to access and modify media
files the app owns, on Android 10 and up; `Movies/` among the video directories); `MediaStore.MediaColumns`
(`IS_PENDING`: only the owner can open the file while it is set; `RELATIVE_PATH` must be under a top-level directory
that fits the media type; `DISPLAY_NAME`); `FileProvider` (`cache-path`, per-Uri grants for as long as the receiving
Activity's stack is active, `getUriForFile` refusing a file outside its paths); the sharesheet guide (`ACTION_SEND`,
`EXTRA_STREAM`, `createChooser`, `video/mp4`); `MediaPlayer` (its state table, `prepareAsync`, `setSurface`, `setVolume`,
`setAudioAttributes` before prepare, `seekTo(long, int)`, `release`, one thread with a looper); `ProcessLifecycleOwner`
(`ON_STOP` after a delay "long enough" for a configuration change). **Not yet verified, to be on the emulator and the
A32:** `TextureView` clipped to rounded corners inside the bottom sheet; the audio-focus calls and their documentation
(`AudioFocusRequest`, `abandonAudioFocusRequest`); `MediaPlayer` playing the film and seeking it on the A32; a real
receiver (Messages, Drive, WhatsApp) reading the shared film after the sheet closed; `View.keepScreenOn` holding the
screen without `WAKE_LOCK`; the player on a rotation.
