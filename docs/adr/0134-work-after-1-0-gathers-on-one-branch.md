# ADR-0134: Work after 1.0 gathers on `feature/1.1` until both stores approve 1.0

**Status:** Accepted (2026-12-15, by the owner). It ends when `feature/1.1` is merged into `develop`.
Changes ADR-0083 §2, for this one period: where feature branches start, and how 1.0's release branches reach `develop`;
and §5: the required checks guard `feature/1.1` too.

## Context
- Both 1.0 apps wait for review. Their release branches merge into `develop` only after approval (ADR-0083 §2).
- 1.1 needs what those branches hold: the stores and copies 1.0 wrote, and the names it froze.
- A pull request of `release/android/1.0.0` fails its check while `android/contract-pending.json` lists a golden
  (ADR-0083 §6), so the first 1.1 pull request couldn't be merged before it. Four were open, each stacked on the last.

## Decision
1. **`feature/1.1`, cut from `develop`, is where 1.1 gathers.** Feature branches start from it and their pull requests
   go into it, each reviewed as before, against `feature/1.1`. `develop` takes nothing from 1.1 meanwhile.
2. **Both 1.0 release branches are merged into it**, with merge commits. The branches themselves stay as they are until
   the end: they alone can give a new build of 1.0. A fix made on one is merged into `feature/1.1` again.
   - The merge is made on a feature branch cut from `feature/1.1`, and that branch gets the pull request. On one from
     the release or hotfix branch itself, GitHub would delete the branch on merging, and an Android one would fail the
     pending list's gate while the list isn't empty.
   - Such a pull request, and the last one (§3), are merged with a merge commit, never squashed or rebased: the tagged
     commits reach `develop` only through them.
3. **Each app is tagged at its own approval or rollout**, as ADR-0083 §2 says. When both stores have approved, one pull
   request merges `feature/1.1` into `develop`. It carries both release branches, so they get no pull request of their
   own, and are then deleted with `feature/1.1`. Before it, both tags and both release branches' tips are checked to be
   in `feature/1.1`'s history (`docs/RELEASE.md`, step 8).
4. **A serious fault in a released 1.0** is a hotfix from its tag (ADR-0083 §2) and holds nothing of 1.1. While
   `feature/1.1` exists, the hotfix is merged into it, as in §2.

## Consequences
- Pull requests into `feature/1.1` run the same CI. Of `develop` and `feature/1.1`, only a push to `develop` runs the
  release builds, so for 1.1 they first run after the last merge.
- Since 2026-12-15 the ruleset "Gitflow: protect develop" covers `feature/1.1` too (ADR-0083 §5): a pull request with
  the three required checks, no deletion, no force push, and merge commits alone on both. `feature/1.1`
  must be taken out of the ruleset before it is deleted at the end (§3; `docs/RELEASE.md`, step 8).
- The pending list's gate (ADR-0083 §6) runs for 1.0 on pushes to `release/android/1.0.0`, not on a pull request.
- The website is published from `develop`, so a change in `web/` is not public until the last merge. A fix the site
  needs before that goes to `develop` in a pull request of its own, and `develop` is merged into `feature/1.1`.
- The privacy pages' line on a child's look would be public before 1.1 is: decide at the last merge whether it waits
  for the release.
- If one store takes much longer than the other, 1.1 waits outside `develop` for both.

## Alternatives
- **Keep the pull requests stacked:** each new one rests on all before it, and work side by side has no common base.
- **Merge the release branches into `develop` before approval:** `develop` would hold a 1.0 that may still change.
