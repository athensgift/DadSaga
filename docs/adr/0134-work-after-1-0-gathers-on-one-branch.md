# ADR-0134: Work after 1.0 gathers on `feature/1.1` until both stores approve 1.0

**Status:** Accepted (2026-12-15, by the owner). It ends when `feature/1.1` is merged into `develop`.
Changes ADR-0083 §2, for this one period: where feature branches start, and how 1.0's release branches reach `develop`.

## Context
- Both 1.0 apps wait for review. Their release branches merge into `develop` only after approval (ADR-0083 §2).
- 1.1 needs what those branches hold: the stores and copies 1.0 wrote, and the names it froze.
- A pull request of `release/android/1.0.0` fails its check while `android/contract-pending.json` lists a golden
  (ADR-0083 §6), so the first 1.1 pull request couldn't be merged before it. Four were open, each stacked on the last.

## Decision
1. **`feature/1.1`, cut from `develop`, is where 1.1 gathers.** Feature branches start from it and their pull requests
   go into it, each reviewed as before. `develop` takes nothing from 1.1 meanwhile.
2. **Both 1.0 release branches are merged into it**, with merge commits. The branches themselves stay as they are until
   the end: they alone can give a new build of 1.0. A fix made on one is merged into `feature/1.1` again.
3. **When both stores have approved 1.0**, each shipped commit is tagged on its release branch, and one pull request
   merges `feature/1.1` into `develop` with a merge commit, never squashed or rebased. It carries both release branches,
   so they get no pull request of their own, and are then deleted with `feature/1.1`.
4. **A serious fault in a released 1.0** is a hotfix from its tag (ADR-0083 §2), merged into `feature/1.1` while that
   exists, and it holds nothing of 1.1.

## Consequences
- Pull requests into `feature/1.1` run the same CI. The release builds run on a push to `develop` only, so for 1.1 they
  first run after the last merge.
- The required checks guard `develop` alone: on `feature/1.1`, waiting for green is ours to keep.
- The website is published from `develop`, so a change in `web/` is not public until the last merge. The privacy pages'
  line on a child's look would then be public before 1.1 is: decide at that merge whether it waits for the release.
- If one store takes much longer than the other, 1.1 waits outside `develop` for both.

## Alternatives
- **Keep the pull requests stacked:** each new one rests on all before it, and work side by side has no common base.
- **Merge the release branches into `develop` before approval:** `develop` would hold a 1.0 that may still change.
