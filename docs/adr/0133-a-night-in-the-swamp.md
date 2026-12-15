# ADR-0133: "A night in the Swamp", a first mini-game: a living diorama on home, iOS only, nothing stored

**Status:** Accepted (2026-12-15, by the owner, before any code). Nothing merges before he has played it. It changes:
- **ADR-0046** §3: the music previewer also plays the game's lullaby, and takes a volume.
- **ADR-0083** §3: an iOS-only game ships without taking a shared `major.minor`.
- **ADR-0094** §3: the game's figures are descriptions with no golden, until Android draws them.

## Context
The owner wants to try a mini-game inside DadSaga: the dad's own hero, in the world `w1-swamp`, with a crying baby, for
one to two minutes and one hand. The baby needs rocking, a nappy, a song or only a hug, and it varies.

Fixed by the owner: it opens from home, looks like the world, takes what happens from the cards, and is tender with
humour, with no speed and no score. Nobody loses, nothing is lost and no time presses (ADR-0006). Crying is never the
dad's failure. No gesture asks for shaking. It always ends with the baby asleep on its back in its cot.

What the code gives: HeroArt draws figures from `ArtNode` trees, but the baby only sits, with a dummy. `SagaMusic` has
`music-box-lullaby`. `SagaMusicPreviewer` plays a track with the default audio session. Nothing reads the phone's motion.

## Decision

### 1. The rules: `SwampNight`, pure, in Domain
- `SwampNight` is a value with the night's `need` (a `Comfort`: `feed`, `nappy`, `rocking`, `song`, `hug`), how calm the
  baby is (0 to 1), what the dad is doing, and the stage: `crying`, `awake`, `drowsy`, `inCot`.
- **Two acts.** The answer ends the crying, not the night: the baby is then wide awake and looking at him, and rocking,
  a song or a hug, whichever he likes, brings the sleep. So a first guess that happens to be right doesn't end the night
  in twenty seconds.
- **No clock in it.** The screen tells it how many seconds passed (`advance(seconds:handling:)`).
- **Calm only rises.** A comfort that isn't the answer soothes a little and gets a kind, funny line, never "wrong". The
  answer ends the crying.
- **Being held soothes too**, from the first second to the last. Doing nothing ends the crying in about 60 seconds and
  brings the sleep in about 25 more, and a drowsy baby is laid in the cot after about 10. So every path ends in the cot.
- **The numbers are starting values** in one place (`SwampNight.Pace`), to be tuned when the owner plays.
- **The need is picked when the night starts**, not the same one twice in a row while the app stays open. The view model
  takes the choice as a closure, `random: (Int) -> Int`, as it takes `now` elsewhere. No protocol: it would have one
  method and one implementation (ADR-0007).

### 2. No trick to learn
- A night can settle with the answer found or with time alone. The second has its own closing lines: you never found out
  why, and that happens.
- A hug is one of the five answers, and the baby is in his arms all along.
- **The bottle is first on the list,** as food is on the card's, and the opening says so: tonight may be hunger. Nothing
  says what milk is in it or how much the baby drank. The baby sets the pace: when it turns away, he doesn't push it. The
  bottle is offered only while it cries, never as a way to sleep. No line may suggest that a crying baby is never hungry.
  (The owner asked for it after playing the first version, whose night opened after a feed.)
- One closing line in the pool carries the card's way out: at your limit, lay the baby on its back in the cot and leave
  the room for a few minutes.

### 3. Words: a script of its own
- `Data/Resources/Games/swamp-night.json`, in `el` and `en`: the opening, each comfort's reactions (as it starts, tried,
  and the answer), lines while the dad only holds, after an abrupt move, awake, drowsy, and two pools of closing lines.
- A line may carry a `sourceCardID`. Every line that states anything about health or safety must have one; `content`
  writes them and `fact-check` reads every line, those without a source too. A Data test checks that each id is a card
  of the bundled content.
- **Outside `ContentCatalog`**, as the tracks are: a port, `SwampScriptRepository`, with its own checks at load (both
  languages, no empty pool). A script that can't be read shows the game's calm "Try again" and Close.
  Cards, home and the widget never depend on it.
- **`contract/` isn't touched:** `content/catalog.json` is the fixture catalog, and `smoke/` records home and the
  timeline from the catalog. Android packages only `*.json` at the top of `Resources`, so a file in `Games/` stays
  out of the APK (checked in the merged resources of `:data`).
- Buttons, hints and VoiceOver's texts are in the String Catalog, with their names in `names.json`. Android generates
  them and doesn't use them, as it does `make_a_film`.

### 4. Drawing: two public views in HeroArt
- `SwampStage` is the deck with everyone on it, fitted into the room it gets; `SwampBackdrop` is the Swamp behind it,
  filling the screen, its water meeting the deck. Both in **new files** (`HeroArt/Swamp`). Three pictures: the baby in
  the dad's arms, on the changing mat, in the cot.
- **The figures are descriptions, the place is not.** `SwampDadArt` and `SwampBabyArt` are pure builders. They call
  `HeroFigureArt.figure` and `ChildFigureArt.figure` and rework the trees they return by the path of each part: the dad's
  arms go round the baby and his hands are empty; the baby loses its dummy and hair accessories, and gets a face for each
  mood. The existing builders don't change, so the goldens stay byte-identical and new hair, beards and glasses arrive
  with them. A test finds every part they rely on, for every hero, hair and child. The furniture, the frog and the Swamp
  are plain SwiftUI shapes and a `Canvas`.
- **One place, the Swamp at night:** the dad's bed and the cot side by side on a moored wooden deck, under the moon, among
  reeds, with a frog on a lily pad. While he rocks, the whole deck sways like a boat; with the baby in the cot it is still.
- **The scene answers the crying, with no meter:** the mist thins, the stars come out and fireflies light up as the baby
  calms. The mist never thickens, because calm only rises.
- **The dad's face follows the baby's:** a small closed mouth, his brows raised inside while the baby cries. His everyday
  wide smile would read as laughing at it.
- **The cot is seen from its foot and from above.** The baby faces the viewer with its head at the far end, which reads
  as lying on its back. The same figure across a cot seen from the side would read as sleeping on its side. Nothing else is in the cot: a
  firm, flat mattress and a fitted sheet, beside the dad's bed.
- No golden: the figures' trees are tested but not recorded, because Android doesn't draw them. The pull request that
  brings the game to Android records them.
- The scene is always dark, with the tokens' dark values for the figures and its own fixed colours for the place. Text
  stands on `DSColor.surface`, never on the drawing, so the contrast already tested holds and no token is added.

### 5. A gesture for each comfort, none of them needed
| What he does | The gesture |
| --- | --- |
| Rocks | The phone's tilt, a slow drag across the picture, or "Rock once" |
| Changes the nappy | Slides the old one out and the clean one in: it follows his finger |
| Sings | Strokes the picture slowly; notes leave his finger |
| Cuddles | Rests his finger on the picture: the two come closer, and the phone taps softly like a heart |
| Gives the bottle | Tilts the phone a little to either side, or drags, and holds it there |

- **With no gesture it goes on by itself,** more slowly: in twice the time while the baby cries, and the nappy in
  five times, since it is his finger's to slide. So no gesture is a test, and the game plays the same with VoiceOver.
- `RockingMeter` (Domain, pure) reads samples of a tilt in degrees and a jolt in g, and answers `still`, `gentle` or
  `abrupt` (`Handling`). A finger makes the same samples, so one rule judges every gesture but the nappy's and the cuddle's.
- **Abrupt stops the motion** and the line says "Gently". Nothing is lost, and it goes on after a calm second.
- **No setting.** The tilt and the finger both work at any time: a drag takes over from the tilt, a thumb that only rests
  on the picture doesn't. Where there is no sensor the hint names the finger.
- `RockingSensing` is a `@MainActor` protocol in Presentation and `MotionRockingSensor` its implementation, inside
  `#if os(iOS)`, as `SagaMusicPreviewer` is for sound: it is one screen's input, not the saga's data, so Application
  has no port for it. The container makes the one `CMMotionManager`.
- It uses device motion **without a handler**: the screen reads `deviceMotion` about 30 times a second. No closure runs
  on another queue, so nothing crosses actors. It runs only while he rocks or gives the bottle, and stops with them, in
  the background and on close.
- The interface isn't locked to an orientation: a gentle tilt is far below what turns it. If it does turn, the sample is
  dropped and the meter starts again.

### 6. Sound
- **The cry is drawn, never heard.** Nothing plays until he taps "Sing": then `music-box-lullaby`, up to 20 seconds at a
  low volume through `SagaMusicPreviewer`. It ends with the step, in a short fade.
- The audio session stays the default (ADR-0046 §3): the Ring/Silent switch silences it, and it interrupts other audio.
- The step works the same muted: notes rise and the line says he hums. A track that can't be read changes nothing.

### 7. On home
- A one-line card under the world's header, above the cards, when the world shown is `w1-swamp` **and the selected child
  is born**. For a 0–8 month old that is home as it opens; for an older child, after opening the Swamp on the map.
- The baby is the selected child, with its own skin tone and gender, drawn as a baby at any age. No text uses the name.
- **Not for a child not born yet:** home draws that child as a mark and never as a baby (ADR-0053 §2), and the game
  would have to draw one.
- It opens as a full-screen cover, so a tilt or a drag can't dismiss it as a sheet. Home owns it beside the film and the
  photo viewer, and `closeOwnSheets` closes it when a link opens. It holds no unsaved work, so no link waits.
- **Layout:** the picture above and the words and buttons below; side by side in landscape; split at the fold on a
  half-open Duo (ADR-0043). The screen stays on while a night runs, which is at most a couple of minutes untouched.

### 8. Accessibility
- VoiceOver: the picture is one element that says how the baby is, then the line, then the buttons, then Close. A new
  line is announced. The five comforts, "Rock once" and "Into the cot" are ordinary buttons.
- Reduce Motion: no swing, no drifting notes, figures at rest; faces and words change without moving.
- At the accessibility text sizes the buttons are one column, and words and buttons scroll.
- Haptics: soft taps at each end of a gentle swing, with each note and as a heartbeat in the cuddle, only with the
  existing setting on. None for an abrupt move.

### 9. Nothing stored, nothing earned
No progress event, XP, title, counter or notification, so no schema, copy or sync change. A game tap isn't something he
did for his child (ADR-0006).

### 10. Declarations
- **No required-reason API and no collected data:** Core Motion isn't on Apple's list, and readings are used and dropped.
  `PrivacyInfo.xcprivacy`, the App Store label and both privacy pages don't change (ADR-0115): no permission is asked and
  nothing they say stops being true or complete.
- **`NSMotionUsageDescription` is added**, in both languages, though it isn't needed today. Apple's page requires it for
  APIs that read motion data and names four classes, not `CMMotionManager`. An Apple engineer says this class has never
  needed it and suggests including it in case that changes; a missing key would then crash the app.

### 11. Out of a release until it is ready
- The container gives home the game only in debug builds. With no game, home shows no card. A release that
  holds the code compiles it and offers no way in.
- The last pull request removes that check, and merges only for the release that carries the game.
- **The version:** ADR-0083 §3 keeps `major.minor` for what both apps have. While the game is iOS's alone, its release
  raises the patch, or goes out with a shared version that names other features.

## Rejected
- **SpriteKit:** a second way of drawing the hero, and new looks would have to be drawn twice.
- **New poses in `ChildFigureArt` and `HeroFigureArt`:** they would put one game's poses in every avatar's
  parameters and goldens.
- **The script inside `ContentCatalog`:** it changes the contract, and a broken joke would take the app's cards down.
- **A port in Application for motion:** no use case reads it.
- **`CMMotionManager` with a queue and a handler:** it brings a crossing between actors for no gain at this rate.
- **`.ambient` audio, which mixes with a podcast:** one sound rule for the whole app is simpler. To reconsider if the
  owner misses it.
- **A recorded cry:** stressful in a tired dad's hand, and it could wake the real baby.
- **Locking the orientation:** `prefersInterfaceOrientationLocked` (iOS 26) belongs to a view controller we don't own
  under SwiftUI's cover. To reconsider if the screen turns while playing.
- **A framework for other worlds' games:** there is one game, and its fun is unproven.

## Consequences
- Left out on purpose: Android, other worlds, XP or a "played" mark, a sound setting, a second parent, snapshots.
- If it isn't fun, deleting it is a revert: nothing is stored and no content id is spent.
- Renaming a part in HeroArt can break the scene. Its test says so.
- The baby takes the child's own look (`ChildFeatures`, ADR-0131) like every other drawing of the child.

## Verification status
Read on 2026-12-15, in Apple's current documentation: `CMMotionManager` (iOS only among our platforms; one per app;
polling `deviceMotion` is a documented way), `NSMotionUsageDescription`, the required-reason list, the `soloAmbient` and
`ambient` categories, `fullScreenCover` (not on macOS) and `prefersInterfaceOrientationLocked`. The note on
`CMMotionManager` and the usage string is an Apple engineer's forum answer of September 2024.

Not checked, since no code exists yet:
- the pace, and the limits between gentle and abrupt, on a real phone;
- how the cover's dark scheme behaves with the window's appearance choice (ADR-0049).
