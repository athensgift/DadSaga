# ADR-0137: "An evening in the Harbour": a rehearsal with a teddy, never finished and never lost

**Status:** Proposed (2026-12-16). The design has the owner's approval of the same day, with its four open questions; this
records it with its rules and its words. Accepted by the owner's merge of its pull request. It changes no other ADR.

## Context
- Every world gets a game (ADR-0136). The Harbour, `w0-harbour`, is the world of a dad whose child isn't born yet.
- There is no child to look after and none may be drawn (ADR-0053 §2), so nothing in the world answers him. The Swamp's
  game works because somebody does.
- **A dad whose pregnancy ended may open this world.** So may one on his own, adopting or with a surrogate, and one who
  comes back from the map with a child of five.

## Decision

### 1. The game
- The dad holds a dress rehearsal on the pier, at dusk, with a teddy that plays the baby. The rehearsal is a card's own
  idea (`q-w0-car-seat`), which every dad gets.
- A little boat brings the crate with the teddy. Then he picks among four: the car seat, a cot full of gifts, the lamp
  that calls his people, a song. Then the two of them look at the sea.
- **After three of the four it ends: one always stays undone,** and the closing words say that's fine. From the first
  rehearsal on, "That's enough for tonight" goes straight to the same ending, with every lamp on the pier lit.
- **The ship never shows,** not even as a light far away. Only the dad says when the child is born (ADR-0053).
- **For any dad who opens the Harbour,** with an opening of its own for one whose child is born.

### 2. The rules: `HarbourEvening`, pure, in Domain
- A value with the stage (`crate`, `choosing`, `rehearsing`, `sea`, `ended`), the act his hands are at and how far it has
  come. The screen gives it seconds, his gesture (`Handling`) and how far his finger moved what he holds (`move(by:)`).
- **Every evening ends, whatever he does.** Untouched, everything goes on at half speed, and after 9 seconds without a
  choice he starts a rehearsal himself: about two and a half minutes. With gestures, about 80 seconds.
- What his finger holds nearly waits for him, so dangling the teddy is a toy. Too quick a move with the teddy stops it and
  it says "Gently"; a gift can be flung. Neither can hold the evening open: the first only slows it, and the second stops
  an act for 6 seconds at most.
- The rules pause the picture for 2.5 seconds after the crate and after each rehearsal. How long a line stays is still the
  narrator's (ADR-0136 §1).
- **No evening is like the last.** Four of the seven gifts are in the cot, the first of them one that wasn't there last
  time, and the rehearsal he starts by himself is first one that was left undone. The evening before is remembered only
  while the app holds it.
- **The gull sits in the car seat only when there is no nest in the cot,** because it moves into the nest and can't be in
  both. So every evening has one of its two jokes to find.
- The numbers are starting values in `HarbourEvening.Pace`, to be tuned when the owner plays.

### 3. The words
- `Games/harbour-evening.json`, as ADR-0133 §3 and ADR-0136 §1 decide for every game. There is one pool of lines for each
  thing that happens, and `HarbourScript.lines(for:on:)` says which, and `opening(isChildBorn:)` the first, so none is forgotten.
- **No line mentions** a partner, a bump, a birth, a due date or the child's name, or promises that a baby or the ship
  comes. "The baby" is the part the teddy plays. Only the opening for a born child may hint that he has already been
  through it.
- The closing lines are true of any evening, even one that stopped in the middle of its first rehearsal.
- **Left out on purpose:** `b-w0-birth-day`, `b-w0-caesarean`, `q-w0-birth-partner`, `q-w0-first-aid`, `q-w0-smoke-free`.
  Labour, emergencies and smoking aren't material for a joke.

### 4. The song
It is the Swamp's lullaby: he tries out here what he sings there. Both use cases ask `SoundtrackRepository.lullaby()`,
which alone knows the track.

## Rejected
- **Packing the hospital bag:** one gesture repeated, a list that asks "did you forget something?" (ADR-0006), and a card
  only a dad with a partner gets (ADR-0054).
- **The lighthouse keeper** who answers boats in the mist: one gesture and few jokes. Its best part is the lamp.
- **The ship as a far light at the end:** a promise the app can't keep.
- **A fourth rehearsal for who wants it:** the game would become a list to finish.
- **Separate words for a dad after a loss:** the app doesn't know, and mustn't ask. Every line has to be fit for him.

## Consequences
- The drawings, the screen and the way in from home come in their own pull requests. Until then nothing shows.
- A new rehearsal, gift or helper is a case in Domain, and the script doesn't load, nor its test pass, until it has words.
- Nothing is stored, so there is no schema, sync, privacy or `contract/` change.

## Verification status
- No Apple API is used beyond those of ADR-0133.
- Not checked, since there is no screen yet: whether it is fun, the pace in the hand, and how long the lines stay when he
  is quick.
