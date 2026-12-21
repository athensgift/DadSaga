# ADR-0147: A quest and a boss have a date the dad sets and changes, by the rule of a first's

**Status:** Accepted (2026-12-21). The owner's decision of the same day, for 1.1: the cards that enter the timeline get a
date he can change, as the firsts already have. iOS here; Android's port is its own PR and follows this.

Changes **ADR-0022** in one thing: an entry's edit from the timeline no longer leaves its date alone.

## Context
Only a first could be dated: its page has a date row (ADR-0104), inside a window made by `UnlockRules.canDate` (ADR-0053 §3).
A quest and a boss took the day they were recorded, and the timeline's editor changed only the note and photos. A dad who
caught up on a bath from last week, or who recorded a boss a day late, could not put it where it happened.

## Decision
1. **One rule for the three kinds.** An entry is never dated after today (by the day: a later hour of today is fine), and not
   before the child's birth day, unless its card is of a world before the birth. That is `UnlockRules.canDate(beforeBirth:…)`;
   a first's own `canDate` calls it. A first keeps its own use cases and page window, which check the exact moment where a
   quest and a boss check the day; making them one is left for a later change. A child who isn't in the family has no birth day to ask, and the entry is only kept
   from the future.
2. **Recording.** The quest and boss sheets get the date row ("Πότε έγινε;" / "When did it happen?"), today to begin with.
   `CompleteQuestUseCase` and `DefeatBossUseCase` take `now` and refuse a day the rule refuses (`ProgressError.dateInFuture`,
   `.dateBeforeBirth`) before anything is stored or any photo written. Closing the sheet after changing only the date asks
   before discarding, as for a note.
3. **Editing.** The timeline's editor for a quest or a boss gets the same row, with the entry's own day in it.
   `UpdateJournalUseCase` takes the day and `now`. A day that did not change is not asked: an entry dated before the rule
   (or of content the app no longer has) keeps its date while its note is corrected, and any later day is allowed.
4. **What follows the date.** Nothing else is stored: the timeline, the saga film and the standing are all derived from the
   events' dates (ADR-0017, ADR-0036), so moving an entry moves it there too. XP, the badge and Undo do not depend on the day.
   A boss still counts once per child.
5. **No new data.** The same field, the same schema, the same copy and sync records: no privacy declaration changes (ADR-0051).

## Consequences
- The "date from a photo" of a first (ADR-0101) is not offered to quests and bosses: it is only a first's.
- Android has the same rule to port (`UnlockRules`, the two use cases, `UpdateJournalUseCase`, the sheets and the timeline
  editor), checked against the Swift core in `contract/` where the rule is written there.
