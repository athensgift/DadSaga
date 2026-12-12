# ADR-0094: The children are drawn from the same description as the dad: `ChildFigureArt`'s builders, recorded in `children.json`; one `ellipseArc` for the trimmed ellipses, the children's clothes in `palette.json`, the bow as two triangles; Android draws them still, cheering as iOS does under Reduce Motion, the animations in 2.4d; a reference set of 20 PNGs from `Tools/LaunchLogo`, checked by eye

**Status:** Accepted (2026-12-02; proposed 2026-12-01). The architect drafted it for Android PR 2.4c (`android-plan.md` §5, Phase 2:
"HeroArt: the children, idle and cheer, still with animations off; the reference set checked by eye"). The plan is
`2.4c-plan.md`, in the owner's side-session notes, outside this repository. It changes:
- **ADR-0093:**
  - §1: the children are a description too, `ChildFigureArt`, drawn through `ArtView`. `ChildHair`'s views,
    `heroGradient`, the `avatarSkin` environment value and the `DSColor.hero…` colours only the children used go.
  - §2: `ellipseArc(start, end)` replaces `topHalfEllipse` and `bottomHalfEllipse`.
  - §3: a fifth colour reference, `clothes.<stage>.base` and `clothes.<stage>.shade`, its values in `palette.json`.
  - §4: a fourth file, `children.json`, written by `recordedChildren`; `dad.json` writes the domes and the headphones
    as `ellipseArc`.
  - §5: Android's `ChildAvatar`; both avatars cheer through a trigger, and the dad when tapped.
  - §9 and Deferred: 2.4c is two PRs; the idle clock, the cheer's spring, the growing in and the outline's per-frame
    cost go to 2.4d.
- **ADR-0084** §3, the "Hero and children" row: the reference set is 20 PNGs in `contract/hero-art/reference/`,
  written by `Tools/LaunchLogo` on each appearance's ground and never compared by a test; `ContractCoverageTests`
  counts them as checked by eye.
- **ADR-0013:** `ChildAvatar` is drawn from a description, like the dad. Its bow is two triangles, not two SF Symbols.
  A baby who walks stands as a toddler by the builder's rule, not the view's.

## Context
- **What ADR-0093 left for 2.4c:** the children on the `ArtNode` model with their golden, `children.json`; the idle
  clock, `HeroPose(time:)`, with tests of its own; the cheer through a trigger; the reference PNGs; `heroGradient` and
  the `avatarSkin` environment value going; the outline's per-frame cost once the dad animates.
- **What draws the children today:** about 470 lines of SwiftUI views in `ChildAvatar.swift` and `ChildHair.swift`.
  Beyond what the dad's builders already write out, they use:
  - `Circle().trim(from: 0.1, to: 0.8)`, stroked: the baby's curl;
  - two `triangle.fill` SF Symbols at 6 pt, turned +90° and −90° in an `HStack(spacing: -1)`: the bow. Where each sits
    comes from the glyph's layout width, which no builder knows;
  - a circle masked by a top-aligned rectangle: the cap of hair;
  - a `VStack(spacing: -2)` of sleeve and hand turned about `.top`, and a `ZStack(alignment: .top)` party hat turned
    about `.bottom`;
  - `zIndex(1)`: the tooth drawn above the mouth listed after it;
  - a zero-height frame, scaled, so every stage's feet stay on the ground line;
  - clothes coloured per stage by eight `Color(light:dark:)` pairs written in place, the skin and hair through the
    `avatarSkin` environment value, the rest through `DSColor.hero…` accessors, which outside the children only
    `heroInk` and `heroHighlight` have callers;
  - `heroGradient(shade, shade)`: a gradient of one colour.
- **The pose:** a child takes `HeroPose(time: t + 0.7)`: the bob times 0.6 (not a baby), the sway, the look and the
  blink. With Reduce Motion or `avatarsAreStill`, the pose is at rest, and a cheer shows at once for 450 ms.
- **Where children are drawn:** home's `FamilyStage`, the saga film's opening card, and `Tools/LaunchLogo` (the launch
  screen and the website's family).
- **ADR-0084 §7:** "With animations off, the avatars and the film's photos stay still." Android's avatars are to
  animate, and stand still when the system's animations are off. The owner keeps 2.4c still (2026-12-01).
- **What Apple documents** (read 2026-12-01):
  - `Shape.trim(from:to:)` "Trims this shape by a fractional amount based on its representation as a path";
    `Path.trimmedPath(from:to:)` takes "fractions between zero and one defining points linearly-interpolated along the
    path". Neither page says where an ellipse's path starts. 2.4b-iii's check by eye, the dome (`trim(0.5, 1)`) and
    the headphones (`trim(0, 0.5)`) against Android's arcs, shows it starts at the rightmost point and runs clockwise
    on screen.
  - `mask(alignment:_:)`: "The alignment for `mask` in relation to this view."
  - `zIndex(_:)`: "A relative front-to-back ordering for this view; the default is `0`."
- **What Google documents** (read 2026-12-01):
  - `Path.addArc(oval, startAngleDegrees, sweepAngleDegrees)`: "zero degrees being the point on the right hand side of
    the oval that crosses the horizontal line that intersects the center of the rectangle and with positive angles
    going clockwise around the oval."
  - `detectTapGestures` "Detects tap, double-tap, and long press gestures"; it registers no semantics.

## Decision

### 1. The children are a description
- **`ChildFigureArt`,** in `HeroArt`, Foundation only:
  `figure(stage:gender:skin:traits:pose:isCheering:) -> ArtNode`, on an 80 × 120 canvas with a ground inset of 6
  (the ground 54 below the canvas's centre).
- **The builders say what the views say,** with SwiftUI's layout written out and a comment giving the frame each
  number comes from:
  - the body is one group scaled about its centre, which is the ground point, and offset to the ground;
  - an arm's sleeve sits 3 above its stack's centre and its hand `sleeve / 2 − 1` below, turned about the top of the
    `sleeve + 6` high stack;
  - the party hat turns about (0, 9.5), the bottom of its 16 × 19 stack, its pompom at −9.5;
  - the cap of hair is a circle clipped by a `rect` from its top;
  - the tooth comes after the mouth.
- **A baby who walks stands as a toddler** in the builder, so the golden holds the rule. `ChildAvatar.init` no longer
  maps the stage.
- **`ChildFigure`** draws `ArtView` in its 80 × 120 frame with the cheer's spring, as `HeroFigure` does. `ChildAvatar`'s
  public API doesn't change.
- **These go:**
  - `ChildHair`'s views and `ChildProportions`' colours;
  - `heroGradient` and `EnvironmentValues.avatarSkin`;
  - `AvatarSkin.shade` and `AvatarSkin.hair`, as colours;
  - every `DSColor.hero…` accessor but `heroInk` and `heroHighlight`. `design-tokens.json` doesn't change: `DSHeroInk`
    holds the values.
- `ChildHair.swift` goes: the hair's builders are in `ChildFigureArt.swift` with the rest of the child.

### 2. What the model gains, and loses
- **`ellipseArc(start, end)` replaces `topHalfEllipse` and `bottomHalfEllipse`:** the ellipse filling the frame, from
  `start` to `end`, `0 ≤ start < end ≤ 1`, fractions of a turn from its rightmost point, clockwise on screen.
  - Filled, its chord closes it; stroked, it stays open. A gradient spans the whole frame.
  - iOS draws `Ellipse().trim(from:to:)`. Android draws `addArc(frame, start × 360, (end − start) × 360)`, closed when
    filled.
  - The dome is `ellipseArc 0.5 1.0`, the headphones `ellipseArc 0.0 0.5`, the baby's curl `ellipseArc 0.1 0.8` on an
    8 × 8 frame. The dad's pixels don't move: `ArtView` draws the same trims as before.
  - SwiftUI measures a trim along the path, Android an arc by angle. They agree on a circle, and on any ellipse at
    quarter turns. A builder uses other fractions only on a square frame, and the builders' rules test checks it.
- **`clothes.<stage>.base` and `clothes.<stage>.shade`:** the eight pairs, light and dark, in `palette.json` under
  `clothes`. They are HeroArt's own, as the skin is (ADR-0093 §3). Kotlin writes them by hand, and the palette replay
  checks them.
- **The bow is two triangles,** `trapezoid 0.0`, turned +90° and −90°, sized and placed as the glyphs were drawn. The
  glyphs are measured once and the numbers written with a comment. The bow's corners become sharp where the glyphs'
  were rounded.
- **Nothing else is new.** The cap is a clip `rect`, the baby's star a symbol (`star.fill`), each overlay a sibling
  leaf, the arm's one-colour gradient a fill.

### 3. The golden, `children.json`
- **`ContractHeroArtTests.recordedChildren`** writes `contract/hero-art/geometry/children.json`:
  `{metrics: {canvas, groundInset}, figures: [{name, inputs: {stage, gender, skin, traits, pose, isCheering}, figure}]}`.
  - Traits are Swift's names, in the order smile, tooth, walks, partyHat.
  - The pose is `dad.json`'s seven numbers.
- **The 10 figures** cover every stage with each gender, and every trait: the dummy without smile or tooth, a tooth on a
  baby and on a kid, a baby who walks, the party hat on each stage. They also cover every skin tone and the three poses,
  with each stage cheering once.
- The file is 3,092 lines.

### 4. Android draws the children still
- **`:heroart` gains:**
  - `ChildStage`, `ChildGender` and `ChildTrait` (iOS's `ChildAvatar.Stage`, `.Gender` and `.Traits`), with the
    clothes pairs;
  - `ChildFigureArt`, line for line in `Double`;
  - `ChildAvatar(stage, gender, skin, modifier, size = 120.dp, cheerTrigger = 0, traits = emptySet(),
    contentDescription = null)`, one image node when described, with `ChildAvatarDefaults` (the aspect ratio and the
    ground inset).
- **`ArtCanvas`** changes only for `ellipseArc` and the clothes. `ART_SYMBOLS` gains `star.fill`, Material Symbols'
  `star`, filled.
- **The cheer, as iOS draws it under Reduce Motion:**
  - raising `cheerTrigger` shows the cheering figure at once for 450 ms, and lowering it does nothing;
  - a cheer while cheering is ignored, and the first composition doesn't cheer;
  - `HeroAvatar` gains the same `cheerTrigger`, and a tap cheers the dad, as on iOS, adding no semantics;
  - no haptics until 2.6c.
- **Otherwise at rest:** no idle, no spring, no growing in.
- **No library, permission, manifest entry or stored field** is added, so the privacy pages and `data-safety.md` don't
  change.

### 5. The reference set
- **`Tools/LaunchLogo` writes 20 PNGs** to `contract/hero-art/reference/`:
  - 12 dads: each style twice, once light and once dark, once at rest and once cheering;
  - 8 children: each stage with each gender;
  - the looks, gear, traits and skin tones spread across them.

  Each figure is drawn on its own design canvas at 3 px a unit, on its appearance's ground (`DSColor.background`), and
  named after its inputs.
- **It runs with the launch images,** after any change to how an avatar looks.
- **No test compares them.** A render changes by a pixel from run to run (ADR-0093, Verification status), and pixel
  tolerance hides geometry errors (ADR-0084, Rejected).
- **`ContractCoverageTests` counts a file under `hero-art/reference/` as checked by eye,** beside the inputs, the cases,
  the replayed files, the file the build reads and the pending ones.
- **The debug showcase draws the same 20 in the same order,** and `ui-check-android` compares them by eye with the
  PNGs. The Android rule's pointer to `DadSaga-planning/hero-pixels/after/` goes.

### 6. Tests, with no Robolectric
- **Swift:**
  - the recorder;
  - `ChildFigureArtTests`: a baby who walks stands; the dummy only on a baby without smile or tooth; the tooth after the
    mouth; cheering raises both hands above the shoulders; the hat only with its trait; every standing stage's shoes on
    the ground line at rest;
  - the builders' rules test over the children too, with the `ellipseArc` rule.
- **Kotlin, on the JVM:**
  - the replay of `children.json`, `dad.json` and `palette.json`;
  - the behaviour tests, ported;
  - the symbols test over the children.
- **Kotlin, instrumented,** run by hand on `spike36`:
  - pixel probes at points the model gives: a baby's dummy, a toddler's shoe, a cheering kid's hand above the head,
    the dark clothes, the baby's star;
  - a raised trigger cheering, and the figure back at rest 450 ms later, on the test's clock;
  - the TalkBack node.
- **By eye:**
  - iOS before and after, with ADR-0093 §8's tool, over the children;
  - Android against the reference set.

### 7. Scope and order
- **2.4c-i, iOS and the contract:**
  - §1 to §3, and the Swift tests of §6;
  - of §5, LaunchLogo's reference set and `ContractCoverageTests`' new kind;
  - `dad.json`, `palette.json` and `children.json` listed in `android/contract-pending.json`.
- **2.4c-ii, Android:** §4, the Kotlin of §2, the replay, the instrumented tests and the showcase. The pending list is
  empty again.
- **2.4d, a new row before 2.5a:** the idle, the cheer's spring and the growing in, still while the system's
  animations are off (ADR-0084 §7):
  - `HeroPose(time:)` ported, with its tests on both sides;
  - the outline's content recorded once.

## Rejected
- **The clothes as DesignSystem tokens (`DSHeroInk`):** they are HeroArt's own, as the skin is (ADR-0093 §3). A new
  hero ink also fails Kotlin's `HeroInkTests` at once, which no pending entry can hold, so the iOS PR would carry
  Kotlin.
- **An arc shape beside the two halves:** three shapes for one SwiftUI call.
- **The curl as two half circles overlapping:** no new shape, but it hides an arc, and the overlap shows the day the
  hair is translucent.
- **A custom curl path in `HeroShapePaths`:** Bézier maths for what both platforms draw natively.
- **The bow's glyphs as symbols:** the builder would need the font's metrics, and Android a triangle drawable sized by
  eye against them.
- **`HeroPose(time:)` in 2.4c:** nothing would call it until the clock runs, and `sin` isn't recorded anyway.
- **Animating in 2.4c:** the owner keeps 2.4c still. The spring needs the two descriptions interpolated node by node,
  a design of its own.
- **Reference images compared by a test:** a render isn't byte-stable, and a tolerance hides small geometry errors.
- **Every golden figure in both appearances:** 46 images, where 20 cover the pairs.
- **The reference set recorded by a `HeroArtTests` test:** ADR-0084 names `Tools/LaunchLogo`, which is already run
  after any change to how an avatar looks.

## Deferred
- **2.4d:**
  - the clock: `HeroPose(time:)`, and a child's 0.7 s ahead;
  - the cheer's spring between two descriptions, and the growing in, still when the system's animations are off;
  - the outline's content recorded once in a `GraphicsLayer`;
  - a description built every frame for five avatars, measured.
- **2.6c:** the dad's cheer haptic, with the haptics preference.
- **The cost of a tree per frame on iOS** (ADR-0093, Deferred).

## Verification status
Apple's and Google's pages were read on 2026-12-01. 2.4c-i was built on 2026-12-01:
- **The bow's glyphs:** `triangle.fill` at 6 points renders 7.35 × 6.65 points, its visible triangle 6.15 × 5.575 and
  centred in it; the builder draws two triangles of 6.2 × 5.6 at ±3.2.
- **The pixel comparison** (ADR-0093 §8's tool, extended with the children): every stage and gender, four sets of
  traits, two skin tones, at rest and cheering, light and dark, at 74 and 140 points, 512 images. 496 differ, every one
  by shifts at the edges: with 3 px of slack the largest difference left is 114, on a kid's ear and straps moved by a
  pixel at 74 points. The worst were looked at by eye: the same drawing, the curl's gap on its right, the bow in its
  place, nothing missing, misplaced or recoloured.
- **`Tools/LaunchLogo`:** its two @3x launch images change by the baby's sub-pixel shifts and are committed; `og.png`
  changes as it does from run to run and is left as it was. The reference set's 20 images are 852 KB.
- **The goldens:** `children.json` is 3,092 lines; `dad.json` changes in its 13 dome and headphone lines only; a second
  run leaves them unchanged.

2.4c-ii was built on 2026-12-01:
- **The replay:** `children.json`, `dad.json` and `palette.json` match Kotlin's builders to the bit; the pending list is
  empty.
- **The probes on `spike36`,** all passing: the baby's dummy and star, a toddler's shoes, the dark bib, the TalkBack
  node; a raised trigger cheering, still cheering just before 450 ms and back at rest after, on the test's clock; a
  first composition with a raised trigger not cheering; a tap cheering the dad for 450 ms, with no action for
  TalkBack. The cheer is probed by the shadow, not the hands: in the rest pose, a cheering child's hands sit behind the
  head and hair, on iOS as on Android (the reference set's cheering children show it).
- **The showcase** draws the reference set from the debug build's assets, read in place from
  `contract/hero-art/reference/` by `:app`. Every figure is drawn through `HeroArtReference`, in `:heroart`'s debug
  source set, which reaches the internal builders, so a cheering one is held still rather than cheering for 450 ms; a
  JVM test checks its 20 names against the folder.
- **By eye,** the showcase against the reference set: the same drawings, the children's star, curl, bow, buns, teddy,
  ponytail and party hats, and the dad's domes and headphones through `ellipseArc`, nothing missing, misplaced or
  recoloured. One difference, from 2.4b-iii: Smart Dad's light bulb is larger and brighter on Android than on iOS.

## Consequences
- **Every figure HeroArt draws is a description:** one renderer per platform, and goldens for both.
- **iOS loses about 470 lines of views** and gains about 350 of builders. `ChildAvatar`'s API is unchanged.
- **The contract gains `children.json`,** 3,092 lines, and 20 PNGs, 852 KB.
- **Android's home (2.6a) can place the whole family,** still until 2.4d.
