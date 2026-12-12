# ADR-0095: Android's avatars move as iOS's: `HeroPose(time:)` on Compose's frame clock, the cheer's spring as the resting and cheering descriptions interpolated number by number, the growing in; all still when the system's animations are off, read as Compose's `MotionDurationScale` at 0; effects drawn through graphics layers kept across frames

**Status:** Accepted (2026-12-02; proposed 2026-12-02). The architect drafted it for Android PR 2.4d (`android-plan.md` §5, Phase 2: "the
animations: `HeroPose(time:)` and the idle clock, the cheer's spring, the growing in (still when the system's
animations are off), the outline drawn once"), and corrected in building it: §5's layers and §6's tests are what
was built. It changes:
- **ADR-0084** §7 ("With animations off, the avatars and the film's photos stay still"): animations are off when
  Compose's `MotionDurationScale` is 0, which Compose sets on Android from `Settings.Global.ANIMATOR_DURATION_SCALE`.
  Later motion on Android (the film's photos, the celebration) reads the same.
- **ADR-0093:**
  - §4: `HeroPose(time:)` is ported in 2.4d, not 2.4c, with tests of its own on the JVM. It is still not recorded.
  - §5: `HeroAvatar` idles, springs and grows in. A node with `outline` or `glow` is drawn into an offscreen graphics
    layer kept across frames, not through 15 `saveLayer`s and 16 walks of the content every frame.
  - Deferred, "the outline's cost": decided.
- **ADR-0094:**
  - §4 ("Otherwise at rest: no idle, no spring, no growing in"): both avatars idle, spring and grow in. They stand at
    rest, cheering at once for 450 ms, only with animations off.
  - §4 also gains a rule of the description: cheering changes numbers only.
  - §7: `HeroPose(time:)` is tested in Kotlin only, with no Swift test (Rejected).
  - §7 and Deferred, 2.4d: decided here, the per-frame cost measured here.

## Context
- **What iOS does** (`HeroAvatar.swift`, `ChildAvatar.swift`):
  - **The idle:** a `TimelineView(.animation(paused: reduceMotion || isStill))` poses the figure with
    `HeroPose(time: date.timeIntervalSinceReferenceDate)`, a child with `time + 0.7`. Every avatar reads one clock, so
    they move in step. The formulas use `sin` at 2.2, 0.7, 1.6, 3 and 2.4 radians a second, and a 0.14 s blink every
    3.6 s.
  - **The cheer:** `isCheering` is true for 450 ms, and a cheer while cheering is ignored. On the figure,
    `.animation(.spring(response: 0.3, dampingFraction: 0.45), value: isCheering)` makes SwiftUI animate every
    modifier `ArtView` applies (offset, rotation, scale, frame size, opacity) and the mouth's `animatableData`, there
    and back. The builders' cheering branches change only numbers: the hop, the arms, the shadow's width, the brows,
    the mouth's openness and the inner mouth's opacity.
  - **The growing in:** on appear, scale 0.6 → 1 and opacity 0 → 1 under `.spring(response: 0.5,
    dampingFraction: 0.6)`. The dad grows about his frame's centre; a child about its bottom, 0.1 s later.
  - **Reduce Motion:** the pose at rest, the cheer at once for 450 ms, no growing in. Android 2.4c-ii does this always.
- **What Android draws today:** still avatars, the outline as four chained `saveLayer`s that draw the content 16
  times, and a glow layer recording the whole outlined content on every draw. Once the dad idles, that is every frame.
- **What Apple documents** (read 2026-12-02):
  - `response` is "the stiffness of the spring, defined as an approximate duration in seconds";
    `dampingFraction` is "the amount of drag applied … as a fraction of an estimate of amount needed to produce
    critical damping".
  - `Spring`'s own example: `Spring(duration: 0.5, bounce: 0.3)` has mass 1.0, stiffness 157.9 and damping 17.6.
    That is stiffness (2π / 0.5)² and damping 2 × 0.7 × (2π / 0.5).
  - `spring(response:dampingFraction:blendDuration:)`: "each animation will be replaced by their successor,
    preserving velocity from one animation to the next".
- **What Google documents** (read 2026-12-02):
  - Compose's `SpringSimulation` has no mass: its natural frequency is √stiffness, its damping 2 × ω × ratio.
  - `MotionDurationScale`: "When the duration scaleFactor is 0, the motion will end in the next frame callback". Tests
    pass one through `effectContext`.
  - Compose's window recomposer on Android puts one in the recomposer's context. It reads
    `Settings.Global.ANIMATOR_DURATION_SCALE` and follows it through a `ContentObserver`, and the value is snapshot
    state. Read before the recomposer's loop starts, it throws.
  - `ANIMATOR_DURATION_SCALE`: "Scaling factor for Animator-based animations … Setting to 0 will cause animations to
    end immediately." Accessibility's "Remove animations" sets it to 0 (a community source; Google's pages don't say).
  - `InfiniteAnimationPolicy` applies to `withInfiniteAnimationFrameNanos`. Compose's test rules install one, which
    cancels such a loop while the test clock auto-advances.
  - `GraphicsLayer`: "Transformations made to a GraphicsLayer can be done without re-recording the display list". A
    colour filter forces an offscreen layer, clipped to its bounds.
  - `CompositingStrategy.ModulateAlpha` "modulates alpha for each of the drawing instructions recorded within the
    graphicsLayer".
  - `ComposeUiTestConfig(effectContext)` is new in Compose UI 1.13.0. The rules' `effectContext` overloads are
    deprecated.

## Decision

### 1. Animations off
- **Animations are off when the effect context's `MotionDurationScale` is 0.** A context with none, as in a test that
  sets none, is animations on.
- **It is read only in effects,** never in composition, where it can throw. A `snapshotFlow` follows it while the app
  runs.
- **With animations off,** as iOS under Reduce Motion:
  - the pose is at rest;
  - the cheer shows on the next frame for 450 ms;
  - there is no growing in.
- **Other scales:** the springs follow them, as Compose's do. The idle doesn't: it is a clock in real time, as on iOS.
- **Later motion on Android** (the film's photos, the celebration) reads the same scale. Its helper moves to
  `:designsystem` with its second user.

### 2. The idle clock
- **`HeroPose.at(seconds)`** is iOS's `init(time:)`: the same formulas in the same order, pure. It is tested on the JVM
  within a tolerance, never recorded (ADR-0093 §4).
- **The clock is the frame time of Compose's frame clock,** through `withInfiniteAnimationFrameNanos`. Every avatar
  drawn in a frame reads the same time, so they move in step as on iOS. A child is 0.7 s ahead.
- **The description is built in the draw phase:** the idle redraws a canvas and never recomposes it.
- **In a test whose clock auto-advances,** Compose cancels the loop, and the avatars stay at rest.

### 3. The cheer's spring
- **A spring is ported as stiffness (2π / response)² with dampingFraction as the damping ratio,** at unit mass, as
  Apple's example works out:
  - the cheer: stiffness 438.65, ratio 0.45 (about 20 % overshoot);
  - the growing in: stiffness 157.91, ratio 0.6.
- **The cheer's progress springs from 0 to 1 when it starts, and back to 0 after 450 ms,** from where it is with its
  velocity, as SwiftUI's successor spring does.
- **The frame's description is the resting and the cheering descriptions for the same pose, interpolated:**
  - every number goes `a × (1 − p) + b × p`, exact at 0 and 1;
  - beyond 0 and 1 it extrapolates: the overshoot;
  - opacities and an arc's fractions are clamped to 0…1; sizes, widths, radii and the trapezoid's ratio at 0;
  - a missing scale or rotation is the identity;
  - at 0 or 1 only one description is built.

  SwiftUI interpolates each modifier's value the same way.
- **Cheering changes numbers only.** A figure's cheering description has its resting one's tree:
  - the same parts in the same order;
  - the same kinds of content, shape and paint;
  - the same colour references.

  Kotlin's tests hold the ported builders to it, and the contract README states it. A node that broke it would switch
  at one half rather than fail.

### 4. The growing in
- **One progress springs from 0 to 1 when the avatar first appears:**
  - the scale is 0.6 + 0.4 × the progress, the alpha the progress clamped to 1;
  - both are set on the avatar's graphics layer, read in the layer phase;
  - each part is faded (`ModulateAlpha`), as SwiftUI's opacity on a container fades each part;
  - the dad grows about his centre, a child about its bottom, 100 ms later.
- **Once per avatar:** a saved flag means a configuration change (a fold, a rotation) or a return to a screen doesn't
  grow it again. iOS's `@State` view lives on in the same way.

### 5. Effects through layers kept across frames
- **Each node with effects keeps one offscreen graphics layer across frames,** by its path. It holds the node's
  whole drawing with its effects, drawn as before (the outline's `saveLayer`s, the glow's layer), at the root's pixel
  scale over the effects' reach.
- **It is recorded again only when what it draws changes:** the node without its transform (data-class equality), the
  appearance's colours or the scale. An item's art doesn't depend on the pose, so it is recorded once and only its
  transform moves. A node whose content moves with the pose (the legendary glow's opacity) is recorded each frame, as
  before.
- **Offscreen,** the layer is rasterized once and its texture reused while its display list is unchanged; drawn under
  the node's transform, it is resampled under an ancestor's rotation or scale (the breath, a child's body).
- **The layers follow the tree:** each draw lists the paths with effects; a layer is released when its path goes, and
  all of them when the canvas leaves the composition.

### 6. Tests, with no Robolectric
- **Kotlin, on the JVM:**
  - `HeroPoseTests`: the formulas at chosen times, their ranges over a minute, the blink and the periods;
  - the interpolation;
  - the springs as sampled values: the overshoot, and settling by 450 ms;
  - the clock's rest pose and the child's lead;
  - cheering changes numbers only: the dad over every style, beard, glasses and item alone, the children over every
    stage, gender and two trait sets, each in two poses. It holds the Kotlin builders; they replay iOS's recorded
    figures to the bit (ADR-0093 §6), so an iOS builder that broke the rule would fail here once ported with its
    golden. No Swift test is added.
- **Kotlin, instrumented,** run by hand on `spike36`:
  - With the scale at 0, through Compose UI 1.13's `ComposeUiTestConfig(effectContext)`, for every probe of the
    avatars:
    - 2.4c-ii's cheer tests, unchanged;
    - two captures 1.5 s apart are identical, for the dad with legendary gear and for a child.
  - With animations on, on the test's clock:
    - an avatar grows in;
    - it idles;
    - a raised trigger springs into the cheer and back.
  - An outlined item's kept layer drawn again when the theme turns dark.
- **By eye:** the showcase's family, with animations on and off, and the reference set's outlines and glows.
- **Measured:** the frame times with the family on screen.

### 7. Scope
One PR, 2.4d. No library, permission, manifest entry or stored field is added, so the privacy pages and
`data-safety.md` don't change.

## Rejected
- **Reading `ANIMATOR_DURATION_SCALE` ourselves, or `ValueAnimator.areAnimatorsEnabled()`:**
  - either would be a second source beside the scale Compose's own springs already obey;
  - a test couldn't set it without changing the emulator's global settings.
- **The idle slowed or sped by the animator scale:** iOS has no such scale, and the idle is a clock, not an animation.
- **An `Animatable` per animated number, or a `Transition`:** one per number per node, kept in step by hand. Two
  descriptions and one tested function cover every part, now and later.
- **Interpolating poses instead of descriptions:** the cheer isn't a pose. It is the builders' cheering branches.
- **The pose as composition state:** each avatar would recompose 60 times a second, where a draw-phase read redraws
  only.
- **`rememberInfiniteTransition`, elapsed time since composition, or the wall clock:**
  - the first two let avatars composed at different moments drift out of step, unlike iOS;
  - the wall clock jumps when it is set.
- **`withFrameNanos` for the idle:** under an auto-advancing test clock it never lets the test go idle, and every
  capture would time out.
- **The content alone in a layer, with the `saveLayer` outline kept:** still 15 offscreen buffers every frame.
- **The outline as a tree of layers, each level the previous one shifted and tinted:** eight layers per node to keep in
  step, where one offscreen layer of the whole drawing is rasterized once in the same way.
- **Swift tests of `HeroPose(time:)` and of "numbers only":** the Kotlin builders replay iOS's descriptions to the
  bit, and on iOS the formulas' only reader is SwiftUI.
- **An `avatarsAreStill` composition local:** iOS's exists for its screen snapshots (ADR-0034). Android's tests set
  the scale.
- **Growing in again on every composition:** a fold or a tab switch would replay it, which iOS never does.

## Deferred
- **A real phone's frame times,** in a release build, on the owner's Samsung A32: the emulator's are below.
- **If the drawing shows in them:**
  - draw the plain shapes without a `Path`, and cache the pose-independent subtrees in layers;
  - or idle at a lower rate.
- **The cheer's haptic:** 2.6c.
- **Avatars scrolled off a screen that isn't lazy keep drawing:** 2.6a's home decides.

## Verification status
Apple's and Google's pages were read on 2026-12-02. Built and checked on 2026-12-02:
- the JVM tests, and the replay unchanged;
- `:heroart`'s instrumented suite on `spike36`: 21 tests, the three moving ones among them;
- the frame times on `spike36`, a debug build, the family idling: about 31 frames a second, each frame's total time
  (from its vsync to its completion, the queueing included) 89 ms at the median. The
  emulator's own graphics take most of it (issuing the draw commands 27 ms, the swap 21 ms); the UI thread takes
  20 ms for the five avatars' drawing. Building a description takes about 5 µs on the JVM, so the cost is the drawing
  walk, not the description. A real phone's numbers, in a release build, are still to be taken (Deferred).

## Consequences
- **Android's dad and children idle, hop and grow in as iOS's do,** and stand still with "Remove animations".
- **The description gains a rule:** cheering changes numbers only. An iOS builder that breaks it fails Kotlin's test
  once ported.
- **Android builds and draws each visible avatar's description every frame.** An item's outline and glow cost one
  cached texture.
- **One reading of "animations off" for every later motion on Android.**
