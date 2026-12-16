# ADR-0139: The Swamp waits for him too: his hand moves every comfort, and every line can be read

**Status:** Proposed (2026-12-16). Accepted by the owner's merge of its pull request. It changes:
- **ADR-0133** §1: the time that goes on by itself is the baby's only. Nobody lays it in the cot but him, and no stage comes
  over an unread line. Only held, it stops crying in 70 seconds, not 60.
- **ADR-0133** §3: the lines while he only holds come as the crying softens, not by a clock; the ones for a baby awake only
  when it settled by itself.
- **ADR-0133** §5: "with no gesture it goes on by itself" is gone; each comfort has a button.
- **ADR-0133** §6: the song starts with his first note, not with "Sing", and lasts until the step ends.
- **ADR-0133** §7: left alone for two minutes, the phone may lock.
- **ADR-0138** §1: "the Swamp keeps its time for now" is over. The reading time, the tap that goes on and its VoiceOver action
  are every game's, and no longer a game's choice. The hint under the line has its reading time too.

## Context
The owner, after playing the Harbour: in every game the words change too fast to be read, and what the dad does must not
happen by itself. The Harbour was changed first (ADR-0138), and he liked its pace. In the Swamp a comfort still went on at half
speed without him, the cot came by itself, and a line gave way after 2.5 seconds.

## Decision

### 1. His hand and the baby
- **A comfort moves only under his hand, or with its button.** Let go, it stays. The crying doesn't end by itself while he is
  in the middle of one: that would take it from his hands.
- **The baby is not the dad.** It calms because it is held: the crying can end in a little over a minute and the
  sleep come in half of one, with nothing found. Once it is awake a comfort has no end of its own to wait for, so the
  baby grows drowsy whatever he holds it for, sooner with his hand at it.
- **The cot is his.** A drowsy baby stays in his arms until he lays it down.
- **What the baby shows waits for the words:** the end of the crying, how it took a comfort, its heavy eyelids. Until they are
  read nothing is offered, and the hint says that a tap goes on (`SwampNight.goOn()`). From a comfort's start until it is
  done the others stay on screen, dimmed until its line is read, so the picture doesn't move under his finger.
- **A phone that only rests in his hand does nothing.** Rocking needs a swing of 4 degrees, and the bottle's level is where
  his hand settles half a second after the button, and follows it slowly. A phone put down at a slant still pours: that is the gesture.
- A line while he only holds the baby takes no choice away. If he chooses then, the comfort begins and its words follow.

### 2. The words
- In both games a tap anywhere on the words' card goes on, also on a button still dimmed; one he can press does only its own act.
- One narrator, one reading time. The Swamp's own, and everything that served it, is deleted.
- **The hint is words to read too.** The first time in a game it has its own reading time, after the line's, and what would
  take it away waits for that: the next line, choice or stage. An act already done keeps its hint and loses its button. His
  finger is never held back, the tap on the card reads both, and a hint he has read holds nothing the next time. "Tap the words
  to go on" is not held: it has nothing left to say once he can go on.
- **What a night says:** the opening, one line as a comfort begins, one for how the baby took it, one for the eyelids, one for
  the cot. The first is read while his hand is at it, so it adds no waiting. Lines that came only because time had passed,
  and the comfort's line again after "Gently", are gone. No line's words changed.
- While he chooses, a hint says that he can also just hold the baby.

### 3. The buttons
Each press does a little over a third of the comfort, at the pace of a hand. "Rock once" is still one swing.

### 4. Two numbers
What the wrong comforts can bring stops a little lower (0.45, not 0.56). He now reads how each was taken, and with the old
number the crying would have ended by itself before a third try. For the same reason, with the hints read too, the crying
takes 70 seconds to end by itself, not 60.

## Rejected
- **The baby settles also over a comfort left half way:** a timer would finish what he began, or throw it away.
- **Buttons that stay while a line is unread and answer later:** he would press and see nothing.
- **No line as a comfort begins:** the bottle's carry the card's advice.

## Consequences
- A night at reading speed is about a minute and forty seconds (one to nearly two), with 6 to 11 lines (reckoned from the
  script, not timed on a phone).
- A comfort left half way, or a drowsy baby, waits for as long as he does.
- The Harbour plays as before, with each act's hint read the first time.

## Verification status
In tests: an act done in under a second keeps its hint for its time, in both games; no time alone moves a comfort, lays
the baby down or changes a stage over an unread line; every line has its full time under the quickest hand; a tap goes
on; a held baby settles. Not checked: the feel on a phone, the haptics, and VoiceOver by somebody who uses it.
