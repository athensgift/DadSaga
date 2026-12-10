# ADR-0116: The iOS identifiers are `app.dadsaga`, under the organization's team

**Status:** Accepted (2026-12-10, by the owner). Changes the App Group's name in ADR-0023 and the iCloud container's in
ADR-0065, and fills in the team ADR-0051 §4 left open.

## Context
- The organization's account (FAFOUTIS BROTHERS E.E.) is active. Until now the app was put on the owner's phone with a
  free team, whose profiles last seven days.
- Apple refused to register `group.com.athinodoros.dadsaga` for the organization: "not available". The likely holder is
  the free team that signed the earlier builds; this was not confirmed.
- Android's application id is already `app.dadsaga` (ADR-0084).
- A bundle id can't change after the first upload to App Store Connect, and nothing has been uploaded (ADR-0060).

## Decision
1. **Identifiers:** the app is `app.dadsaga`, the widget `app.dadsaga.widget`, the App Group `group.app.dadsaga`. All
   three are registered to the organization.
2. **Team:** `DEVELOPMENT_TEAM` is `23ZJ9LTFML` in `project.yml`, for every target, with automatic signing.
3. **iCloud:** the container of ADR-0065, not created yet, will be `iCloud.app.dadsaga`.

## Consequences
- A development build lasts a year on a registered phone.
- To iOS this is a new app: it installs beside the old one and sees none of its data. A saga moves with Export and
  import (ADR-0057). No migration code: only development builds used the old identifiers.

## Alternatives
- **Keep `com.athinodoros.dadsaga`** and get the group released by the old team, perhaps through Apple's support: an
  unknown wait, for a name that isn't the company's.
- **Rename only the App Group:** the bundle ids might have been refused too, and would differ from Android's for good.
