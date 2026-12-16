# ADR-0142: The Plains' screen: one hint for the whole way, and a finger on the child or next to it is a hand beside it

**Status:** Proposed (2026-12-16). Accepted by the owner's merge of its pull request. It builds on ADR-0140 and changes:
- **ADR-0140** §2: a new touch may begin before its step does, and a button goes at his hand's pace.
- **ADR-0140** §4: the length now has the hints in it.
- **ADR-0136** §1: `GameScreen` is told its place's hour, and `GamePlayers` is the pair every game with a child draws.

## Context
- The rules, the words and the drawings of the Plains were built apart. The 43 seconds to the bench counted only the lines;
  the owner liked that length, and 72 seconds tired him. A hint holds the game for 4 seconds at least (ADR-0139 §2).
- In the rules the child is a place on the grass. In the picture it stands up from there: at the back of the lawn its chest is
  farther from that place, over the grass, than his hand may be.

## Decision

### 1. His hand
- **A finger on the child or next to it, as high as any of it, is a hand beside it.** It is read at the child's own depth, not as
  the grass behind, and drawn next to the child on the finger's side. Once the finger has clearly crossed, the hand goes over
  to the other side in a quarter of a second. His line in the dew always has a width of its own beside the child's.
- **Lifted, his hand stays where he left it** until the next step. Where a step needs a new touch and his finger is still the
  old one, no hand is drawn: the child is seen to wait.
- **He can lift his finger and be back while he still reads.** The child has stopped by then, so a touch begun since counts as the
  new one. Before, he would have had to do it twice.

### 2. The hints
- **One, the same from the first walk to the lift:** keep beside them, and touch again at each stop. It is read once.
- **The grass has one only if he needs it:** the opening has been read and he hasn't begun.
- The question of how they set off holds nothing: he answers it.
- **With the hint read to its end, the bench comes after 46 to 50 seconds,** about 48, on a first morning, and some 5 less
  if he taps the hint away. A Presentation test plays every pair, surprise, route and way in both languages,
  with the real lines, and fails over 50.

### 3. The buttons
Each act has one. A walk or a find takes three presses, the rest one, at the pace of his hand (`PlainsMorning.handSeconds`). A press
sets how far the act must come, as in ADR-0141 §4. While it plays, a hand is drawn beside the
child, and stays there. A finger that rests on the picture as he presses does nothing more until he lifts it.

### 4. What moves by itself
The child's surprise, its going off, and the hedgehog: once in the second find and once on the bench. The small steps, the tug
before a turn and what is put in his hand are soft taps, with the app's setting for them. Where the
child sits down or gets up, or his hand changes its hold, the one picture melts into the other in a fifth of a second.

### 5. Reduce Motion
The child is drawn from one place to the next, 0.16 of the lawn at most apart, and each fades into the other. His finger counts from
where he sees it, not from where the rules have it. Going round his hand is a loop in the dew.

### 6. The way in
Home's card in the Plains for a child that has reached them or is past them; not for a younger one that looks ahead on the map.
Debug builds only (ADR-0133 §11).

## Rejected
- **A hint for each act,** or one for the walk and one for the stops: 4 to 25 seconds more.
- **A hint that comes only when he is stuck, everywhere:** the walk is the game, and nothing in the picture says that a finger is
  a hand.
- **A wider reach in the rules instead of the child's figure:** the child would follow a hand that is nowhere near it.

## Consequences
- The numbers are still starting values, to be tuned when the owner has played.
- Nothing is stored, so there is no schema, sync, privacy or `contract/` change.
