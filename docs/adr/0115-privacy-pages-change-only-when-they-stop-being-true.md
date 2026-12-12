# ADR-0115: The privacy pages change only when something they say stops being true or complete

**Status:** Accepted (2026-12-10; proposed 2026-12-10), for the owner to accept with its PR, #194. Changes ADR-0051 §1, ADR-0083 §7 and
ADR-0084 §6.

## Context
- ADR-0051 §1, ADR-0083 §7 and ADR-0084 §6 make every new stored field, library, permission or component change both
  privacy pages (`web/privacy`, `web/el/privacy`), whatever it means for the reader.
- So every PR added text. By 2026-12-10 the English page had about 3,700 words, 2,166 of them in the Android section,
  which named libraries, files and components.
- The owner asked that day for one compact policy for both apps. PR #194 rewrote the pages that way, without the
  section per app that ADR-0083 §7 asks for.

## Decision
1. **The declarations always change**, in the same PR, as before:
   - iOS: both privacy manifests and the App Store label;
   - Android: the merged-manifest allow-list and `docs/play/data-safety.md`.
2. **The pages change only when something they say stops being true or complete**: for example a new kind of personal
   data, a new use of it, a new place it goes, a permission the dad is asked for, or a change in what deleting removes.
   Both languages change in the same PR as the app. A new library, file or component that changes none of this leaves
   the pages alone.
3. **One policy covers both apps.** A difference between them is a line or a row in its table, not a section per app.
   When a change reaches the apps at different times, the page names the app, and the version if it needs to.
4. **Technical detail** goes in `docs/play/data-safety.md` or an ADR, not on the pages.

## Rejected
- **The old rule with a word limit:** it would still ask for text that tells the reader nothing.
- **Checking the pages only at a release:** the site deploys from `develop`, and a missed change would be found late.

## Consequences
- Each PR that changes what an app handles still asks whether the pages are true and complete; the answer can be "yes".
- The reviewers check that answer, not whether the pages' files changed.
