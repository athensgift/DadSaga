# ADR-0140: "Where to, chief?", a morning in the Plains: the child leads, his finger is the hand it holds

**Status:** Proposed (2026-12-16). The design, its length and its title have the owner's approval of the same day; this
records it with its rules and its words. Accepted by the owner's merge of its pull request. It changes no other ADR.

## Context
- Every world gets a game (ADR-0136). The Plains, `w2-plains`, start at 9 months, when many children don't crawl, some
  never will, and some won't walk.
- **Three prototypes on the owner's phone** (never merged). Following somebody smaller than him was fun, and so were its
  steps in his finger. A goal that was named and refused tired him, and so did the same round played four times. The third,
  43 seconds with nothing done twice, didn't.
- **After it, his rule for every game:** nothing the dad does happens by itself, and every line can be read (ADR-0138 §1,
  ADR-0139). The prototype's dad still followed by himself when the finger was lifted.

## Decision

### 1. The game
- A check of the grass, a walk with a turn, a find, a shorter walk with one surprise, another find. Then the child lets go,
  goes a little way by itself, turns round and holds out its hand. He takes it, and it takes him to the bench, where they sit.
- **The child leads.** His finger can't move it, only keep it company.
- **Nothing is the target.** Until they sit on the bench no word names it. The second walk heads its way and stops well
  short, at a find, so that the end feels like arriving; nothing else points at it. Every morning ends there, so it is no
  prize.
- **He says how they set off,** every time: on all fours, on two feet or on the blanket. They are three ways, not three
  levels: the finds, the surprise, the length and the ending are the same. On the blanket the child leans out instead of
  going off. The app never guesses the way from age or from the firsts, and doesn't keep it.
- For a born child from 9 months, and any older one from the map. A younger one has no card: the game would promise
  something about its body.

### 2. The rules: `PlainsMorning`, pure, in Domain
- A value with its step, how far that has come, and where the child is on a lawn measured in its own widths (`LawnSpot`,
  `PlainsRoute`). The screen gives it seconds, where his finger is, and `goOn()` when the words have been read.
- **Without his finger nothing of his goes on.** The child waits where it is and looks at him, for as long as it takes. So
  does the hand it holds out, and the arms it lifts at the bench.
- **A finger that only rests does nothing.** The grass needs brushing. A find, the hand and the lift each need a new touch:
  what he finishes ends the one before (ADR-0138 §3). Left beside a walking child, it keeps it company as far as it reaches.
- **The child's own acts go on by themselves:** the surprise, letting go, turning round. None starts over words he hasn't
  read.
- **Its hand slips out the moment his goes too far.** Pulled ahead, it sits, once a morning, and only if he is still away
  when the last line has been read. It gets up when its own line has been read and his hand is beside it.
- **The ant crosses a blade of grass he holds,** not his finger, as first designed: in some countries ants sting, and the
  child copies him.
- A button does a part of any step of his, as ADR-0138 §2 has it. Nothing but his hand or a button moves a step of his.
- **No morning is like the last:** another pair of finds, in either order, another surprise and another route. The last one
  is remembered only while the app holds it.
- The numbers are starting values in `PlainsMorning.Pace` and `Reach`, to be tuned when the owner plays.

### 3. The words
- `Games/plains-morning.json`, as ADR-0136 §1 decides. **Seven lines a morning,** an eighth only if the child sits: the
  opening, the way, two finds, the surprise, the hand, the closing.
- **A line comes as its act starts,** so he reads it while his finger is busy. The surprise's and the hand's come after
  what the child did.
- The check for anything sharp is in the opening, with its card. What he finds, the walk to the bench and the lift have no
  line: the picture says them.
- **Never said:** a goal or a distance, praise, what the child can or can't do yet, patience. A test reads every line for
  them. The closing is one pool, true of any morning.

### 4. The length
With his finger beside the child and every line read to its end, they sit on the bench after about 43 seconds, and the last
line has been read by about 48, some 3 seconds either side with the shortest and the longest lines. A tap on the words' card makes
it shorter. A Data test reckons it for every pair, surprise and way in both languages, and fails when a longer line breaks it.

The hints aren't in this. They come with the screen, and each has its own reading time the first time in a game (ADR-0139 §2),
so the screen has to keep them few and short for the morning to stay near this length.

## Rejected
- **The dad follows by himself** when the finger rests, so that a morning always ends: what he should have done would be done
  while he read.
- **The child sets off again alone** when it gets bored at a find: it would end his turn for him.
- **A line for what he finds in the grass, for the stick near the mouth, for the way to the bench:** three more lines are
  15 seconds. The stick never goes near the mouth instead.
- **Sitting down for a quick finger too:** a finger that runs ahead is soon too far away, and one rule can be learnt.
- **"The three-metre mission":** a title with a goal in it.

## Consequences
- The drawings, the screen and the way in from home come in their own pull requests. Until then nothing shows.
- A morning left alone stays where it is.
- A new find or surprise is a case in Domain, and the script doesn't load, nor its test pass, until it has words.
- Nothing is stored, so there is no schema, sync, privacy or `contract/` change.

## Verification status
- No Apple API is used beyond those of ADR-0133.
- In tests: every pair, surprise, route and way ends on the bench, with a finger, with only the buttons, and with a finger
  that keeps pulling. An hour alone moves nothing of his, in any step or once it is done, and neither does a finger left where
  it was.
- Not checked, since there is no screen yet: the feel of the numbers in the hand, and the safety of what will be drawn.
