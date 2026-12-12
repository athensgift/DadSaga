# ADR-0113: Android's links: a `dadsaga://` filter on a `singleTop` `MainActivity` that sends a second instance's link on to the first, the root's inbox, unsaved work read from the view models' state, the weekly note's tap opening its quest

**Status:** Accepted (2026-12-10; proposed 2026-12-10), with the pull request that builds it: Android roadmap step 3.2, one pull request, as
ADR-0111 §1 planned. It is parity with iOS's links (ADR-0023, ADR-0024, ADR-0050 §4), with Android's own mechanisms where
the platform differs.

Changed by ADR-0123 (§1: a link that is handed to home also closes the film sheet).

It changes:
- **ADR-0111 §9:** a tapped note's intent carries its link as its data (`ACTION_VIEW`), not as the extra
  `app.dadsaga.extra.LINK`, and the tap opens the quest. The extra stays in the alarm's own intent.
- **ADR-0096 §8:** `MainActivity` gains a second intent filter, `launchMode="singleTop"` and `onNewIntent`.
- **ADR-0050 §4, ADR-0061 §2 (on Android):** the holds come from the view models' state, not from a guard in the view;
  "My family" doesn't hide the tabs (ADR-0108), so the root brings it forward when a link waits for it alone.
- **ADR-0105 §8 (on Android):** the timeline has no `linkWillOpen` or `isOpeningLink`: it hears that its tab went (§6).
- **ADR-0109 §8:** `setTabsHeld` also holds links.
- **ADR-0083 §7, ADR-0084 §6:** the allow-list lists each URL another app can open DadSaga with.

It builds what ADR-0023, ADR-0024 and ADR-0084 §7 ask of a link and a tapped note, and what ADR-0103, ADR-0106 and
ADR-0108 left to 3.2.

## Context
- `AppLink` and its contract replay exist in `:application`; the weekly note carries its link, which nothing read.
- On iOS a hold is registered by a view (`UnsavedChangesGuard`) and a tap may come before the scene
  (`NotificationInbox`). On Android the editors' drafts live in view models, which outlive a rotation and a tab switch
  while the composition doesn't; and the Activity makes the root before it reads its intent.
- A link is untrusted: any app on the phone can send `MainActivity`, an exported Activity, any intent by name.
- A link only opens a screen; it never records (ADR-0006, ADR-0023).

## Decision

### 1. What is in this pull request
The filter and `MainActivity`'s reading of it; the root's inbox; `UnsavedWork`; home's `receive` and `open`; what a link
closes on the other tabs; the note's tap. No permission, library, stored field, string or Swift change.

### 2. The way in
- **The filter:** `VIEW`, `DEFAULT`, the scheme `dadsaga` and `AppLink`'s three hosts, `quest`, `moment` and `child`. No
  `BROWSABLE`: nothing on the web opens the app, so a browser doesn't either (another app's web view may still pass a
  page's link on, as that app). DadSaga's own senders (the note, 3.3's widget) use
  `MainActivity.linkIntent`, which names the Activity, so no other app can take their link.
- **`singleTop`, and one screen kept by `MainActivity` itself.** `singleTask` is the textbook answer, and was tried first:
  on the emulator it closed the camera each time the dad left for the home screen and came back by the app's icon, as
  the system clears what is above a `singleTask` root. That is ordinary use, and it loses his photo. With `singleTop`
  a second `MainActivity` can start in two cases, each two roots on one saga, and `onCreate` closes it
  (`closeIfSecond`, when it isn't its task's root):
  - a link another app sent, over the camera or inside that app's task: it finishes, then sends the link on with
    `linkIntent`, whose `CLEAR_TOP` brings the first one forward and gives it the link. It finishes first, as the link
    would otherwise come back to it, the topmost;
  - the icon, over a camera in a task that a link started, because Android compares the icon's intent with the link's: it
    finishes, and the camera is there again.

  A link is sent on once: an intent that already has `CLEAR_TOP` is never sent again, so a task whose root isn't
  `MainActivity` can't make it loop.
- **A link tapped while the camera or the picker is open closes it.** The dad chose to leave it; a sheet with unsaved
  words stays, and the link waits for it.
- **The build rule:** `ManifestRules` read no intent filter, so a new link would have passed unseen. Each scheme and host
  of a filter is now an entry, `link dadsaga://quest browsable=false`, listed like a component; so is a type of file a filter opens.

### 3. Reading the intent
`MainActivity` reads the action and the data, never an extra: reading one unparcels them all, and a sender can put there
a class the app doesn't have, which throws. `onNewIntent` always reads its link. `onCreate` reads it only with no saved
state and without `FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`: a rotation, a killed process and Recents each bring the
intent of a link already opened. No link is stored: one that waits is gone if Android ends the app, as the words it
waits for are.

### 4. The root's inbox and `UnsavedWork`
- `RootViewModel.open(url)` is iOS's: what `AppLink.of` refuses is ignored, and so is any link while onboarding shows. The
  newest link waits while the app loads, while the store can't be opened, and while anything is held; then Adventure is
  selected and home gets it. Onboarding, a start over and an import drop it. There is no `NotificationInbox`.
- **`UnsavedWork`** holds a set of scopes, one for each place that can lose work. Each tab's view model gives it a flow made
  from its own state (`follow`), so a hold can't outlive what it describes, and a rotation ends none:

  | Scope | Held while |
  |---|---|
  | `HOME` | the sheet has unsaved changes, or home saves (an Undo and a title card's close too) |
  | `TIMELINE` | the editor has unsaved changes or saves |
  | `FAMILY` | "My family" is open with unsaved changes, or saves |
  | `DATA_TRANSFER` | a copy is made, saved or imported (`setTabsHeld`) |

  The hero, the wardrobe, the preferences and the reminder save at once and hold nothing, as on iOS.
- **"My family"** is the one editor the dad can leave for another tab with changes in it. While a link waits for it
  alone, the root selects Settings, where the page is. With an editor open elsewhere too, the dad stays in front of that
  one first: the root never switches tabs under an open sheet (ADR-0061 §2). If he leaves "My family" again, the link
  goes on waiting, silently (ADR-0050).

### 5. Home
- `receive` runs in the view model's scope under `collectLatest`: a rotation can't cancel it halfway, and a newer link ends
  an older one's wait or read, which then opens nothing.
- `open` is iOS's: the sheet closes, the link's child shows in their current world (`HomeChoice.openChild`), and from what
  its own read brought the quest's sheet or the first's page opens, if that child is still the one chosen and the dad
  has opened no sheet meanwhile. An unknown child is the first child. A quest or first that is gone, or a quest
  not offered to this child, opens no sheet.
- A link to the quest already open finds the same sheet hiding: `GuardedSheet` shows it again.

### 6. The other tabs
iOS tells each tab that a link will open. Here the tab hears that it no longer shows, which it already did. These are
modal, so only a link can take the dad away from one, and none is there when he comes back: the timeline's clean editor,
its deletion's question and its "Couldn't delete"; Settings' "Start over?" and mail fallback; "My family"'s deletion's
question. "Export and import" already closed on leaving, its import's question with it. Other pages stay open.

What a screen keeps open itself (a photo, a date or time picker, a row's menu, a first's "Delete?") is in saved state,
not in a view model. `rememberUntilLink` names it after the number of links opened (`RootViewModel.linksOpened`), so a
link ends it on every tab, on screen or saved with a tab the dad was taken from, even if home then finds nothing to
open. Proved by `UntilLinkDeviceTests`.

### 7. The weekly note's tap
`ReminderNotifier` takes `linkIntent`, so a tap is the same intent as any link of the app's own, and opens the quest's
sheet with the app closed, behind or in front.

### 8. Untrusted input

| Input | What happens | Proved by |
|---|---|---|
| Another scheme or host, a link in a browser | never reaches the app | `LinkIntentDeviceTests`, `ManifestRulesTests` |
| Malformed, another host, no child, a bad id, half a million characters, sent by name | ignored, with no message and no log | `RootLinkTests`, `ContractAppLinkTests`, `LinkIntentDeviceTests` |
| Well formed, for a child, quest or first that isn't there, or a quest not offered | Adventure, with no sheet | `HomeLinkTests` |
| Any link | records nothing | `HomeLinkTests`, whose writes fail the test |
| A link over unsaved work | waits | `HomeLinkTests`, `RootLinkTests`, `TimelineEditorTests`, `SettingsViewModelTests` |

There is no length limit: the parser is linear, and Android limits an intent's size.

### 9. Privacy
Nothing new is stored or sent. A link holds random ids, never a name. The allow-list gains three `link` lines,
`docs/play/data-safety.md` is version 18, and both privacy pages say what a link is and what it can't do.

## Rejected
- **`singleTask`:** it closes the camera when the dad comes back by the icon (§2).
- **A second, invisible Activity for links:** one more exported component, and the same hand-over to write.
- **The link in an extra:** §3.
- **Holds registered from composables:** a rotation would end one and let the link through.
- **Saving a waiting link:** it would open again after a restore.
- **Disabling the tabs while a link waits:** it would change "My family" for a dad who never sees a link wait.

## Deferred
- The widget's links: 3.3. The film's sheet among what a link closes: 4.4.
- Opening a copy by tapping its file (ADR-0109): the owner's wish, another filter and another kind of trust.

## Consequences
- A tapped weekly note opens its quest on Android, as on iOS, and never costs the dad his words or a save under way.
- 3.3's widget needs only `MainActivity.linkIntent`.
- `MainActivity` guards its own single instance: a new way to start it has to keep §2's cases in mind.
