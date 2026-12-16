# ADR-0138: The Harbour's screen: nothing of his happens without him, and every line can be read

**Status:** Proposed (2026-12-16). Accepted by the owner's merge of its pull request. He played a first version the same
day, whose words and acts went on by themselves; this is the one that came of it. It changes:
- **ADR-0136** §1: how long the narrator keeps a line is the game's choice; the ending's buttons and the hint with its
  button are shared, as its §2 foresaw; a game can give a firm tap too, let him tap the words, and say when the phone may
  lock.
- **ADR-0137** §1 and §2: "every evening ends, whatever he does" is gone, and with it the half speed, the rehearsal he
  starts by himself, the 6 seconds, the pauses and the stage `ended`. The gifts are three, not four, and come out
  in his order.
- **ADR-0137** §3: no line for the choice or the straightened teddy.

## Context
- The Harbour's rules, words and drawings were built apart. Put together, a line of up to about 120 characters gave way
  after a few seconds, and what he didn't do went on by itself.
- **The owner, after playing:** the words change too fast to be read, and an act that does itself doesn't help: by the
  time you have read, it has happened. In every game, nothing the dad does is to happen by itself.

## Decision

### 1. The words and the hand
- **Nothing he does happens without him.** No time starts, continues or finishes an act, or makes a choice. What he lets go
  half way stays as he left it: the straps, the teddy in the air, a gift over the cot's edge. Only strokes and a hand that
  rests take seconds, and those count while his finger is at it. Too quick a hand with the teddy waits until it is calm.
- **Every line has its full time:** a second, and one more for every 12 characters, never under 4. None is skipped.
- **An act goes as fast as his finger; the next act, choice or line waits** until the words about the last one have been
  read, or he taps them. VoiceOver has the same as an action on the line. The picture stays meanwhile as the act left it.
- The last line stays until he does something. "Gently" comes when the line before it has been read, if his hand is still
  too quick. Only "enough" cuts a line: he is leaving it.
- **About one line an act.** An evening of three rehearsals says 15 to 18. What to do next is the hint's to say, so the
  choice has no line of its own; the advice, and its sources, are all there.
- **The sea is the end.** Its line, then the evening's last one with the two buttons. The teddy stays in his arms.
- The Swamp keeps its time for now. Its turn comes in a pull request of its own.

### 2. Without gestures, without sight
- Each act has a button that does what his finger would, in under a second, or a third of it at each press. It is his own
  act.
- The choice waits as long as it takes, so nothing is different with VoiceOver or Switch Control.
- The phone stays awake while he plays. Two minutes without a touch, or at the evening's last words, it may lock as usual.
- The picture is one element that says where they are. Under Reduce Motion the stage draws its few still steps.

### 3. The gestures
- **Three of the seven gifts are in the cot.** The owner found four one too many. They lie from side to side, whichever they
  are, so that the cot doesn't look as if one were missing.
- **He takes whichever gift he reaches for** (`HarbourEvening.reach(for:)`).
- The teddy sits down when he lets it go at its seat. Let go elsewhere, it hangs there.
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
- **An evening that goes on by itself when nobody touches it,** at any speed, also only while no line waits. It was built,
  and played: what he should have done was done while he read.
- **A longer wait instead of none,** for the choice, the acts or VoiceOver: whoever is slower than it loses his turn.
- **Only the latest of the lines that pass a quick hand:** he would miss half of them without knowing.
- **An act that waits for its line also under his hand:** the picture would feel stuck.
- **A quicker reading, 17 characters a second:** a film's pace, for somebody who only watches.
- **Shorter advice lines:** they need their words, and the cards' sources.

## Consequences
- An evening takes as long as he wants. Read to the end it is a little under three minutes; the cot, with its six lines,
  is nearly one of them.
- An evening left open stays open, with the phone locked.
- A new game says whether its lines are read to the end, and how his finger does each act.

## Verification status
- The APIs are ones the Swamp already uses. In tests: no time alone changes an act, the choice or the stage; every line has
  its full time under a quick finger and under the buttons; a tap goes on.
- Not checked: the feel on a phone, the haptics, and VoiceOver by somebody who uses it.
