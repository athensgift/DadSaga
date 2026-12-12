# ADR-0107: Home draws only its background while it reads the world or child chosen on the map

**Status:** Accepted (2026-12-07; proposed 2026-12-07). The owner found on Android's 2.8 (ADR-0106) that after a tap on a world on the map,
home showed the previous world for a moment before the chosen one, and asked for the same fix on iOS if iOS does it too.
It does. Changes **ADR-0061 §2** ("Choosing a world"): the world is chosen before the root moves to Adventure, and home
doesn't draw what it showed before while it reads the choice.

## Context
- The map's tap ran `Task { await showWorld(id:) }` and then moved the root to Adventure. Home's state stays `.loaded`
  with the old world until the read ends, so Adventure drew the world it showed before, then the chosen one. On a fast
  phone the read is short and the flash hard to see; on a slow one, or with a long log, it is plain. The same holds for a
  child picked on the map.
- Android fixed it with `Loaded.awaitsChoice` (ADR-0106, the owner's answer to its open question 1).

## Decision
1. **The choice comes first.** `HomeViewModel.chooseWorld(id:)` makes a world home's choice at once, without reading;
   `showWorld(id:)` is it and a reload. The map calls `chooseWorld` before it moves the root to Adventure, then reloads.
   The map's child picker already chose at once (`pickedChildID`).
2. **`awaitsChoice`.** It says whether home's choice of child and world differs from what its last read brought
   (`isChoiceRead`). Home is away from the moment the dad leaves Adventure (`leftForAnotherTab`) until it appears again
   (`onAppear`); a world or child chosen while it is away sets the flag at once (`choiceMadeAway`), so the first frame
   Adventure draws already has it: `.task` runs `onAppear` only after that frame. `onAppear` sets it again each time, for
   a choice made any other way (a link). While it is set, `HomeView` draws only its background in place of the loaded
   content. The state stays `.loaded`, so a celebration, a save, a sheet or the bar's
   Undo under way carries on.
3. **When it clears.** The latest read clears it: a read that succeeds shows the choice; one that fails puts back the
   child and world home still holds (as before) and draws that again. An older read that ends after a newer one started
   changes nothing.
4. Home's own pickers and its "back to the current world" button don't set it: home is on screen, so it shows what it
   holds until the read ends, as before.

## Rejected
- **`.loading` while the read runs**: the spinner instead of the background, and a celebration, a save or a sheet under
  way would lose the state they need. Android tried that first and moved to the flag.
- **Setting the flag only in `onAppear`**: `.task` starts after Adventure's first frame, which would still draw the old
  world. **Setting it on every choice**: home's own pickers choose the same way, and there home should stay drawn; the
  away flag tells the two apart.

## Consequences
- Presentation only; nothing stored, no new string, no privacy change.
- Tests: `WorldMapTests` (a tapped world isn't drawn before its read ends, an overtaken read changing nothing; a child
  picked on the map the same; a failed read draws home again as it was, its choice put back; a choice on home's own
  screen and Adventure showing again with nothing chosen leave home drawn).
