# The Play store listing

The text of DadSaga's main store listing on Google Play, kept here so it can be reviewed and changed in a PR and pasted
into the Play Console. The App Store's listing is `docs/appstore/`; this one starts from it and says only what Android
1.0 does.

| File | What it holds |
| --- | --- |
| [`en-US.md`](en-US.md) | English (United States): the default language of the listing |
| [`el.md`](el.md) | Greek (el-GR): a translation of it |
| [`icon.png`](icon.png) | The app icon, for both languages |
| [`feature-graphic.png`](feature-graphic.png) | The feature graphic, 1024 × 500, for both languages: it has no text |
| `screenshots/<locale>/phone-1080x1920/` | The phone screenshots, `NN-name.jpg` in the order they are uploaded |

## The fields

Play counts characters, not bytes, so a Greek letter counts as one. Each file writes its counts in the field's heading.

| Field | Limit | en-US | el | Where it goes in the Console |
| --- | --- | --- | --- | --- |
| App name | 30 | 7 | 7 | Grow users → Store presence → Store listings → Default store listing → App details |
| Short description | 80 | 78 | 77 | The same page; the first lines a visitor sees under the screenshots |
| Full description | 4000 | 2771 | 3234 | The same page |

The Greek text goes in the same page's "Manage translations" → "Add your own translation text" → Greek (el-GR).

Count again after any change. A count is the length of the text inside the block, newlines included, with no newline
at the end:
`python3 -c "import sys; print(len(sys.stdin.read().rstrip('\n')))" < field.txt`.

The full description is plain text: Play would render some HTML, and none is used. Play has no keywords field; it reads
the name and both descriptions.

Not in these files:
- **Release notes** ("What's new", 500 characters per language): they go with each release, in Test and release.
- **Contact details, category, tags, App content and the content rating**: set when the app was created (2026-12-01).
  The privacy-policy link is `https://dadsaga.app/privacy/` (`docs/play/data-safety.md`).

## The icon

`icon.png` is iOS's icon (`App/Resources/AppIcon.icon`, ADR-0025) without its glass, the drawing Android's launcher icon
is made from. It keeps to [Play's specification](https://developer.android.com/distribute/google-play/resources/icon-design-specifications)
(read 2026-12-10): 512 × 512, a 32-bit sRGB PNG of at most 1024 KB, the full square with no transparency, rounded corner
or shadow, which Play adds itself.

`./gradlew check` fails when iOS's icon changes and this file doesn't. To draw it again, from `android/`:
`DADSAGA_RECORD_PLAY_ICON=1 ./gradlew -p build-logic test --tests '*PlayIconTests' --rerun`.

## What the text keeps to

- **Play's metadata policy:** no "best" or "#1", no price or promotion ("free", "sale"), no other store or app named,
  no testimonials, no keyword lists. The name is the app's name alone.
- **The rules of the game:** no streaks, no penalties, no deadlines, nothing compared
  ([ADR-0006](../../adr/0006-no-pressure-game-design.md)); titles, never XP
  ([ADR-0055](../../adr/0055-dad-titles-instead-of-levels.md)); every world open, age only sets the current one
  ([ADR-0061](../../adr/0061-map-and-settings-tabs-and-every-world-open.md)). Calm wording, and the guides called
  general information, not medical advice. The same card, world and title names, and the same sentences where they
  fit, as `docs/appstore/` and the site.
- **Google's health disclaimer** (ADR-0084 §6, Play's Health Content and Services policy): a health app that isn't a
  regulated device says in its description that it "is not a medical device and does not diagnose, treat, cure, or
  prevent any medical condition", and reminds users to ask a healthcare professional. Both descriptions end with it, in
  the cards' calm words, next to the midwife or doctor.
- **Only what Android 1.0 does** ([ADR-0084](../../adr/0084-android-native-client.md)):
  - no iPhone, iCloud or co-op: co-op is iOS only and comes after Android 1.0 (§8);
  - no internet permission and cloud backup off (ADR-0004 as ADR-0084 changes it), so the text says the saga stays on
    the phone and out of cloud backup, and promises export and import as the way to a new phone; a copy moves only
    between Android phones (ADR-0057 as ADR-0084 changes it), so the text says "a new Android phone";
  - the widget (Glance), the weekly reminder, the per-app language and TalkBack (§7);
  - no in-app purchases: the coffee tip comes after 1.0.

## The graphics

Checked on 2026-12-11 against Play's [preview assets](https://support.google.com/googleplay/android-developer/answer/9866151):
phone screenshots are 2 to 8 per language, JPEG or 24-bit PNG of at most 8 MB, each side 320 to 3,840 px and the long
side at most 2.3 times the short; for the recommendations Play makes, at least four of at least 1080 px, 9:16 portrait
from 1080 × 1920. The feature graphic is 1024 × 500, JPEG or 24-bit PNG with no alpha, with nothing important at its
edges, no store badge, no device and nothing that copies the icon. The iOS listing's screenshots are the screens as they
are, with no frame or caption (`docs/appstore/README.md`), and so are these.

They go in Grow users → Store presence → Store listings → Default store listing → Graphics: the feature graphic, then
"Phone screenshots" in the order of their names; the Greek set in the Greek translation's Graphics, where "Use the
default language's graphics" is turned off for the screenshots and the feature graphic is the same file.

| Screenshot | What it shows |
| --- | --- |
| `01-home` | Adventure: Super Dad, Lena and Alex, "Level 3 · Dad with a few tricks" |
| `02-quest` | The "Bath master" sheet with its tip, before it is recorded |
| `03-timeline` | The Timeline for everyone: Alex's park, Lena's boss and lullaby |
| `04-map` | The world map, Lena in the Swamp of No Sleep |
| `05-film` | The Saga film sheet: Lena, the whole saga, paused on her first smile, with Share and Save to gallery |
| `06-widget` | The widget's quest of the week, cut from the launcher and set on the listing's ground with the family |
| `07-settings` | Settings: the language, the appearance, the weekly reminder, the hero and the family |
| `08-home-dark` | Adventure again, dark |

### How they are made

All of it is drawn again by one script, on `spike36` with the debug build installed (`.claude/rules/android.md`), from
the repository root:

```bash
. /Volumes/LionDisk/Projects/DadSaga-planning/spike-swift-android/env.sh
(cd android && ./gradlew :app:installDebug -q)
ANDROID_SERIAL=emulator-5570 Tools/PlayListing/screenshots.sh        # or: … screenshots.sh el
```

It clears the app's data and saves the demo saga of `docs/demo/` (ADR-0070) through the debug build's
`SampleFamilyActivity --es family demo` (`--es lang el` for Greek): the same family, entries, notes and photos as iOS's
`demo-en.dadsaga` and `demo-el.dadsaga`, which Android can't import (ADR-0090). It draws the app at 1080 × 1920 with the
status bar still at 9:41, taps through the screens by their labels, writes each as JPEG (Play refuses the capture's
alpha channel), then puts the window size, the language, the appearance and the app's data back. The launcher keeps the
widgets the script placed. `Tools/PlayListing/playlisting.swift` sets the widget on the listing's ground and draws the
feature graphic: the family's figures of `web/assets/family/` (the art the app draws, as the website shows it) on the
accent of `contract/design-tokens.json`, with no text, so one file serves both languages and Play's own title and icon
beside it are not repeated.

They go out of date as iOS's do: when a screen they show changes, and as the demo saga ages (Lena leaves the Swamp of
No Sleep at 9 months, on 12 April 2027). The widget's quest of the week is the week's.

## Data safety: what to enter

The answers are those of [`docs/play/data-safety.md`](../data-safety.md) (version 22): the release build collects and
shares nothing. In Policy and programs → App content → Data safety, checked against
[Google's page](https://support.google.com/googleplay/android-developer/answer/10787469) on 2026-12-11:

1. **Overview:** Next.
2. **Data collection and security** → "Does your app collect or share any of the required user data types?": **No**.
   The questions on encryption in transit and on deleting data are asked only after a Yes.
3. **Security practices:** leave "Committed to follow the Families policy" off (the app is for adults, 18 and over, in
   Target audience) and declare no independent security review.
4. **Store listing preview:** it reads "No data collected" and "No data shared with third parties". Next, then Save,
   and send the change for review with the next release.

The privacy policy's link (`https://dadsaga.app/privacy/`) is set in App content's Privacy policy, not in this form.

## Before pasting

The text describes Android 1.0 as `docs/ROADMAP.md` plans it, before it is built. Check these against the build that
goes to production, and change the text here first if one doesn't hold:
- **The film** is in Android 1.0 (Phase 4, ADR-0122, ADR-0123), tested whole on the owner's Galaxy A32 with his photos
  on 2026-12-11; the text says it is made on the phone and saved to the gallery or shared.
- **The widget and the weekly reminder** are in the release (Phase 4, ADR-0114).
- **Accessibility:** every screen works with large fonts and TalkBack, and the avatars and the film's photos stay still
  with animations off.
- **The disclaimer** still fits the Health apps category chosen in App content.
- **"No in-app purchases."** holds only until the coffee tip ships after 1.0: that release removes the sentence in both
  files and redoes the content rating's questions.
