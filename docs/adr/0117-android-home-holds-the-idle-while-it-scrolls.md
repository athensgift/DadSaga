# ADR-0117: Android's home holds the avatars' idle while its list scrolls, and the line between rows is `DSDivider`, softer than Material's

**Status:** Proposed (2026-12-10), for the owner to accept with its PR. It changes:
- **ADR-0095** §2: on home the idle's clock is the frame time less the time it was held for, shared by the avatars
  there. Deferred, "a real phone's frame times": measured here.
- **ADR-0092** §3 and Deferred (`outlineVariant`), and **ADR-0108** Deferred (the same): the divider is decided here,
  without a recorded token. The role keeps `outline`'s value.

## Context
- The owner, on their Samsung A32 (Android 13, 60 Hz), on 2026-12-10: the lines between rows are too strong on every
  screen, and home stutters a little as it scrolls. They agreed that the dad and the children stay still while home
  scrolls and go on when it stops.
- Every avatar on screen walks its whole drawing on every frame (ADR-0095 §5), also while the list moves.
- Material's `HorizontalDivider` draws `outlineVariant`, which is the secondary text's colour at full strength. In this
  Material version `OutlinedButton`'s border draws the same role, so fading the role would fade the buttons.

## Decision

### 1. The idle is held while home's list scrolls
- **`HoldingAvatars(isHeld) { … }`** in `:heroart` gives the avatars inside it one shared clock. Home wraps its list in
  it, held while `isScrollInProgress`: a drag and a fling.
- **While held** no frame is asked for and the pose stays. **Afterwards** the clock goes on from that pose: the time
  held is taken off the frame time, so there is no jump.
- **The clock lives outside the list,** so an avatar that scrolls away and returns has its family's pose. Each avatar on
  screen runs it, so with none on screen nothing runs.
- **Unchanged:** a cheer and the growing in play during a scroll; "Remove animations" keeps everything still; avatars on
  other screens keep the bare frame time. iOS doesn't change.

### 2. One line between rows
- **`DSDivider`** in `:designsystem` draws `DSColor.divider`: the secondary text at 25 % opacity, chosen by eye in light
  and dark. A raised contrast starts from its stronger secondary text.
- **Every screen uses it,** and the date picker's own line takes the same colour. detekt refuses an import of Material's
  `HorizontalDivider`.

## Measured
On the A32, on 2026-12-10, the family of a dad and three children, with `dumpsys gfxinfo` reset before each pass. The
release-like build (R8, not debuggable, the libraries' profiles compiled at install) had its own application id and
isn't in the repository. The builds were installed in turn, three rounds of two passes; each number is the median of the
six. "Slow UI" counts the frames gfxinfo says the UI thread was slow for. A frame's time includes its wait in the queue.

| Release-like build | Janky | Median | 90th | 99th | Slow UI | Missed vsync |
|---|---|---|---|---|---|---|
| Family on screen, slow drags (about 445 frames), before | 46 % | 23.5 ms | 35 ms | 65 ms | 98.5 | 15.5 |
| The same, held | 15 % | 18 ms | 28 ms | 38 ms | 9 | 2 |
| Flings over the whole list (about 630 frames), before | 7.4 % | 17 ms | 21 ms | 41 ms | 19.5 | 4.5 |
| The same, held | 2.9 % | 9 ms | 19 ms | 31 ms | 6 | 0 |

- **Standing still,** nothing changes: about 58 frames a second before and after, with the UI thread slow as often.
DEBUG
- **Tried on top of the hold and dropped:** a `contentType` for the cards (flings: 5.2 % janky, 8 slow UI) is within the
  noise.
- **The most a baseline profile of our own code could give,** with the whole app compiled (`compile -m speed`): drags
  11 % janky and 2 slow UI, flings 1.8 % and 3.5. Small after the hold, so none is added.

## Rejected
- **Fading `outlineVariant`:** it would fade the outlined buttons' borders.
- **A pause that keeps the frame time:** the figures would jump to where they would have been.
- **An offset in each avatar:** one composed during the scroll would be out of step with the others.
- **One loop in home instead of one per avatar:** it would ask for frames with the family scrolled away.
- **A recorded token from iOS's separator:** a change of iOS and the contract for one colour only Android draws itself.
- **Caching the parts the pose doesn't move, or a lower idle rate** (ADR-0095, Deferred): they would help a family
  standing still, which the owner didn't ask about; while home scrolls, the hold already draws nothing.

## Consequences
- The family stands still under the dad's finger and goes on where it was.
- A new screen's line between rows is `DSDivider`.
