# ADR-0118: Android's film frame writer: a `HardwareRenderer` on the encoder's surface, paced at the film's rate, and the film's timing as a Domain rule

**Status:** Accepted (2026-12-11; proposed 2026-12-10 with Phase 4.2a). Changed by ADR-0119 (§2: the music runs
beside the paced pictures; §1: the muxer is the gate's, stopped after both tracks end) and ADR-0122 (§5: the golden
also records each clip's glide and the music's fade; §7: the cards' alpha is a ramp matched to iOS's light). It changes:
- **ADR-0084** §7 (Film): frames are drawn through a `HardwareRenderer` and a `RenderNode`, not `lockHardwareCanvas()`,
  posted at the film's own rate; a lost frame fails the film. §3's "Film timing" row: the rule is `SagaFilmTiming` in
  `:domain` with `FilmClip`'s fade and `FilmTimeline`'s length in `:filmkit`, recorded in
  `contract/rules/saga-film-timing.json` and replayed by `:data`. §2: `:data`'s tests may use `:filmkit`.
- **ADR-0036** §5 and **ADR-0037** §3: the frames a scene takes and the length of each fade are Domain's
  (`SagaFilmTiming`), and Presentation asks it. What iOS draws does not change.

## Context
- ADR-0084 §7 names `lockHardwareCanvas()` for the frames and leaves open how they are posted. The film spike (ROADMAP,
  Phase 4, 2026-12-10; a 90 s, 1080 × 1920, 30 fps film with 22 photos, on a Galaxy A32 5G and the emulator) found:
  - `lockHardwareCanvas()` loses frames without an error when posts come close together: 105 of 2,700 at full speed; at
    least 4 ms between posts, one lost frame in 2 of 13 films; drawing at 30 fps, none in three films.
  - `HardwareRenderer` with our own vsync times at least 5 ms apart lost none in five films, and `syncAndDraw()` says
    when it declined a frame (`SYNC_FRAME_DROPPED`), where the canvas says nothing.
  - The surface stamps each frame with the clock, not the film's time. One lost frame puts every later one 1/30 s early,
    and at full speed the encoder's rate control sees about 64 frames a second and spends 3.6 Mbit/s of the 6 asked.
  - At full speed the pictures took 40–47 s and a whole film 61–71 s; drawn at 30 fps, 110–115 s with the music laid
    after them. Both are inside ADR-0084 §1's 180 s. Peak memory was 311 MB with the dma-bufs PSS leaves out.
- `HardwareRenderer`'s documentation says its surface is assumed to follow the display's vsync, and that a custom
  consumer must take frames promptly: the render thread is shared by the app's windows, so a stalled encoder would stall
  the app's own drawing.
- iOS fades from the last frame it wrote, blends and blurs in linear light with Core Image, and counts a scene's frames
  as `max(1, Int((seconds × fps).rounded()))`, a half going away from zero (`SagaFilmTimelineBuilder`). ADR-0084 §3
  promises timing goldens "the rounding included".

## Decision

### 1. One drawing path: `HardwareRenderer` and a `RenderNode`
- Each frame is recorded into one `RenderNode` and drawn with `HardwareRenderer.createRenderRequest().syncAndDraw()` on
  the encoder's input `Surface`, with the renderer opaque. `lockHardwareCanvas()` is not used.
- **Why:** a frame the renderer declines is reported, so the writer redraws it, where the canvas drops it unseen; the
  last frame is drawn with `setWaitForPresent(true)`, so the writer knows it has reached the surface, where the canvas's
  post returns before the frame is drawn and the spike slept 250 ms; and it measured no loss in five films. The drawing
  calls are `Canvas`'s either way (ADR-0084 §7).
- **Our own vsync times:** each request carries `setVsyncTime(max(now + 10 ms, last + 5 ms))`. HWUI declines a frame
  within about 2 ms of one any window of the process drew; on `SYNC_FRAME_DROPPED` the same content is requested again
  with a later time, up to ten times; a renderer that keeps declining fails the film. A frame that is drawn twice is
  the risk of that loop (the documentation says the renderer also re-schedules itself): it would make the count one
  too many and fail the film (§3), never keep a wrong one; the read-back test (§6) is what watches for it.
- **Closed at the end:** the last frame, then `signalEndOfInputStream()`, then the muxer after the end of stream, and
  `HardwareRenderer.destroy()` and `Surface.release()` always. A cancelled or failed film destroys the renderer first,
  so the shared render thread is never left waiting on an encoder that has stopped; then the encoder is stopped and
  its drain thread finished before the encoder and the muxer are freed. The drain thread gives every output buffer
  back whatever happens, and a failure there is seen after the next frame, not at the film's end.

### 2. Posts are paced at the film's frame rate
- A frame is posted no earlier than `start + n / fps` and no sooner than 5 ms after the last. A frame more than a frame
  late moves `start`, so a stall is never followed by a burst to catch up. At 30 fps that is the film's own length for the pictures.
- **Why:** the stamps are then the film's rate, so the encoder spends the 6 Mbit/s it was asked for; no loss was seen
  at 30 fps with either path; the renderer is not outrun; and the phone runs cooler (the spike's heat reading was the
  one threshold it missed).
- **Cost:** 90 s of pictures for a 90 s film where full speed took 40–47 s. The music is mixed after (§7 of ADR-0084);
  4.2b may run it beside the pictures, which are paced and leave the processor idle, to bring a film to about its own
  length. Full speed stays a spike measurement, not a mode.

### 3. The film's time is the frame's number, and a loss fails the film
- The muxer is given `presentationTimeUs = n × 1,000,000 / fps` (integer division) by the order frames come out of the
  encoder. For that to be true, B-frames are off (`KEY_MAX_B_FRAMES` 0): output order is input order.
- **A frame lost anywhere** makes the count that comes out differ from `timeline.frameCount`. The writer then deletes
  the file and throws `FilmError.FramesLost(expected, written)`, which the sheet will offer to make again (4.4b). A film
  whose frames come early is never kept.
- **Errors:** what fails in the writer (the encoder, the muxer, the renderer, a hardware copy) is a `FilmError`; a
  loader's own error comes back as it was thrown, as Swift's `FilmEncoder` does. A failure with under 16 MB left in
  the film's folder is `FilmError.NotEnoughSpace`. Whatever ends a film early, an error of any kind or a cancel, its
  file is deleted and every bitmap it loaded is recycled, one whose load ends after the cancel included. The film owns
  the bitmaps its loaders return.
- **Test-only marker:** a hook on the internal writer, `null` in production, draws a frame's number on it so a test can
  read it back (§6). No marker is in a production frame.

### 4. The module split follows iOS, and the sequencing is testable on the JVM
- `:filmkit` is the generic port of `FilmKit` and knows nothing of the game; `ModuleRules` gives it no dependency, and
  that stays. It gets `kotlinx-coroutines-core`.
- What decides the frames and the fades, from the order of the clips alone, is pure Kotlin in `:filmkit` with no
  `android.*` type, behind two small interfaces (a loaded shot, and where a frame is drawn). The Android classes (the
  bitmaps, the painter, the encoder session) implement them. So loading one clip ahead, at most two clips' images, the
  fade from the last frame, progress, cancellation and a failure's cleanup run in JVM tests with doubles, as Swift's
  `FilmLoadingTests` and `FilmFailureTests` do; only the encoder needs the emulator.
- **`SagaFilmTiming`** (§5) is in `:domain`; the Saga-specific builder from scene to clip with its loaders and cards is
  `:presentation`'s, as iOS's `SagaFilmTimelineBuilder` is Presentation's, and comes with the cards (4.4a).

### 5. The timing is a Domain rule, recorded as a golden
- **Rule (Swift `Domain` and Kotlin `:domain`):** `SagaFilmTiming` holds `frames(seconds:framesPerSecond:)`, the fade
  lengths 12 and 9, `SagaScene.showsPhotoAlone` (a photo scene, or a quest's entry; a first and a boss draw words), and
  `clips(for:framesPerSecond:)`: per scene its frames and the fade it asks for (none for the first; 9 between two
  photos alone, 12 otherwise); a quest with no photo is never in the storyboard (`SagaStoryboard` leaves it out). The half goes
  away from zero. `SagaFilmTimelineBuilder` calls it instead of its own arithmetic, so the golden and the film cannot
  drift: a Presentation test holds `SagaFilmCard.isPhotoAlone` to `showsPhotoAlone` over a film with every kind of
  scene.
- **`FilmClip.fadeFrames`** (what the film really fades: the request, at least 0 and under the clip's length) and
  **`FilmTimeline.frameCount`** are FilmKit's, `fadeFrames` made public on iOS for the recorder.
- **Golden** `contract/rules/saga-film-timing.json`: for each film of `saga-storyboard.json` by name, and for each of
  its photo choices, `{name, clips: [{frames, transitionFrames?, fadeFrames?}], frameCount}` and the frame rate, plus
  `rounding`: a few lengths in seconds (as bits) with their frames. No film of the cases lands on half a frame, so that
  list holds two that do where rounding to even would differ (0.75 s, 2.75 s), and a film's 90.00000000000003 s. Swift
  records it from `SagaStoryboardCases` through the real code; Kotlin runs `SagaStoryboard.make` on the inputs of
  `saga-storyboard.json` and answers it. A 90 s film is not always 2,700 frames: each scene is rounded on its own, and
  two of the cases' 90 s films take 2,701 and 2,703.

### 6. The tests
- **JVM:** the timing (Domain and the replay), the cameras, placement, backdrop, sequencing and cleanup (§4).
- **Instrumented, in `:filmkit`'s `androidTest`, run by hand on `spike36`** (as ADR-0089 §6): the golden's longest film
  (2,985 frames, 99.5 s, of firsts past the length), of generated 2,048-pixel photos gliding and Canvas-drawn cards,
  is written with the marker and every frame read back with `MediaExtractor` and a decoder: the count is the golden's
  `frameCount`, the numbers are 0 to n − 1 once each, and the presentation times are `n × 1,000,000 / fps` to within
  the muxer's tick. A short film reads colours back, as Swift's `FilmPictureTests` do: a mid-grey, red and blue in
  BT.709's limited range, a cross-fade's middle between them, a card over its picture. A photo or a card that fails
  and a cancel each leave no file. The same test, run with an argument on a phone, measures the time,
  the peak memory with the dma-bufs, the thermal status and the lost frames, as the spike did.

### 7. Where Android's look differs, on purpose
- **Blending is in the encoded values** (`Canvas`'s), not in linear light as Core Image does it. A cross-fade's middle
  between a dark and a bright frame is darker than iOS's, and a scrim of the same alpha lets less through (white text
  over it is safer, not weaker). The cards' alpha is 4.4a's to choose with that in mind.
- **The backdrop** is made once per photo at a tenth of the frame: the photo covers it, three box passes stand for
  iOS's Gaussian of `0.04 × width` (the radius follows from the sigma), and the darkening of 0.12 is applied in linear
  light, as Core Image's brightness is. It is drawn up with a bilinear filter.
- `RuntimeShader` (AGSL, API 33, the app's minimum) could mix in linear light if the owner wants iOS's dissolve exactly;
  it is not built here.

## Rejected
- **`lockHardwareCanvas()`**, the first choice of ADR-0084: its loss is silent, and the 4 ms and 30 fps remedies are
  guesses about the device.
- **OpenGL with `eglPresentationTimeANDROID`:** it would set the film's own times, but it moves every drawing call out
  of `Canvas`, which §7 of ADR-0084 and the cards (4.4a) rely on.
- **Full speed, with the bit rate raised to make up:** the rate control's view of the time is the problem, and the
  factor is a guess per phone.
- **Keeping the previous clip's last frame as a bitmap** to fade from, as iOS does: eight MB a frame and a second
  render target. Redrawing the last frame from the previous shot, kept until the fade ends, gives the same pixels
  within the two-clip limit, because the next clip's load starts when the fade ends.

## Consequences
- A film takes about its own length on the A32 for the pictures, and every film is as sharp as the 6 Mbit/s buys.
- A film whose frame was lost is never kept; the dad makes it again. The read-back test is the one place a duplicate
  or a loss shows: it runs before any pull request that changes `:filmkit`'s writer, painter or sequencing.
- `.claude/rules/android.md` gains the `:filmkit` instrumented run; `ModuleRules` gains one test-only arrow; iOS's
  Domain gains a small, behaviour-keeping rule and its golden.
- No permission, manifest entry, stored field or library of Play's: nothing in `android/app/manifest-allowlist.txt` or
  `docs/play/data-safety.md` changes (the film is a temporary file its caller names, never stored: ADR-0084 §7).

## Verification status
`HardwareRenderer`, `FrameRenderRequest` (`setVsyncTime`, `setWaitForPresent`, `syncAndDraw`) and
`MediaCodec.createInputSurface` were read in the Android reference on 2026-12-10. The spike's code is in
`DadSaga-planning/spike-film-android`. Measured with this writer on 2026-12-10, the golden's longest film (2,985 frames,
99.5 s; generated 2,048-pixel photos, no music), plugged in: on the Galaxy A32 5G, in two runs, 100.0 s and 100.2 s, a peak of
231 MB and 223 MB (PSS about 115 MB and dma-bufs about 125 MB), thermal status 0, no frame lost or redrawn; on `spike36`, 99.8 s, 77 MB, none lost. The
read-back on `spike36` found every frame once, in order, at its number's time. Not measured: the phone unplugged, another phone, the real cards; whether a
redrawn frame is ever drawn twice (the read-back test says).
