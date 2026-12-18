# ADR-0146: The worlds' games are five wordless toys: no words, no steps, no end, and every touch answers at once

**Status:** Accepted (2026-12-18). The decision itself is the owner's, of 2026-12-17, after playing the five on his iPhone as a
trial; it was built as written here on 2026-12-18. It changes, in what §7 doesn't keep:
- **ADR-0133** §1 to §8: the Swamp's rules, words, drawings, gestures, sound and screen.
- **ADR-0136** §1 to §4: the shared narrator, script, screen and choices; home opens a toy without a view model.
- **ADR-0137**, **ADR-0138**, **ADR-0139**, **ADR-0140**, **ADR-0142** §1 to §5, **ADR-0143** §1 to §4 and §6, **ADR-0144** and
  **ADR-0145**: the five games' acts, words, lengths, hints and buttons.
- **ADR-0141:** the cot stays flat and seen from its side; the baby in it is no longer in strict profile.
- **ADR-0046** §3: the music previewer is the film's alone again, with no volume.

## Context
The five games were played through lines to read and steps to take, each with an end. After a first play (ADR-0145) the owner
found them something to get through. A trial without words, steps or an end, outside the app, was what he wanted to play. He
chose it for all five worlds.

## Decision

### 1. Five toys
| World | The toy | For whom (as before) | The child is drawn |
| --- | --- | --- | --- |
| Harbour | The sea at dusk under his finger, a gull, a teddy that comes to him | any dad | not at all |
| Swamp | He rocks the baby by finger or tilt, and lays it in the cot | a born child | as a baby |
| Plains | A lawn his finger strokes, a baby that crawls, small animals | a child that has reached the world or is past it | as a baby |
| Land of No | Puddles: a tap is a hop, a longer press a bigger one | the same | as a toddler or preschooler |
| Kingdom of Why | Toys at the night light, and their shadows on the wall | the same | as a preschooler |

- **No words, no steps, no end.** Nothing is asked, explained, counted or finished. A toy goes on until he closes it.
- **Every touch answers in the same frame.** A touch made during an act is kept or answered, never dropped, and a quick pull
  counts where the finger let go.
- They play and look as in the trial. Only the family differs: the dad's and the child's own looks, at the age in the table.
- The text games are deleted, not kept beside them: rules, scripts, use cases, screens, strings, drawings and tests.

### 2. A target of their own: `WorldToys`
- It depends on `HeroArt` and `DesignSystem` only, and `Presentation` on it. It holds the shell, the five engines, their pictures
  and the Harbour's shader. The figures stay in `HeroArt`, whose parts are internal to it.
- **What moves is the toys', what is drawn is HeroArt's.** The Plains' turf (`PlainsTurf`: its springs, dew, drops, daisies and
  `tick`) and the compiling of every shader (`ToyShader`) are in `WorldToys`. HeroArt keeps the grass as it stands
  (`PlainsGrass`: how it grows for a size and how it is drawn), the grass's Metal source and its layer, which draws with the
  compiled `MetalPasses` it is given and never waits for them. The grass looks and moves as before, to the bit.
- **No Domain, Application or Data:** a toy has no rule of the saga, no content and no use case. An engine is a `@MainActor
  @Observable` class stepped by `tick(seconds)`, which the package's tests run on the Mac without a screen.
- Its tests are in `PresentationTests` and `HeroArtTests`: no new test target.
- **The shell is shared, the toys are not.** The shell gives the finger, the frames, haptics, leaving and coming back, and
  Close. There is no engine for "a toy".

### 3. The screen
- Full screen, always: no panel and no panes, so the half-open iPhone Duo shows the toy whole across the fold (not ADR-0043's
  panes). On its side the picture takes the whole height. A picture that fills the screen reaches every edge at every size;
  one with room for the thumb below it upright keeps a thin strip on its side.
- Close is the app's round glass button at the top, leading. VoiceOver's escape closes too.
- **VoiceOver:** the toy is one element with its name, touched directly once activated (`accessibilityDirectTouch`,
  `.requiresActivation`). Nothing is announced: there is no state to tell.
- **Reduce Motion:** nothing moves that he didn't move, but for the faces. Each toy says what it stills: the Harbour a sea
  still until he touches it, the Swamp no tilt and no drift, the Plains no wind, the Land of No no hop through the air and
  drops that fade where they fall, the Kingdom of Why no idle sway of toys and shadows.
- **Haptics** only with the app's setting on. The screen stays on while he plays, until two minutes untouched.
- Each toy has its own hour, so its light is fixed, and the phone's dark mode changes nothing in it.
- In the background, and as it closes, the frames and the sensor stop and the finger is let go. Coming back goes on from there.
- A touch the system takes away does nothing: no hop, no baby laid down; a baby he was carrying goes back to his chest.

### 4. Frames and the sensor
- A `CADisplayLink` asks for 60 to 120 frames a second. `CADisableMinimumFrameDurationOnPhone` is added to Info.plist: without
  it an iPhone stays at 60. It is the whole app's, so every other `TimelineView(.animation)`, such as home's figures, asks for
  at most 60 (`minimumInterval: 1 / 60`): only the toys draw faster.
- The Swamp reads `CMMotionManager`'s device motion by polling, from the app's only manager. Nothing is kept.
- **Declarations (ADR-0051):** neither Core Motion nor Metal is on Apple's required-reason list, and nothing is collected, so the
  privacy manifests, the App Store label and the privacy pages don't change. `NSMotionUsageDescription` stays as a precaution
  (ADR-0133 §10), and its text loses the bottle.

### 5. Shaders compiled on the phone
- The Harbour's sea and the Plains' grass are Metal source compiled at run time, so no build needs the Metal toolchain.
- They compile once, asynchronously and never on the main thread, starting when home shows that world's card.
- **If Metal fails or isn't ready,** the toy still opens and answers: the Harbour with a drawn sky and water, the Plains with its
  sky and a plain lawn. The shader's picture fades in when it is ready.

### 6. HeroArt's lint
`hero_art_trigonometry` protects what is recorded to the bit (ADR-0093). The Plains' grass, crawler and animals use sines, are
recorded nowhere and aren't drawn by Android, so those files alone are named in the rule's exclusion. If Android ever draws them,
they leave it. The rest of the lint applies to the toys as to everything else.

### 7. What still holds, now in the toys and tested there
- **ADR-0006:** nothing stored, earned, counted or notified; nobody loses.
- **Nothing the dad does happens by itself** (ADR-0138 §1, ADR-0139 §1). The world may move alone, his own acts never.
- **Swamp:** no gesture asks for shaking. A fast hand never rocks faster than the cap, and an abrupt one only wakes the baby more.
  The baby is laid down only drowsy or asleep, only by his hand, on its back, in a flat and empty cot (ADR-0133, ADR-0141).
  Left alone, a light shows him the way, down to the cot too.
- **Harbour:** no ship, no baby, no promise (ADR-0137): the pregnancy may have ended. The teddy is the world's, not the dad's:
  it comes by itself, and left alone in his arms (40 seconds untouched, 5 with the lights down) it goes back to its boat and
  home by itself. The dad only opens his arms and lets it go. What the teddy does by itself is seen and never felt: no haptic
  without a touch.
- **Plains:** no animal within the child's reach or at its face, nothing picked up, nothing near its mouth (ADR-0140). The
  child is always whole in the picture, and stops before an animal rather than reach it.
- **Land of No:** the two on the house side of the fence, side by side, the goat behind it, the bucket above the eyes; at most one
  splash a second on the glass, which never lightens or darkens the picture (ADR-0143 §5).
- **Kingdom of Why:** nothing on, over or against the light, which is a toy without bulb, flame or cord; the child stays in bed
  (ADR-0144 §5), in its own hair colour and style, with its accessory and glasses as on home.
- **The way in** (ADR-0133 §7, §11, ADR-0136 §3, ADR-0140 §1, ADR-0142 §6, ADR-0144 §1): one card on home for the world it shows,
  each toy saying for which child it is; a full-screen cover that a link closes; only in debug builds until the release that carries
  the toys takes the check away.
- **ADR-0094** §3, as ADR-0133 changed it: figures with no golden until Android draws them.

## Rejected
- **Keeping the text games as a second choice:** two games for each world to maintain, and he doesn't want the first.
- **The toys inside `Presentation`:** they know nothing of the saga, and would bring it names like `Room`, `Sea` and `Spring`.
- **Rules in Domain for the safety limits:** they are lengths and speeds of one picture. Tests hold them where they are used.
- **A precompiled Metal library:** the toolchain is a separate download that neither this Mac nor, perhaps, CI has.
- **A VoiceOver script for each toy:** it would bring back the words.
- **Taking the debug check away now:** which release carries the toys is the owner's to say (ADR-0133 §11).

## Consequences
- Nothing stored changes: no schema, copy, sync or `contract/` change. The film, XP and notifications never knew of the games.
- Android loses the names of the removed strings (`android/strings/names.json`) and nothing else.
- The card's line carries what a toy can't say itself, and only what is true with Reduce Motion on too: the Swamp's names his
  finger and the cot, not the tilt that Reduce Motion stills.
- A debug build is compiled without optimisation, so a toy can stutter in it. A build to play on a phone passes
  `SWIFT_OPTIMIZATION_LEVEL=-O`, which keeps the debug check.

## Verification status
Read on 2026-12-17 in Apple's current documentation: `CMMotionManager` (one per app), `NSMotionUsageDescription` (names four
classes, not this one), the five required-reason categories, `CADisableMinimumFrameDurationOnPhone` with
`preferredFrameRateRange`, `MTLDevice.makeLibrary(source:options:)`, `accessibilityDirectTouch(_:options:)` (iOS 17).
That page shows only the throwing form of `makeLibrary`; the `async` one is used by the trial, which ran on the owner's iPhone.

Checked on 2026-12-18, as built: the package's tests build each toy's drawing for every look of the dad and the child, and
the sea and the grass compile on this Mac's Metal device. Not checked: the toys in a debug build with optimisation,
VoiceOver's direct touch on a phone, whether CI's Mac has a Metal device.
