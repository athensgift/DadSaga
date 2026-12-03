# ADR-0102: Done cards fold to one row on home

**Status:** Proposed (2026-12-03). The owner asked for it (first parked for 1.1 on 2026-12-01, wanted now, on both
platforms). iOS in this PR; Android follows in its own PR (parity item in `docs/ROADMAP.md`). Changes ADR-0020 and
ADR-0055 §1: a folded done card hides its tip's marker and its skill until opened. Shares ADR-0053 §5's visit.

## Context
- Home lists the shown world's quests and bosses as full cards: icon, title, description, skill, tip, and a "done" line
  once done ("Το έκανες 3 φορές", "Νικήθηκε · badge"). As the dad works through a world, the cards he has done fill the
  screen and push what's left down.
- Quests repeat, so their count grows; a boss is recorded once per child. Firsts are not cards on home: they are the
  family's moments, in their own section with their photos (ADR-0015, ADR-0042).
- The counts are already in `HomeOverview` (`questCompletions`, `defeatedBossIDs`): nothing new is needed below
  Presentation.

## Decision
1. **What folds:** a quest done at least once for the shown child, and a boss recorded for that child, situational
   bosses inside "When life changes" included. Firsts don't: they are moments, not cards, and a captured first already
   shows as its own record with its photos.
2. **The folded row:** the card's icon, its title (with "BOSS" for a boss) and its done line, the same line the whole
   card shows: for a quest "Το έκανες N φορές" / "Done N times" (catalog plurals, `Done %lld times`), for a boss
   "Νικήθηκε · badge" or, situational, "Ήσουν εκεί · badge" (ADR-0079). Only how many times he did it, never a
   streak, a date, a penalty or a deadline (ADR-0006). A chevron marks that it opens, except at the accessibility text
   sizes, where it would stand alone on a line. The description, skill and tip's marker (ADR-0020, ADR-0055 §1) wait in
   the whole card.
3. **Order is kept.** A done card stays where it was; it only takes less room. Moving it to the end right after its
   celebration would make the list jump under the dad's finger.
4. **Opening:** a tap on the row shows the whole card in place; a tap on the whole card opens its sheet as before. An
   opened card stays whole through reloads and saves until home's visit ends: home opened again, another child chosen
   or another world shown, by the dad or by a link from outside, the same visit that closes "When life changes"
   (ADR-0053 §5, `homeVisit`). Recording an opened quest again folds it back, giving the room to what's left; an Undo
   of that record leaves it folded (its count is still one or more), and an Undo of a quest's only record shows it
   whole again, not done. Nothing is stored.
5. **Accessibility:** the row is one VoiceOver element, a button, read as its title, badge and done line, with the
   hint "Shows the whole card" / "Δείχνει ολόκληρη την κάρτα". It follows Dynamic Type: the icon tile scales and, from
   the accessibility sizes, its parts stack (`AdaptiveStack`, `CardTitle`). Row and whole card are one button whose
   label changes, so VoiceOver's focus stays on it as it opens. Opening, and folding back after recording again,
   animate with home's spring, none with Reduce Motion (`motion(_:value:)`); a card that folds or unfolds because a
   load changed what is done (a first record, behind its sheet; an Undo) changes with the load, as every card does.
6. **Where it lives:** `CardModel.doneLine` (was `footnote`) and `isDone`; `HomeViewModel.isFolded(_:)`,
   `open(doneCardID:)` and `openedDoneCardIDs`; `DoneCardRow` in DesignSystem beside `QuestCard`. No new use case,
   query, stored field or framework: the privacy pages and manifests don't change.

## Consequences
- Home's list gets shorter as the dad does more, and the cards still to do stand out.
- A done card's description and tip are one tap further away; its sheet is two taps away.
- Android does the same in its own PR, with this ADR as the reference.
