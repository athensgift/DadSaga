# ADR-0129: The timeline reads its children with its entries, through one query, on both platforms

**Status:** Accepted (2026-12-13, owner). It changes **ADR-0105** §3 (`TimelineUseCases` without `getProfile`) and its Context
(`GetProfileUseCase` among what the timeline uses).

## Context
ADR-0028 §1 says a screen reads through one query use case. The timeline read two on both platforms: `GetProfile` for
the children of its filter, then `GetTimeline` for the entries (`TimelineViewModel.load()` on iOS, `fetch()` on
Android). ADR-0105 recorded Android's two reads as a copy of iOS's; no ADR recorded iOS's. The architecture audit of
2026-12-12 (S15) found it. The two reads were also two reads of the store: a change between them (a sync, a child
removed in another tab) could give a filter whose children don't match the entries shown.

## Decision
1. `GetTimelineUseCase.execute()` returns a `FamilyTimeline`: the profile's children, in the profile's order (those
   removed from the family apart, ADR-0065 §4), and the family's entries, newest first. Both come from the one
   `WholeSagaRepository.readAll()` the use case already made. No saga: no children and no entries.
2. The timeline's presenter (`TimelineViewModel` on both platforms) no longer takes `GetProfileUseCase`; Android's
   `TimelineUseCases` loses `getProfile`. The other screens keep theirs.
3. The contract's `screen-queries.json` (rules and smoke) records each saga's `timeline` as `{childIDs, entryIDs}`,
   and Android replays both lists (ADR-0084 §3).

## Consequences
- The filter's children and the entries are the same read of the saga, as home's overview already is.
- What the screen shows is unchanged.
