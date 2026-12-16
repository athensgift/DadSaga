# ADR-0138: The Harbour's screen: what goes by itself waits for the words, his own hand for nothing

**Status:** Proposed (2026-12-16). Accepted by the owner's merge of its pull request, after he has played it. It changes:
- **ADR-0136** §1: how long the narrator keeps a line is the game's choice; the ending's buttons and the hint with its
  button are shared, as its §2 foresaw; a game can give a firm tap too.
- **ADR-0137** §2: the gifts come out in his order, not the evening's; time waits for the words; the wait for a choice is
  longer for a dad who listens to the buttons.

## Context
- The Harbour's rules, words and drawings were built apart. Put together, a quick hand finished an act before its line
  could be read, and the next line replaced it. A line here is up to about 120 characters, where the narrator kept one for
  2.5 seconds.
- The rules start a rehearsal after 9 seconds without a choice. VoiceOver needs about that long for the line alone, before
  he has reached the first of four buttons.

## Decision

### 1. The words and the hand
- **Every line that is said can be read:** it stays as long as its length asks, 17 characters a second (a film's
  subtitles), 12 when VoiceOver reads it, and never under 2.5 seconds.
- **His hand never waits.** Acts follow his finger as fast as it goes. Of the lines that pass meanwhile only the latest
  waits to be said; the others are left for another evening.
- **What goes on by itself does wait:** an act with no hand on it, and the pause after a rehearsal, stand still while a line
  waits. So each rehearsal's last line, the one with the advice, is always said, and an untouched evening says them all.
- **Only a button of his cuts a line:** his choice, "enough" and another evening are answered at once. "Gently" also comes
  at once, and the line it cut comes back.
- The Swamp keeps its 2.5 seconds: its lines are shorter and repeat what he is doing.

### 2. Without gestures, without sight
- Each act has a button that does what his finger would, in under a second, and each goes on by itself.
- With VoiceOver or Switch Control the wait for a choice goes five times slower, 45 seconds. It still ends: no evening
  stays open (ADR-0137 §2).
- The picture is one element that says where they are. Under Reduce Motion the stage draws its few still steps.

### 3. The gestures
- **He takes whichever gift he reaches for** (`HarbourEvening.reach(for:)`); the evening's own order is for time alone. What
  time has done of the act stays, so changing his mind can't hold the evening open.
- What he finishes ends that touch: the next act needs a new one, so a long slide can't do two things. A stroke, the light
  and the teddy already in his hand go on.
- The view model describes the picture in its own words (`HarbourPicture`, ADR-0037 §1); one file says it to HeroArt.

### 4. The way in
- Home's card in the Harbour, for any dad who sees that world, child born or not (ADR-0137 §1). In debug builds only
  (ADR-0133 §11).
- The last evening is kept in memory for the app's life, also when the game is closed and opened again, so the next one
  isn't the same. Nothing is stored.

### 5. The shared screen
- Under the picture the panel takes the height its words need, up to 62% of the screen. It had been held to half, and
  stood cut at the bottom edge.
- The choices are three to a row only where every title fits whole, else two; four are two and two. On a phone on its side
  the symbol stands beside its title.

## Rejected
- **All the lines one after another, however late:** the words would tell of a pillow while he straps in the teddy.
- **An act that waits for its line also under his hand:** the picture would feel stuck.
- **No limit on the choice with VoiceOver:** the evening could stay open for good, the screen on.
- **Shorter lines:** the advice in them needs its words, and the cards' sources.

## Consequences
- A quick dad reads about half of an evening's lines, and other ones the next time.
- A new game says whether its lines are read to the end, and how his finger does each act.

## Verification status
- `accessibilityVoiceOverEnabled` and `accessibilitySwitchControlEnabled` are SwiftUI environment values of iOS 15; the
  rest are APIs the Swamp already uses. Measured in a test: a brisk evening is about a minute, an untouched one about two
  and a half to three.
- Not checked: the feel on a phone, the haptics, and VoiceOver by somebody who uses it.
