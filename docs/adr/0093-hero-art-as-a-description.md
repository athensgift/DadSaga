# ADR-0093: The dad is drawn from a description: HeroArt's builders make a tree of shapes that one renderer per platform draws, iOS close to its old pixels; the geometry goldens record that tree, colours by reference and numbers as exact decimal text; Android's `:heroart` ports the builders and draws them on one Compose canvas; the contract's harness becomes a module of its own

**Status:** Accepted (2026-12-01; proposed 2026-12-01). The architect drafted it for Android PR 2.4b (`android-plan.md` §5, Phase 2:
"HeroArt: the dad in Compose, checked against the geometry goldens"). The plan is `2.4b-plan.md`, in the owner's
side-session notes, outside this repository. It changes:
- **ADR-0084:**
  - §1: `HeroArt`'s production code is restructured for the contract, as ADR-0086 gave DesignSystem numbers. iOS draws
    as before but for sub-point shifts, which §8 here checks.
  - §2: a `:contractreplay` module, test support only, mirroring iOS's `ContractTestSupport`.
  - §3's "Hero and children" row: what the geometry goldens hold and how they write it (§3, §4 here).
  - §10's HeroArt row: iOS gains the description and its recorder, not only an export.
- **ADR-0086**, Deferred → 2.4b: decided. The goldens name a hero colour by its token; `DSHeroInk` gains no `all`
  (§3).
- **ADR-0092:**
  - §4: `Sparkle` comes to `:designsystem` now, for the legendary gear, as a pure `ShapePath`; not with the
    celebration (2.6c).
  - §6: `:heroart` has an instrumented suite run by hand too.
  - Deferred, "the hero palette as Compose colours": decided (§3, §5).
- **ADR-0008** (Decision, "drawn in SwiftUI"): the avatar is still drawn in code, as a description that a renderer
  draws.
- **ADR-0028** §5: `HeroArt` holds the description, its builders and one SwiftUI renderer; `HeroArtTests` records it.
- **ADR-0044** §4: the dad's features and his gear are inputs of the description, not environment values.

## Context
- **What ADR-0084 §3 asks:** `contract/hero-art/geometry/*.json`, "the shapes' frames, offsets and rotations per look
  and pose, written by a Swift test and compared exactly", and a small set of reference PNGs checked by eye.
  `android-plan.md` adds each part's colour token. The reference PNGs and the children are 2.4c.
- **What draws the dad today:** about 1,350 lines of SwiftUI views (`HeroFigure`, `HeroLegs`, `HeroArm`, `HeroHead`,
  `HeroTorso`, `HeroHeadgear`, `HeroBackGear`, `HeroHeldItem`, the gear slots, `HeroMedals`, `HeroWornItem`,
  `HeroItemArt`). They place shapes with `.frame`, `.offset`, `.rotationEffect(anchor:)` and `.scaleEffect`, stack
  them with `VStack` and `HStack` at negative spacing and `overlay(alignment:)`, and paint with `trim`, `mask`,
  gradients, strokes, two SF Symbols, four chained hard shadows (the gear's outline) and soft shadows (the legendary
  glow, the bulb). The skin, the look and the gear reach the parts through environment values. **No value holds the
  geometry:** it exists only inside SwiftUI's layout, so no test can read it without rendering.
- **What the code does without saying so:**
  - An anchor resolves against the layout frame, not the visible shape. The toque turns about the bottom of its
    36 × 19 stack, 9.5 below the stack's centre, not about the hat's brim; an arm about the top of its 32-high stack.
  - A dome is the top half of an ellipse, and its gradient spans the whole ellipse.
  - `opacity` on a container applies to each child; after `compositingGroup()`, effects apply to the flattened group.
  - `RoundedRectangle`, `Capsule` and `UnevenRoundedRectangle` default to `.continuous` corners.
- **The idle pose is trigonometry:** `HeroPose(time:)` is built from `sin`, which neither platform's maths library is
  required to round correctly. The poses a figure takes are values; the clock that makes them is the animation's.
- **The contract today** (`contract/README.md`):
  - Fractions are hex bits, and Kotlin compares parsed values.
  - There is one writer per file.
  - The harness (`Contract`, `ContractReplay`) and `ContractCoverageTests` live in `:data`'s tests.
  - `:heroart` may depend only on `:designsystem`, and `:data` can't see `:heroart`.
- **The checks iOS has:** the screen snapshots are paused and stale (owner, 2026-11-20). `HeroFaceDrawingTests` reads
  the head's pixels. `Tools/LaunchLogo` renders Super Dad at rest and cheering, light and dark.
- **What Apple documents** (read 2026-12-01):
  - `RoundedRectangle(cornerRadius:style:)`, `Capsule(style:)` and `UnevenRoundedRectangle(…, style:)` default to
    `style: .continuous`.
  - `rotationEffect(_:anchor:)`: anchor `.center` by default; "It has no effect on the view's frame."
  - `Shape.path(in:)` is declared `nonisolated`. `Path.forEach(_:)` "calls body with each element in the path".
  - `compositingGroup()` "makes compositing effects in this view's ancestor views, such as opacity and the blend
    mode, take effect before this view is rendered."
- **What Google documents** (read 2026-12-01):
  - `DrawTransform.rotate(degrees, pivot)`: "Add a rotation (in degrees clockwise) to the current transform at the
    given pivot point."
  - Compose's `Path.quadraticTo` and `cubicTo`; `quadraticBezierTo` is deprecated since 1.7.0.
  - Under hardware acceleration, `Paint.setMaskFilter()` (so `BlurMaskFilter`) is unsupported, and
    `setShadowLayer()` on anything but text from API 28.
  - `GraphicsLayer` (Compose 1.7) has `renderEffect` and `colorFilter`, and is drawn with `drawLayer`.
- **Numbers as text:** Swift's `Double.description` is the shortest text that reads back to the same bits (SwiftDtoa,
  since Swift 4.2), and Java's `Double.parseDouble` rounds correctly.

## Decision

### 1. One description, one renderer per platform
- **`ArtNode`**, in `HeroArt`, Foundation only, `Sendable` and `Equatable`: a tree in the figure's design units.
  - A leaf is a shape with its size and one paint, a symbol, or a text (the wardrobe's block letters, detailed
    icons only, never in the golden).
  - A group holds its children in drawing order.
  - Every node has a `part` name unique among its siblings, and may have a `scale`, a `rotation` and an `offset`. A
    leaf may also have an opacity and a clip. A node may carry effects.
- **Pure builders make it.** `HeroFigureArt.figure(style:skin:features:equipment:pose:isCheering:)` returns the dad,
  through one function per part, as today's views are split: legs, arm, head, torso, headgear, back gear, held item,
  the gear slots, medals, item art.
  - The builders say what today's views say, with SwiftUI's implicit layout written out: each stacked child at its
    centre, and each anchor as a pivot measured from the node's centre in the frame SwiftUI anchors to.
  - A comment gives the frame each such number comes from.
- **`ArtView`**, in SwiftUI, draws a node with the modifiers today's views use: `frame`, `fill`, `stroke` and
  `strokeBorder`, `mask` and `clipShape`, `opacity`, `compositingGroup` with shadows, `scaleEffect`, `rotationEffect`
  and `offset`. Children are drawn by a `ForEach` keyed by `part`.
  - `HeroFigure` and `HeroItemIcon` draw only through it.
  - These go: the views that placed shapes (`HeroLegs` … `HeroItemSteam`), the `heroOutline` and `heroTier`
    modifiers, and the environment values `heroFeatures` and `heroEquipment`.
  - The custom shapes stay `Shape`s, and the renderer uses them: `HeroTrapezoid`, `HeroShieldShape`,
    `HeroCrestLetter`, `HeroMouth`, and DesignSystem's `Sparkle`. Their outlines are pure `Double` maths
    (`HeroShapePaths`, `Sparkle.elements(in:)`, as DesignSystem's `ShapePathElement`s), which the `Shape`s turn
    into a `Path` and the recorder writes as they are: `Path` stores `Float`, so it is never recorded.
- **The public API doesn't change:** `HeroAvatar`, `HeroAvatar.Style` and its tint, `HeroFeatures`, `HeroItem`,
  `HeroItemIcon`, `AvatarSkin`.
- **The children stay views until 2.4c,** which moves them to the same model.

### 2. What a description means
Both renderers follow these rules; the contract README's "Hero art" section is the reference.
- **Coordinates:** design units, y down. A node's centre sits at its parent's centre plus its offset. The dad's canvas
  is 110 × 160.
- **Transforms** apply the scale, then the rotation, then the offset. Pivots are measured from the node's centre.
  Positive degrees turn clockwise on screen.
- **Each node is drawn in one order,** `ArtView`'s:
  1. the content in its frame (a shape filling its size, a symbol, a text, or the children back to front);
  2. the clip, on the content only: effects drawn later spread beyond it;
  3. the opacity, before the effects, so the shadows take the faded alpha;
  4. the effects, in the node's own frame, so inside its scale, rotation and offset: they turn and scale with it;
  5. the scale, then the rotation, then the offset.
- **Opacity is on leaves only,** since SwiftUI's container opacity applies to each child anyway. **A clip is on a leaf
  only:** a rectangle in its frame, or a shape filling it.
- **Effects** act on the node drawn as one layer, in order, two at most:
  - `outline(width, colour)`: four hard shadows chained as today's `heroOutline` chains them (+width and −width
    horizontally, then vertically), each taking the colour at the alpha of what is drawn so far.
  - `glow(colour, radius)`: one soft shadow.
- **Shapes:**
  - rectangle, roundedRectangle(r), unevenRoundedRectangle(tl, bl, br, tr), capsule and ellipse;
  - circle, inscribed in the shorter side and centred;
  - topHalfEllipse, filled with its chord closing it, and bottomHalfEllipse, stroked and open;
  - trapezoid(topRatio), shield, crestLetter, mouth(openness) and sparkle.

  A corner radius never exceeds half the shorter side. iOS draws corners `.continuous`, SwiftUI's default; Android
  draws them circular, as ADR-0092 §3 does, and the difference is checked by eye.
- **Paints:**
  - A fill is one colour, or a vertical gradient (top colour, bottom colour) spanning the leaf's frame, not its
    visible outline.
  - A stroke is centred on the outline; a strokeBorder lies inside it. Either has a width, a cap, a join and dashes.
    A strokeBorder is SwiftUI's `inset(by: width / 2)` then `stroke`: the frame inset by half the width on each side,
    and a corner radius less half the width, never below 0.
- **Symbols** are named as on iOS (`bolt.fill`, `lightbulb.fill`), at a point size. Android draws the Material Symbols
  drawable of that name (ADR-0092 §5), sized by eye against iOS.

### 3. Colours by reference
- **A colour is a reference and an opacity:**
  - `ink.<token>`, the `heroInk` names of `design-tokens.json`;
  - `skin.<tone>.base` or `skin.<tone>.shade`;
  - `hair.<colour>`;
  - `text.secondary`, the steam over a hot drink.

  The description resolves the dad's skin and look to references. The renderer resolves each reference in the
  current appearance: light or dark, and raised contrast for `text.secondary`.
- **`HeroInk`,** an enum named as the tokens, on both sides, gives each ink its `DSHeroInk` pair. `DSHeroInk` gains
  no `all` (ADR-0086, Deferred).
- **HeroArt's own colours** go in `contract/hero-art/palette.json`: the five skin tones' base and shade, the five hair
  colours, each tone's natural hair and each style's tint.
  - Kotlin writes them by hand in `:heroart`, and a test replays the file.
  - They are art, ported like the drawing: a change records the palette, and ports it or lists it as pending.

### 4. The goldens
- **Recorded by `ContractHeroArtTests`,** in a new test target `HeroArtTests` (`HeroArt`, `DesignSystem` and
  `ContractTestSupport`).
  The suite is `.serialized`, with one writer per file:

  | File | Holds | Writer |
  |---|---|---|
  | `contract/hero-art/geometry/dad.json` | 13 figures: each one's inputs (style, skin, look, items, medals, pose, cheering) and its description; the canvas and the ground inset | `recordedDad` |
  | `contract/hero-art/geometry/shapes.json` | the custom shapes' path elements in `Double`, as `HeroShapePaths` and `Sparkle.elements(in:)` compute them before `Path` rounds them to `Float`, each in two rectangles | `recordedShapes` |
  | `contract/hero-art/palette.json` | §3's colours | `recordedPalette` |

- **The 13 figures** cover:
  - every style twice, and Super Dad three times;
  - each style once cheering;
  - every hair, hair colour, beard, glasses choice, skin tone and item, and 0 to 6 medals;
  - the pairs the code ties together: Super Dad's quiff and a shaved head, the shades and Smart Dad's glasses over
    the choice, Strong Dad's wider arm with an item in the left hand, two items in one slot.

  The file is about 8,500 lines.
- **Poses are inputs:**
  - rest;
  - "high", the top of every idle wave: bob 2.5, breath 1.02, look 1.2, sway 4, glow 1, pump 1;
  - "low", in decimals no binary fraction holds, with the eyes mid-blink: bob −1.7, breath 0.987, eyeScale 0.1,
    look −0.9, sway −3.3, glow 0.15, pump 0.35. This checks the order of every sum to the bit.

  `HeroPose(time:)` isn't recorded. Kotlin ports it with tests of its own (2.4c).
- **A number is written as Swift's `description` of the `Double`,** and the recorder checks that the text reads back
  to the same bits. Kotlin parses it with `toDouble()` and compares bits.
  - This departs from the contract's hex for fractions. An art change's diff has to be read by a reviewer, and
    `-9.0 40.0` reads where `c022000000000000 4044000000000000` doesn't.
  - A decimal parsed on both sides is as exact as hex. Kotlin never writes one, so the two platforms' ways of
    writing numbers never meet.
- **A node is one object of short fields,** each a string with a small grammar written in the README:
  - `size` `"13.0 22.0"`; `offset` `"-9.0 40.0"`;
  - `rotation` `"<degrees> <pivot x> <pivot y>"`; `scale` `"<x> <y> <pivot x> <pivot y>"`;
  - `shape` `"roundedRectangle 5.0"`;
  - `fill` `"ink.ink@0.15"`, or `"ink.gold ink.orange"` for a gradient;
  - `stroke` and `strokeBorder`, `clip`, `effects`, `symbol`, `opacity`, `part`, `children`.

  A transform equal to the identity is left out, +0 and −0 alike.
- **Kotlin decodes** each figure into its own `ArtNode` tree and compares it with the tree its builders make. A
  failure names the first part that differs, by its path.

### 5. Android draws it in `:heroart`
- **What is ported:**
  - the model, `HeroInk`, `AvatarSkin`, `HeroFeatures`, `HeroItem` and `HeroEquipment`;
  - `HeroStyle`, iOS's `HeroAvatar.Style`, with its palette, tint and worn glasses;
  - `HeroPose`'s values and rest pose (its clock comes in 2.4c);
  - the builders, and the custom shapes as pure `ShapePath`s, computed in `Double` as iOS computes them; `Float`
    only when drawn.
- **One Compose `Canvas` per figure,** `ArtCanvas`, which walks the tree, the figure centred in it:
  - each node's matrix comes from one pure `ArtTransform`, which the tests use too;
  - every shape is a Compose `Path` drawn with `drawPath`: rectangles and ellipses added to it, the half ellipses as
    arcs, the custom shapes from their `ShapePath`;
  - gradients are `Brush.verticalGradient` over the leaf's frame, and a strokeBorder is inset by half its width;
  - `outline` is SwiftUI's four chained shadows: each level draws what the levels before it drew, shifted, in a
    `saveLayer` tinted `SrcIn` with the shadow's colour, beneath it (15 layers and 16 draws of the content);
  - `glow` is a `GraphicsLayer` with a `BlurEffect` (API 31), since `BlurMaskFilter` isn't hardware-accelerated,
    blurred over 1.5 times the radius and drawn twice, matched by eye to SwiftUI's shadow;
  - symbols are the drawables' painters, tinted, at the device's resolution, in a box 1.6 times the point size,
    matched by eye to the SF Symbols' glyphs. `ART_SYMBOLS` names the drawables, and a test checks every symbol the
    builders use is there.
- **`HeroAvatar(style, modifier, size = 200.dp, skin, features, items, medals, contentDescription)`** draws the dad
  still, at rest. `HeroAvatarDefaults` holds iOS's aspect ratio and ground inset. The avatar is one Image node when
  given a description, and none otherwise.
- **`:designsystem` gains:**
  - `ShapePath` (move, line, quad, cubic, close, in `Double`, and its Compose `Path`), mirroring iOS's
    `ShapePathElement`;
  - iOS's `Sparkle` as a `ShapePath`;
  - `DSColor.pair(ColorPair)`, a pair in the theme's appearance, as iOS's `Color(pair)` adapts by itself.
- **No library, permission, manifest entry or stored field** is added, so the privacy pages and `data-safety.md`
  don't change.

### 6. The contract's harness becomes a module
- **`:contractreplay`,** pure Kotlin/JVM, mirrors iOS's `ContractTestSupport`. These move there from `:data`'s tests:
  - `Contract` and `ContractReplay`: the pending list, the outcomes, `check` and every replayed file;
  - the JSON and number helpers;
  - `ContractReplayTests` and `ContractCoverageTests`.

  `:data` and `:heroart` use it from their tests only.
- **`ModuleRules` gains test-support modules:**
  - others may depend on one only from a test configuration;
  - its main code may use JUnit and kotlinx-serialization's JSON.

### 7. Tests, with no Robolectric
- **Swift:**
  - the recorder;
  - the builders' behaviour: which glasses each style wears, no quiff on a shaved head, the last item of a slot
    worn, at most four medals, parts unique among their siblings, opacity only on leaves;
  - `HeroFaceDrawingTests`, moved from `PresentationTests`, drawing the head through `ArtView`;
  - `HeroInk`'s names and values are the token file's.
- **Kotlin, on the JVM:**
  - `ContractHeroArtTests` replays the three files, under the Swift suite's name;
  - the builders' behaviour tests, ported;
  - `ArtTransform`: the pivot stays put, the order holds, and positive degrees turn clockwise.
- **Kotlin, instrumented,** run by hand on `spike36`, with `check` compiling them:
  - pixel probes at points the model gives: the face's skin, a shoe, a pupil, the hand of a cheering arm above the
    head, the dark-mode hair, the glow around a legendary item;
  - the avatar's TalkBack node.
- **By eye:** the showcase's heroes, against iOS's images of the same figures.

### 8. iOS looks as before, not to the pixel
- **The owner decided (2026-12-01): iOS need not be pixel-identical after the refactor.** It must look close, not
  identical; differences beyond half a pixel are acceptable. So the model doesn't describe stacks, and neither
  renderer lays them out: a child a stack used to place is centred in a `ZStack` and offset.
- **Why the pixels move:** SwiftUI snaps each child's frame to the pixel grid inside its stack, so a part's place
  depends on the sizes of the stacks around it. The description nests parts differently from the old views, so a part
  can move by up to half a snap per level of nesting, magnified by the avatar's scale. Gradients' dithering moves
  with them.
- **A tool outside the repository** (`DadSaga-planning/hero-pixels/`) renders a matrix before the change and after it,
  and reports the images that differ and the largest differences:
  - every style, four looks, three sets of gear and two skin tones, light and dark, at three sizes;
  - the eight wardrobe icons;
  - the golden's 13 figures.

  The worst images are then looked at by eye. Anything beyond a shift of a pixel or two at the edges (a part missing,
  misplaced or recoloured) is a bug.
- **`Tools/LaunchLogo`** is run again and its launch images committed; **`HeroFaceDrawingTests`** passes.

### 9. Scope and order
- **2.4b-i, iOS and the contract:** §1–§4, the Swift tests of §7, and §8. The three files are listed in
  `android/contract-pending.json`.
- **2.4b-ii, Android's port:** §6, and of §5 the model, palette, builders and `ShapePath`, with the JVM replay. The
  pending entries go.
- **2.4b-iii, Android's drawing:** the rest of §5 (the renderer, `HeroAvatar`, `Sparkle`), the instrumented suite and
  the showcase.
- **2.4c:** the children on the same model (their golden, `children.json`), the idle clock, the cheer and the reference
  PNGs.
- **2.9a:** the wardrobe's detailed icons in Kotlin, with their golden.

## Rejected
- **Recording SwiftUI's layout** (rendering, then reading frames or a `GeometryReader`): it records SwiftUI's
  internals and its pixel rounding rather than the drawing's intent, and needs a display.
- **A geometry table beside the views:** two sources, and nothing would make the table what iOS draws.
- **Recording resolved matrices:** sine and cosine aren't correctly rounded on either side, so an exact comparison
  would fail on last bits. Degrees and pivots are what the code says.
- **A SwiftUI `Canvas` renderer on iOS:** one drawing path like Compose's, but every edge's anti-aliasing would change
  and the effects would be rewritten, while the snapshots are paused.
- **Hex for every number:** exact, but unreadable in the review of an art change.
- **A JSON object per vector:** about 2.5 times the lines, some 27,000, for the same values.
- **Only per-part goldens:** smaller, but the composition (the body's offsets, the drawing order) would go unrecorded.
  The figures record it.
- **Only reference images:** ADR-0084 rejected this.
- **A copy of the harness in `:heroart`'s tests:** two copies of the pending rule. **`:data`'s test fixtures:**
  `:heroart` may not depend on `:data`.
- **HeroArt's own colours in `design-tokens.json`:** they aren't DesignSystem's (ADR-0028 §5), and a generator for 15
  pairs that change only with the art buys nothing.
- **`BlurMaskFilter` for the glow:** it isn't hardware-accelerated.
- **A public pose and cheer on Android's `HeroAvatar` now:** iOS's are internal. 2.4c brings the cheer through a
  trigger, as iOS does.

## Deferred
- **2.4c:**
  - the outline's cost once the dad animates: its content recorded once in a `GraphicsLayer` and each shadow level a
    layer drawing the one before twice, instead of 16 walks of the content per frame;
  - the children;
  - `HeroPose(time:)` with its tests;
  - the cheer, the reference PNGs;
  - `heroGradient` and the `avatarSkin` environment value, which go when `ChildFigure` moves.
- **2.9a:** the detailed icons' golden and their Kotlin, with the letters and dashed strokes that only the wardrobe
  draws.
- **The cost of a tree per frame on iOS,** measured with Instruments on a phone, with home showing the dad and four
  children; static parts cached if it shows.
- **A `Canvas` renderer on iOS,** once the snapshots return.

## Verification status
Apple's and Google's pages were read on 2026-12-01. 2.4b-i was built on 2026-12-01:
- **§8's comparison:** of 906 images (864 avatars, 16 icons, 26 figures), 898 differ, every one by shifts: the
  largest channel difference is 255 at edges, the whole body of some figures moves by up to half a design unit (about
  2 px at scale 3 at 200 pt), and with 3 px of slack the largest difference left is 214, on thin features (a hair
  edge, a stroke, the mug's handle) moved by a pixel. The worst were looked at by eye: the same drawing, nothing
  missing, misplaced or recoloured. `ImageRenderer` snaps alike with `displayScale` 1 and 3.
- **`Tools/LaunchLogo`:** its two @3x launch images change by about 400 pixels each, sub-pixel, and are committed.
  The light web images and `og.png` change by a pixel or not at all from run to run, on the old code too, so they
  are left as they were.
- **`HeroFaceDrawingTests`** passes, drawing the head through `ArtView`.
- **The goldens:** `dad.json` is 8,505 lines (310 KB), `shapes.json` 196 and `palette.json` 91; a second run leaves
  them unchanged.

2.4b-ii was built on 2026-12-01:
- **The replay:** on the first run, Kotlin's builders make the 13 figures and the 18 paths to the bit, and its palette
  holds iOS's values; `contract-pending.json` is empty again. Summing the body's offset as `12 + (bob + hover)` fails figure
  13's "low" pose by two ulps, so the replay sees a reordered sum.
- **Against §9:** `Sparkle`'s outline came in 2.4b-ii, since `shapes.json` holds sparkle cases; its drawing, and
  `ShapePath`'s Compose `Path`, come with 2.4b-iii, where they are used.

2.4b-iii was built on 2026-12-01:
- **The probes:** `HeroAvatarDeviceTests`' 8 tests pass on `spike36`. The capture holds the window's ground, so
  "transparent" is read as the corner's colour.
- **By eye,** `ui-check-android` against iOS's images, light and dark: the same drawing, nothing missing, misplaced,
  reordered or recoloured. Two things were tuned by eye: a Material Symbol is drawn in a box 1.6 times its point size,
  and the glow is blurred over 1.5 times its radius and drawn twice, as SwiftUI's shadow blooms wider and stronger
  than one Compose blur of the same radius.

To check:
- the per-frame cost on iOS (not measured in 2.4b-i);
- the cheer's spring between rest and cheer, by tapping in `ui-check`: the pixel tool sees no animation.

## Consequences
- **Android draws the dad from the same description iOS draws.** An art change on iOS records the goldens, then ports
  the Kotlin or lists the files as pending.
- **iOS's art is fewer views and more values.** A test can read every part, and the surprises are written down: the
  toque's pivot, a gradient spanning a whole ellipse.
- **iOS has one more test target:** nine "Test run with" lines.
- **The contract gains its largest file,** about 8,500 lines, readable in a diff.
- **Android gains a `:contractreplay` module,** which `:data`'s tests import.
- **`Sparkle` reaches `:designsystem` before the celebration does.**
