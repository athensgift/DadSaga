# ADR-0143: "Off to the puddles", a rainy day in the Land of No: he holds out two, the child answers, and the puddles pay

**Status:** Proposed (2026-12-16). The design has the owner's approval of the same day; this records it with its rules, its
words and the cuts that keep it short. Accepted by the owner's merge of its pull request. It changes no other ADR.

## Context
- Every world gets a game (ADR-0136). The Land of No, `w3-no-land`, is for children of 24 to 41 months, and its cards are
  about the "no" and about two choices.
- **The risk is dullness before the puddles.** The owner had already taken the coat out, and left two rounds. He tired of a
  game whose reward came after 72 seconds and not of one at 43.
- **His rule for every game:** nothing the dad does happens by itself, and every line and hint can be read (ADR-0138 §1,
  ADR-0139 §2). The design was older than the rule: the dad asked "no hat, then?" after four seconds, and held out two by
  himself after three noes.

## Decision

### 1. The game
- The child sits on the porch's low step with its coat on. He holds out two pairs of boots, one in each hand; it chooses, and
  each boot goes on the foot it holds out, the other one. He holds out two hats: "no" to both. It wants the beach bucket.
  Then down the step, and into every puddle side by side, until none is left. The goat takes the last one, on its own
  side of the fence. A towel, and the wet things on their pegs.
- **The one rule of his finger:** a piece held out beside the child is an offer, a piece pushed onto it gets a "no". Insisting
  never works, and nothing is lost by it.
- **The "no" is a toy, never a word.** Five costumes (`RainRefusal`): a palm, the whole head, a noodle, somewhere else, a coat
  stand. Each grows as the piece comes near and melts as it goes back. So it is true of a child who doesn't speak.
- For a born child from 24 months, as it is drawn on its feet in the yard. Whom that leaves out is a known limit, which the
  owner accepted.

### 2. The rules: `RainyDay`, pure, in Domain
- **What the child chooses is drawn before he offers anything,** so neither order, side nor waiting can matter. The card
  promises nothing, and neither does the game: one answer to the boots, and two noes to the hats.
- **Without his finger nothing of his goes on.** The child's answer, the way down the step and the goat's turn are theirs, and
  none comes over words he hasn't read (`advance(seconds:isRead:)`).
- **In the yard a tap goes into the nearest puddle that has water,** about once a second at most: one tap waits and the others
  are dropped, so the picture can't flash. A long press throws three times the water. About one tap in four, never the first,
  the child prefers another puddle; a button points at none, so after it the child never does. The water that has gone is the
  only measure: no clock and no count.
- **No day is like the last:** other boots, another coat, another set of noes, another way to choose, another yard. The last
  one is remembered only while the app holds it.
- **Every day the same:** the wrong feet, the bucket, the goat with the woolly hat, and the goat's puddle.

### 3. The words
- `Games/rainy-day.json`, as ADR-0136 §1 decides. **Nine lines a day,** and at most three more: two for the noes he pushes for,
  one in the yard for the long press or for the other puddle. If he tries to swap the boots, one for that.
- **"No hat, then?" is in the line of the two noes,** not a step with a button: it would have been a line, a hint and an act
  before the puddles.
- **Two lines stand for a hint:** the choice says that the boots go on one by one, the two noes that it looks at the bucket. A
  hint has its own reading time, so while he dresses there is one, about holding out two.
- **Never said:** anything the child says, praise, what it can do, why choices are good, thunder. A test reads every line.
- The lines about safety name cards of this world: the towel, the bucket kept upside down, ten slow breaths on a bad day.

### 4. The length
With every line and the porch's hint read to its end, the first puddle comes within 40 seconds, also when he first pushes a
piece onto the child, as in every dress-up game. The yard's hint holds nothing back: he can stamp while he reads it. At a
hand's pace on the screen it is 37 to 38 seconds, the towel comes after 60 to 63, and the closing words have been read by
about 70. A tap on the words' card makes it shorter. A Data test reckons it for many days in both languages, and a
Presentation test plays the screen: both fail when a longer line breaks it.

### 5. Safety, in the rules
Puddles only, on the house side of the fence, none above the ankle. They go in side by side, each time. The goat never
comes to their side. The child wears no hood, cord or scarf. The rest is the drawings', in `NoLandStage`:
- **The bucket's rim is above the eyes and the glasses** on every child's hair, by a test. A headband comes off with it, or it
  would look like a strap.
- **The hand that holds his finger stays below the shoulder's line,** and in a hop both go up and come down together.
- **The goat and its puddle are behind the fence.** At the end the boots and the bucket are upside down by the door, and the
  child is in a towel.
- **A piece he pushes stops at the "no"** and never covers the child's face.
- **The splash never lightens or darkens the picture:** pale drops on the glass, at most one splash a second. With Reduce
  Motion nobody hops: they stand beside the puddle, and then in it.

### 6. The screen: `RainyDayView` in the games' shared frame
- **One finger, and three things it does:** it drags a piece, taps a puddle, or holds for a bigger splash. A tap on a piece
  puts it in his hand too. In the yard a drag leads them, and each puddle on the way gets one splash.
- **Two hints in all,** one for the porch and one for the yard, each read once. Boots and bucket have none: the line says it.
- **A held finger never splashes by itself:** it counts to three, and they go in when he lifts it. If the system takes the
  touch, nothing comes of it, and a finger still down from the step or the button before counts only once it is lifted.
- **Water, thud and drops come as they land,** not with the tap. The thud is a firm tap on the phone, with the app's setting.
- **Every act has a button,** the long press too. None of them points at a puddle: they go to the fullest one.
- **With Reduce Motion** they are drawn from one place to the next, and each picture fades into the other.
- **The way in** is home's card in the Land of No, for a born child that has reached it or is past it. Debug builds only
  (ADR-0133 §11).

## Rejected
- **Boots and hats one after the other without a choice of his where to hold them:** the offer is the game.
- **An insisting hand that sometimes wins:** it would make pushing worth a try.
- **A line for every "no" he pushes for:** whoever pushes most would wait longest for the puddles.
- **A second way to the puddles, in his arms:** the owner wants one way and no question.
- **A button for insisting:** a dad with buttons gets his two noes from the hats.
- **Sound:** it would be the app's first effect, would stop a podcast and could wake a child.

## Consequences
- A day left alone stays where it is.
- A new "no" or a new way to choose is a case in Domain, and the script doesn't load, nor its test pass, until it has words.
- Nothing is stored, so there is no schema, sync, privacy or `contract/` change.

## Verification status
- No Apple API is used beyond those of ADR-0133.
- In tests: every day ends on the porch with a hand that pushes, a thumb that hammers and only the buttons; an hour alone
  moves nothing of his; a hundred noes cost nothing.
- The whole screen was drawn off a device at each step, upright, on its side and as wide as an open iPhone Duo.
- Not checked: a game played on a simulator or a phone, the fold, VoiceOver by ear, and the feel of the numbers in a hand.
- The drawings were checked as pictures against the AAP's, the CPSC's, the CDC's and the NHS's pages.
