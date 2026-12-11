# ADR-0119: Android's film music bed: decoded with `MediaCodec`, resampled and faded on PCM, encoded as AAC-LC beside the paced pictures, and muxed through a gate that starts the muxer once both tracks have their format

**Status:** Accepted (2026-12-11, by the owner, with its PR, Phase 4.2b). Changed by ADR-0122 (§5: the 3 seconds are
`SagaFilmTiming.musicFadeOutSeconds` in both Domains, one field of `saga-film-timing.json`; Swift's builder constant is
deleted, so Swift files change, which §5 said this ADR did not). It changes:
- **ADR-0084** §7 (Film): the music is not mixed after the pictures; it is decoded, faded and encoded while they are
  drawn, and both tracks go into the one `MediaMuxer`.
- **ADR-0118** §2 (Cost): "4.2b may run it beside the pictures" is decided: it does, so a film with music takes about its
  own length; §1's "the muxer after the end of stream" becomes "after both tracks' end of stream", and the muxer is no
  longer the encoder session's but the gate's (§4).

## Context
- iOS (`MusicBed`, ADR-0036 §3): the music is a track of an `AVMutableComposition` looped or trimmed to the film's
  length, a linear volume ramp from 1 to 0 over its last `fadeOutSeconds` (3 s from `SagaFilmTimelineBuilder`, 2 s by
  default; a fade longer than the film lasts the whole film), read as 16-bit stereo PCM at the spec's rate (the reader
  also converts the source's rate and channels), appended to an AAC input beside the pictures. There is no fade-in and
  no volume. Music under 0.5 s is `musicTooShort`, a file without sound `musicHasNoAudio`, one that runs out more than
  50 ms before the film's end `musicUnreadable`; a failure in either track stops the other and deletes the file.
- The bundled tracks are AAC-LC `.m4a`, made with `afconvert -b 128000` from 44.1 kHz stereo (`Tools/SagaMusic`;
  ADR-0046 §1), and every one outlasts the longest film (ADR-0052), so a loop is the exception. The film's audio is AAC at
  48 kHz, 128 kbit/s, stereo (`FilmSpec`). So resampling happens for every shipped track.
- Android has no composition or mix object: `MediaExtractor` and a decoder give PCM, `MediaCodec` encodes it, and
  `MediaMuxer` takes the encoded samples. Its documentation requires every track added before `start()`, samples of
  each track in chronological order, and says nothing of calls from two threads. The video track's format arrives with
  the video encoder's first output; the audio's with the AAC encoder's.
- ADR-0118 paces the pictures at 30 fps, so the processor is idle for most of the film.
- `MediaFormat` lists "gapless playback information" (`encoder-delay`, `encoder-padding`) for `.mp4` tracks from the
  extractor; its documentation does not say whether the decoder trims it.

## Decision

### 1. The API: iOS's, with a source in place of a URL
- `FilmMusic(source: MusicSource, fadeOutSeconds: Double = 2.0)` and `FilmTimeline(spec, clips, music: FilmMusic? = null)`.
  `MusicSource` is a `fun interface { fun open(): AssetFileDescriptor }`, closed by the film, with `MusicSource.of(File)`;
  a bundled asset (4.3) is one too. Nothing in `:filmkit` knows where the tracks are.
- `FilmSpec` gains `audioSampleRate = 48_000` and `audioBitRate = 128_000`, positive like the rest. The audio is always
  stereo AAC-LC.
- `FilmError` gains `InvalidFadeOut`, `MusicHasNoAudio`, `MusicTooShort`, `MusicUnreadable` and `AudioEncoderUnavailable`,
  as `FilmError` of iOS, minus the URL. A fade that is negative or not a number is `InvalidFadeOut`, checked with the
  timeline.
- **No fade-in and no volume**, as on iOS: the music starts at full volume with its own first note.

### 2. The bed's rules, as iOS has them
- **Length:** exactly `⌊frameCount × audioSampleRate / framesPerSecond⌋` samples per channel (integer arithmetic): a
  source longer than that is cut, a shorter one starts again from its beginning with no gap, sample after sample.
- **Fade:** the gain of output sample `n` of `N` with `F = min(round(fadeOutSeconds × rate), N)` is `1` for `n < N − F`
  and `(N − n) / F` after; with `F = 0` it is always 1. Applied to the PCM before the encoder, per sample, in `Double`.
- **Sources:** a track under 0.5 s (its `KEY_DURATION`) is `MusicTooShort`, even under a shorter film, as on iOS. One
  whose first pass decodes more than 100 ms short of its `KEY_DURATION` (iOS allows 50 ms against the film's end; a
  file's length may count its encoder's priming, about 45 ms, which a decoder may leave out), whose later pass gives
  nothing, whose rate or channels change on the way, or whose decoder or extractor fails, is `MusicUnreadable`. A
  source with no `audio/` track is `MusicHasNoAudio`. A source that has no sound, says it is too short or can't be
  decoded at all is found by opening it and decoding its first block before the first picture is drawn; what only
  shows at the music's end (a first pass too short, or short of its word) or later fails the film when it is reached,
  as on iOS, and only when the film outlasts the first pass.
- **Mono and stereo only:** a mono source is duplicated to both channels; more than two channels is `MusicUnreadable`.
  16-bit and float PCM decoder output are read; any other encoding is `MusicUnreadable`.
- **A different rate is resampled**, never refused: a windowed-sinc filter (64 taps, a Blackman-Harris window, 256
  sub-phases, linear between them, closing from 0.9 of the lower rate's half: for 44.1 to 48 kHz it is 1 dB down at
  19 kHz and 59 dB at 22.05 kHz; halving a rate it reaches 60 dB only 9 % above the new half, so a little of the
  highest octave's top can fold back), pure Kotlin, one state across the loop's seam. Equal rates skip it.
  Why: the spec's rate then means what it means on iOS, and a track recorded at another rate has a path; the shipped
  tracks (44.1 kHz) need it every time. A cost of about 100 lines and the JVM tests that hold them.
- **Priming and padding of the source** are trimmed by whoever trims them: the extractor gives `encoder-delay` and
  `encoder-padding`, and nothing of ours cuts. If the emulator shows the decoder doesn't, a loop's seam has a gap of
  about 50 ms, which is accepted (a loop is the exception, ADR-0052) and not worked around.

### 3. One pipeline, two threads, the pictures first
- **Decode → convert → fade → encode → mux** is one coroutine on `Dispatchers.IO` (its waits on the codecs block, and
  synchronous codecs are bound to no thread, so it needs none of its own), in synchronous mode:
  the decoder (`MediaCodec.createDecoderByType` of the track's type) reads the extractor; on
  its end of stream, when the film needs more, `seekTo(0, SEEK_TO_CLOSEST_SYNC)` and `flush()` (allowed on a decoder, and
  resumes at the next `dequeueInputBuffer`); the AAC-LC encoder (`audio/mp4a-latm`, `AACObjectLC`, the spec's rate and
  bit rate, 2 channels) is fed 16-bit PCM stamped `samples × 1,000,000 / rate`, and its output goes to the gate. The
  last input carries the end of stream. Every dequeue has a timeout and the loop checks the coroutine's cancellation
  between them.
- **The audio runs at most two seconds ahead of the pictures:** it waits while its next sample's time is more than
  2 s past the pictures drawn (a `StateFlow` of `frames × 1,000,000 / fps` that the drawing thread updates; released at
  the pictures' end). Why: left alone it would encode a film's music in seconds and the muxer would write all of it
  before the first picture, the file's two tracks far apart; two seconds gives MP4's usual one-second interleave. It
  costs nothing, the pictures being paced. Dropping it, if the emulator or a phone shows it matters, changes no other
  rule.
- **The film's length:** the audio ends at exactly the film's duration, so its last packet starts within two packets of it and its
  track ends at most three AAC frames (1,024 samples each, 21 ms at 48 kHz) after: the encoder's own priming is in
  the track too, and is not cut. The movie's duration may be that much longer than the pictures'.
- **A film without music has one track:** the gate expects one, and no audio codec is opened.

### 4. The muxer is the gate's: tracks added from any thread, started when all are in, never blocking a drain
- `MuxerGate` (internal) owns the `MediaMuxer`, over a small interface the JVM can double. `addTrack(format)` is
  called from the video drain thread and from the audio thread; the call that adds the expected last track calls
  `start()`. `write(track, data, micros, flags)` before `start()` copies the sample into a queue, which is written in order
  at `start()`; after it, it writes. One lock covers all of it (the documentation says nothing of two threads). The video
  drain thread never waits (ADR-0118 §1): it copies and gives its buffer back.
- `EncoderSession` no longer owns the muxer; its `finish()` gives the pictures' count and the gate stops the muxer after
  the audio has ended too. Its release order stays: renderer first, encoders stopped and their threads finished, then the
  gate, which stops the muxer only if it started.
- **Order of a film:** open the source (§2) → start the gate and the video session → `coroutineScope { audio async;
  pictures }` → the audio is awaited → the video's end of stream → `gate.stop()`.
- **Failure and cancel:** either track failing cancels the other (the scope's first failure is what comes back: a music
  error is `FilmError.Music…`, not `CancellationException`); the scope waits for the audio coroutine, and the film's
  own `finally` then releases the decoder, extractor and both encoders under `NonCancellable` (the descriptor was
  closed as soon as the extractor had it); an AAC encoder that takes and gives nothing for five seconds is
  `WriterFailed`, never a film that hangs; the file is deleted as before; a full
  disk is still `NotEnoughSpace`.

### 5. The timing rule: nothing new in Domain
- What both platforms agree on is behaviour (a linear ramp to silence over the last `fadeOutSeconds`, no fade-in, a loop
  from the start, a cut at the film's end), and the number the Saga film gives it: 3 seconds, today
  `SagaFilmTimelineBuilder.musicFadeOutSeconds` in Swift's Presentation.
- **No gain golden:** iOS's ramp is AVFoundation's, so a golden would need a Swift function that computes a gain nothing
  uses, or a fuzzy loudness; each side's test measures the decoded PCM instead (§6; Swift's `FilmMusicTests` already do).
- **The 3 seconds** becomes `SagaFilmTiming.musicFadeOutSeconds` in `:domain` and Swift's `Domain` with one field in
  `saga-film-timing.json` when the builder is ported (4.4a), where the Android builder first needs it. This ADR changes no
  Swift file.

### 6. The tests
- **JVM:** the gain (n, N, F), the sample counts and times (including one frame at 30 fps), channel mixing, the resampler
  (a sine at 44.1, 22.05 and 96 kHz comes out at its pitch, level within 0.1 dB, a tone well above the new Nyquist
  60 dB down, the count within one, the same output for any block sizes), `MusicBed` with a double source and a double sink
  (loops, trims at the exact count, applies the fade, `MusicTooShort`, a short first pass is `MusicUnreadable`, the
  lead, a loop through the resampler with no step at its seam, a cancel stops it), and the gate (video first, audio first, one track, samples before the
  start written in order, a copy independent of the codec's buffer).
- **Instrumented, in `:filmkit`'s `androidTest`, run by hand on `spike36`**, with fixtures made in the test (a WAV
  written as bytes; an AAC `.m4a` encoded from the same PCM at 44.1 kHz in the test's setup; none committed): a film with
  music has one video and one AAC track at the spec's rate, two channels; its duration is the film's or up to three
  AAC frames more; a 1 s tone under 3 s loops with no hole at the seam; a longer tone is cut and still
  loud near the end with no fade; a 1 s fade-out is a fall (windows of 0.1 s: each no louder than the one before, the one
  at the fade's middle about half the film's middle, the last a fifth) and the start is not faded; a 22.05 kHz mono WAV
  and the 44.1 kHz `.m4a` come out at their pitch (the tone's level at its own frequency, and none where it would sound
  unconverted); a film without music has no audio track and a source without sound, a tone of 0.2 s, a file
  cut in half, one that is not music and a cancel each leave no file, and the film written after them is whole; the longest film's frames are still every one, in order, at their
  numbers' times with music.
- **`FilmMeasurementTests`** writes the 99.5 s film with a 132 s generated stereo 44.1 kHz `.m4a` (the shortest track,
  ADR-0052) and logs, beside the old numbers, the audio's duration. The film should take no more than about 2 s longer
  than the 100.0 s without music.

## Rejected
- **Mixing afterwards,** ADR-0084's: a second pass over the finished film, more time, and nothing to gain from the idle
  processor.
- **Requiring the source's rate to be the film's,** or the film's rate following the source's: the first fails on the
  shipped tracks, the second makes the spec mean something else on Android. 
- **A gain golden or a fade in Domain:** see §5.
- **Muxing the audio into a second file, or after the video:** a second muxing pass.
- **`MediaCodec` asynchronous mode for the audio:** a callback thread to coordinate where one coroutine on one thread
  suffices, with the muxer's gate already the only shared state.
- **A fade-in:** not on iOS; the Saga film's music starts on its first note.

## Consequences
- A film with music takes about its own length on the A32 where ADR-0118 put the music after the pictures; a second codec
  pair (a decoder and an AAC encoder) runs for it.
- `FilmEncoder`'s signature does not change; `FilmTimeline` and `FilmSpec` gain defaulted fields, so the existing tests
  compile as they were.
- The 4.3 bundled tracks must be openable as an `AssetFileDescriptor` (uncompressed `.m4a` assets, or a copy), a choice
  4.3 makes.
- No permission, manifest entry, stored field or library: the film is still a temporary file its caller names, the music
  is bundled, nothing is recorded. Nothing in `android/app/manifest-allowlist.txt`, `docs/play/data-safety.md` or the
  privacy pages changes. `ModuleRules` needs no new arrow (`:filmkit` has no dependency and uses `android.media` and
  `kotlinx-coroutines-core` only).

## Verification status
Read in the Android reference on 2026-12-11: `MediaMuxer` (`addTrack` before `start`, the order of samples per track,
multiple audio and video tracks from API 26, the empty end-of-stream sample that sets the last duration, which we do not
use), `MediaExtractor` (`setDataSource(AssetFileDescriptor)`, `seekTo`, `getTrackFormat`'s `KEY_DURATION` and gapless
information for `.mp4`), `MediaCodec` (`flush()` on a decoder from end of stream, resuming at `dequeueInputBuffer` in
synchronous mode; an encoder's `flush()` is undefined, so none is flushed), `MediaFormat` (`KEY_ENCODER_DELAY`,
`KEY_ENCODER_PADDING`, `KEY_PCM_ENCODING`, default 16-bit). Measured on `spike36` (API 36)
on 2026-12-11 by the tests of §6, all passing: `audio/raw` has a decoder (the WAV fixtures); a one-second WAV loops
with no twentieth of a second quieter than the rest; a one-second `.m4a` made by the platform's own encoder loops with
no tenth of a second under half its level; a fade of a second is half way down at its middle within a tenth; the
track's length is the film's or up to three packets more. The read-back decodes with the film's own reader and makes its `.m4a` with the
film's own AAC writer, so a fault the two share would not show; the tones' levels and pitches are measured on the
PCM itself. Not measured: the interleave of the muxed file as its bytes
lie (the two-second lead is by construction; nothing reads the file's chunk offsets), and a phone without an AAC
encoder or with a limit on codecs at once. The A32's numbers are in the pull request of Phase 4.2b.
