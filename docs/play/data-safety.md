# Play Console: Data safety

The answers DadSaga for Android gives in the Play Console's Data safety form, and the reasons for them. It is one of
Android's two privacy declarations; the other is `android/app/manifest-allowlist.txt` (ADR-0083 §7, ADR-0084 §6).

**Status:** version 0, with Android PR 1.1 (the skeleton). Nothing is published: there is no Play listing yet, and these
answers apply from Android 1.0.

A pull request that changes what the Android app stores, asks for or links changes this file, the allow-list and both
privacy pages (`web/privacy`, `web/el/privacy`) together, and adds a row to the log below.

## The answers
| Question in the form | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Data collected | None |
| Data shared | None |
| Is all of the user data collected by your app encrypted in transit? | Not asked: nothing is collected |
| Do you provide a way for users to request that their data is deleted? | Not asked: nothing is collected |
| Privacy policy | `https://dadsaga.app/privacy/` |

The form is required of every app, even one that collects nothing, and it needs the privacy-policy link.

## Why "No" holds
Google's definitions, as read on 2026-11-28 (ADR-0084, Context):
- "Collect" means sending data off the device. Data processed only on the device isn't disclosed.
- A transfer the user starts himself isn't sharing.

What keeps the answer true, and where it is checked:
- **No internet permission.** `:app:checkMergedManifest` fails the build if the release build's merged manifest asks
  for `android.permission.INTERNET`, whichever library brought it.
- **No Google Play services, Firebase, ML Kit or Play Core.** The same task fails on any manifest entry named under
  `com.google.android.gms`, `com.google.firebase`, `com.google.mlkit` or `com.google.android.play.core`.
- **Nothing new without a decision.** Every permission and component in the merged manifest must have a line in
  `android/app/manifest-allowlist.txt`.
- **No cloud backup.** `data_extraction_rules.xml` excludes every domain from `<cloud-backup>`, and the same task checks
  that it does. Device-to-device transfer is left as the system does it and isn't promised; it is a transfer the user
  starts, between his own phones.

All of it runs in `android-tests`, a required check on every pull request.

## What the app handles today
| | |
|---|---|
| Stored on the device | Nothing: the skeleton has no code |
| Permissions | None |
| Components (activities, services, receivers, providers) | None |
| Libraries in the app | None; the Kotlin standard library arrives with the first code |
| Sent off the device | Nothing |

## Log
| PR | What changed | Allow-list | Privacy pages |
|---|---|---|---|
| 1.1, the skeleton | This file; the manifest check; cloud backup off | Empty | Not changed: the app stores nothing, asks for nothing and can't be installed by anyone. The Android section of both pages arrives with the first PR that stores something (the store and photos, PR 2.2), saying from which version it applies |

## To check in the Console
When the listing is created: that the form's questions still read as above, and that an app declaring no collected data
is asked nothing more.
