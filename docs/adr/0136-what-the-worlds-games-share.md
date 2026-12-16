# ADR-0136: What the worlds' games share: the words' way to the screen, the screen around the picture, the dad alone

**Status:** Accepted (2026-12-16) by the owner's merge of its pull request. The design it rests on, "An
evening in the Harbour", has the owner's approval of the same day.
It changes **ADR-0133**:
- §3: a line's type, its JSON and the check at load are every game's, not the Swamp's.
- §4: the dad alone, his quiet face, the cot and the lantern are drawn once for every game.
- §7: home has one card and one full-screen cover for whichever game, and each game says for which child it is.
- Rejected, "A framework for other worlds' games": still rejected, but its reason, "there is one game", is gone.

## Context
- **The owner's decisions (2026-12-16):** every world gets a game, starting with the Harbour; the games ship in 1.1
  with the looks. The five are one day across five worlds, each with its own hour, animal and gesture, and none can be lost.
- The Swamp's game holds, under its own name, things that have nothing to do with a swamp or a crying baby: how long a
  line stays, the layout at the fold, the dad's standing figure. A second game would copy them, and five games would
  hold five copies.
- Only one game exists in code. What the Harbour needs is known from its approved design, not from use.

## Decision

### 1. Shared, taken out of the Swamp as it is
| Layer | What | What it knows nothing of |
| --- | --- | --- |
| Domain | `GameLine`: a line's words and its source card | scripts and their pools' names |
| Data | `GameLineDTO` with its mapping, and `GameScriptValidator`: no empty pool, no line blank in a language | which pools a game has |
| Presentation | `GameNarrator`: one line of a pool at a time, never the same twice running while there is another, each long enough to read | when a game speaks |
| Presentation | `GameScreen` over the `PlayableGame` protocol: loading, failure, layout and fold, Close, the ticks, haptics, the screen staying on, VoiceOver's announcement | the picture, the buttons, the rules |
| Presentation | `GameChoiceGrid`, `GameNoteTrail`, `GameDadLook` | what is chosen, sung or held |
| HeroArt | `GameDad` and `GameDadArt` (his figure with a quiet face), a part found by its path, `GameCot`, `GameLantern`, `GameMotion`, `GamePalette` | where he stands and what is in his arms |
| Home | `GameInvitation` and its card, `OpenGame` and its cover | |

- `RockingMeter` and `Handling` are used as they are.
- **Nothing the player sees, hears or feels changes,** nor the order in which chance is asked. The text keys stay, so
  Android's names do too.

### 2. Each game's own
- **Its rules, script, words, gestures, picture and place.** A game is a pure value in Domain, a script with a repository
  and a use case, a view model with its scene, and drawings, as the Swamp's is.
- **No engine and no general "step".** A game calls the shared pieces; none of them calls back into its rules. `PlayableGame`
  is only what the screen around the picture reads and tells: the state, the line, the taps, time, leaving and coming back.
- **What can't be shaped without guessing at the Harbour stays in the Swamp** until the Harbour's own pull request needs
  it: the ending's buttons, the hint with its button, the finger's gestures, the stage's measures, the choice of song.
- **A piece is shared when a second game uses it, its approved design names it, or another shared piece needs it:**
  the cot and the lantern are painted from `GamePalette`, and the lantern's flicker is a wave of `GameMotion` that the
  stage placing it gives. Never for a game that has no design yet.

### 3. Home: one way in
- `GameInvitation` carries the title, the line, the symbol and the game with whoever is in it. `GameInvitation.Game` has a
  case for each game, so a new one that isn't wired fails to compile. Home holds one `OpenGame?`, shows it in one cover,
  and a link closes it.
- **Each game says for which child it is.** The Swamp's rule stays: only a born child, since it draws a baby
  (ADR-0133 §7). A game that draws no child needs none, so the dad (`GameDadLook`) is apart from the child.
- The container still gives home the games in debug builds only (ADR-0133 §11), with one check for all of them.

### 4. What every game keeps from ADR-0133
Always an ending and nothing to lose; nothing stored and nothing earned; no gesture needed; a script outside
`ContentCatalog`, its sources checked by a Data test; figures with no golden until Android draws them.

## Rejected
- **A game engine, or a script of steps that a general player runs:** the Swamp is a baby's calm that rises, the Harbour an
  order the dad picks, the Plains a walk. What they have in common is the frame around them, and that is what is shared.
- **Sharing after the Harbour is built:** the Harbour would start as a copy, and both games would change in one pull request.
- **One script repository, generic over the script:** each is one method and a file name; the check is the part that counts.
- **Checking the source cards at load:** the game would depend on the catalog, which ADR-0133 §3 keeps apart. A test does it.
- **A pair on home for each world** (an invitation, a cover): five optionals, and a link would have to close each.

## Consequences
- The Harbour adds its own files, a case in two enums, and one case in the container.
- A change to a shared piece changes every game: its tests are its own, not the Swamp's.
- If a game isn't fun, deleting it is still deleting its files and its cases.

## Verification status
No new Apple API: every one used was already in the Swamp's game and moves with its code, so none was read again.
Checked before and after the change: two scripted nights word for word, with the tick of each line and every question to
chance (`SwampNightTranscriptTests`, written first and not touched since); the figures' trees, identical; the stage's
pictures, the same to the eye.
