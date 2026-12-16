# ADR-0144: "Why is it night?", a night in the Kingdom of Why: his hand answers with toys at the night light

**Status:** Proposed (2026-12-17). The owner approved the design and its four open questions on 2026-12-16, and asked for
the game to be built before he had played its second prototype. Accepted by his merge of its pull request. It changes no
other ADR.

## Context
- Every world gets a game (ADR-0136). The Kingdom of Why, `w4-why-kingdom`, is the last: a child from 42 months who asks.
- **A first prototype was played and dropped** (never merged). The "why" was words and his answer was joining stars, so the
  two had nothing to do with each other.
- A second one (`feature/why-prototype`) has the idea below. Its nights read in 60 to 67 seconds, and the owner hasn't played it.
- His rules for every game hold: nothing the dad does happens by itself, and every line can be read (ADR-0138 §1, ADR-0139).
- A dad who makes up answers must not teach a false thing as true. And the card `q-w4-why-hour`
  says the best part is the child's own explanation.

## Decision

### 1. The game
- Bedtime. The child is in bed and looks at the window: why is it night? On a low table glows a small owl, the night light.
  On the rug lie two things out of the toy basket.
- **What his hand does is the answer.** A thing let go anywhere above the rug stands in front of the light and does what it
  does there; then comes his tale about it. The child looks at that: the next "why", and one more thing rolls out.
- **Three "why"s.** From the second on he can ask "What do you think?", once his
  last tale has been told, and after his third answer that is all that is left.
  Then the child moves the first thing he placed, and the owl says the one true thing of the night.
- **Two things at a time, each with an answer written for that very question.** Nothing in sight is refused, and a thing
  used once is part of the picture. He can still slide it along the table, and its shadow goes with it.
- **The bucket stands in front of the light and nothing is ever on or over it,** by anybody. A child may copy a bucket on a
  real lamp. In front of one it is a shadow play.
- For a born child from 42 months, and any older one from the map. A younger one has no card: it would show a future.

### 2. The rules: `WhyNight`, pure, in Domain
- A value with its step, his answers so far and what lies on the rug. The screen tells it what he let go at the light
  (`stand`), what his hand did after that (`doWork`), that he asked (`askBack`), the seconds, and `goOn()` when the words have
  been read. Where a thing stands, how big its shadow is and how dark the room gets belong to the picture.
- **Without his hand nothing of his goes on.** The "why" waits for a thing, the handle for its turn, the bucket for its
  knocks, and the child to be asked, for as long as it takes.
- **His hand may run ahead.** A thing let go while he still reads counts as the next answer, and the words catch up, one
  at a time and none skipped. The alternative, a thing on the rug that does nothing yet, is the thing that tired him.
- What isn't his goes on by itself: the thing that rolls out, the child's explanation, its leaning back. The owl waits until
  the child has finished.
- **One full turn, two knocks or four pushes** are the answer. After that he plays for as long as he likes.

### 3. The words
- `Games/why-night.json`. **A story is a tree of words:** a question, the two things with their movement and their tale, and
  what follows each. Eight ways, 25 lines a story. The game takes another story with no change in code, never the same one
  twice running; with one it starts again.
- **A story that can't be played to its end doesn't load** (`WhyStoryValidator`): every thing on the rug has its answer, a
  thing is used once, every way has three answers, every first thing has its ending, and a movement is one that is drawn
  and can be done there.
- **What marks a line:** a tale starts with "You say:", the child's explanation with "Their explanation:", the truth with
  "The owl:". A tale is impossible on its face, never a believable mistake, and never about health, food or danger. No
  night ends without the owl.
- **The owl's fact has its primary source beside it** in the file (`factSource`), not on the line: no card says it.
- **A "why" is a look, never speech.** The line names what the child is looking at, and the question stands by itself. No
  line says that the child speaks, praises it or compares it. A test reads every line for these.
- The game starts with one story. The other two are written when the owner has played it.

### 4. The length
- Eight lines a night, about 40 seconds when each is read to its end; his hand works while he reads. A Data test reckons it
  for every way in both languages.
- Played on the screen's clock, hints included (ADR-0139 §2), a night takes 42 to 44 seconds when his hand moves while he
  reads, and 65 to 78 when he first reads every line and hint at the slow pace they are timed for. The aim was about 50.
- **The line that said he asks is gone:** the button he has just pressed says the same words. The other lines are shorter than the
  prototype's. The reading time is the same (ADR-0138 §1).

### 5. The drawings
- `WhyStage` and its `WhyBackdrop` in HeroArt's `WhyKingdom/`, drawn from a `WhyPicture` that says where everything is. The
  room has units of its own (`WhyRoom`). Its things are drawn on a `Canvas`, because they move and cast shadows with every
  frame; the child, the dad and the teddy are the app's own figures.
- **A shadow is the thing's own drawing again,** dark, on the wall: on the line from the owl through the thing, bigger the
  nearer it stands to the owl. Nobody draws a shadow by hand, so a new movement has one at once.
- **The light is a toy:** an owl that glows, with no bulb, shade, flame, plug or cord. Nothing stands near enough to touch
  it (`WhyRoom.nearest`, held by a test), and the teddy, which is cloth, stays farther off (`nearestCloth`).
  The dark is a wash over the wall and the bed that never gets black.
- **The child** has its own head, hair and glasses on the preschooler's body in pyjamas, at any age. What it wears in its hair is
  off for the night.
- **The window is one fixed pane in the sloping roof,** past the beam where the wall ends, with no blind and no cord. The
  bed and the table take the whole width, so a window in the wall would be over a bed a child can climb on. The basket
  has no lid: we look down into it.
- **Nothing is knocked on while somebody wears it.** The bucket is the teddy's hat for a joke, and stands beside it before the
  stick comes: a child copies what it sees.
- **The teddy is every game's now** (ADR-0136 §2): `GameTeddyArt`, moved from the Harbour, where nothing about it changes. It
  has one new movement: its face turns to the light. `HarbourTeddyMotion` stays in the Harbour, its only user.
- The dad is cut at his waist by the picture's bottom edge, and has nothing in his hands (`GameDadArt.withFreeHands`).

### 6. The screen and the hand
- The shared game screen (ADR-0136 §3) with the picture above and the words and buttons below. `WhyNightViewModel` picks the
  words; `WhyTable`, a plain value, moves the toys, with every frame of the screen and not 30 times a second, so what he
  carries stays under his finger. Only the picture's own view reads it.
- **Carrying is the toy, not a slot to fill.** From the moment a thing is lifted into the light its shadow is on the wall, large
  near the owl and small near the bed, and the bucket takes the dark and the stars with it as it goes. The light has no
  outline, no arrow and no snap. A thing let go over the rug goes back there, and it was no answer.
- **The handle follows his finger round** and the music box plays only while it turns; covered by the
  bucket it goes on by itself, very quietly. A knock is a real down and up of the
  stick, with a tap in the phone. Both can be done as often as he likes.
- **Each of these has a button,** and the button does with the same code what a finger would, slowly, so a dad who uses it
  sees the same toys move. VoiceOver reads the picture as one sentence of what stands where.
- **Reduce Motion:** things fade to their places, the handle turns by quarters, and nothing goes to and fro.
- "What do you think?" is a quiet button from the second "why" on, and the main one once he has answered three times.
- The way in is the game's card on home. As the other games', it shows in debug builds only.
- There is no sound: the child next to him may be asleep. The music box shows its notes.

## Rejected
- **Joining stars:** his gesture said nothing about the question.
- **A dad who acts after some seconds,** as the design first had it: what he should do would be done while he read.
- **All four things on the rug from the start:** 40 answers and 17 questions a story, most of them forced.
- **A line by the owl after every answer:** three more lines, and a second place to look.
- **The tree in Swift:** a new story would need a release of code, and its words would be in it.

## Consequences
- A new movement is a case in Domain and a drawing. A new story with the same movements is only words.
- A night left alone stays where it is.
- Nothing is stored, so there is no schema, sync, privacy or `contract/` change.

## Verification status
- No Apple API is used beyond those of ADR-0133.
- In tests: all eight ways end, with an hour without a finger nothing of his moves, in any step, and a thumb that hammers
  or runs ahead breaks nothing.
- In tests with the real words: every way is played by finger and by buttons, with and without Reduce Motion, and has the
  length of §4.
- Not checked: whether standing a thing at the light feels like a toy and not like a menu, which is the game's main risk and
  the owner's to say, and the frame rate on a phone.
