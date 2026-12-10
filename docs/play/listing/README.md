# The Play store listing

The text of DadSaga's main store listing on Google Play, kept here so it can be reviewed and changed in a PR and pasted
into the Play Console. The App Store's listing is `docs/appstore/`; this one starts from it and says only what Android
1.0 does.

| File | What it holds |
| --- | --- |
| [`en-US.md`](en-US.md) | English (United States): the default language of the listing |
| [`el.md`](el.md) | Greek (el-GR): a translation of it |
| [`icon.png`](icon.png) | The app icon, for both languages |

## The fields

Play counts characters, not bytes, so a Greek letter counts as one. Each file writes its counts in the field's heading.

| Field | Limit | en-US | el | Where it goes in the Console |
| --- | --- | --- | --- | --- |
| App name | 30 | 7 | 7 | Grow users → Store presence → Store listings → Default store listing → App details |
| Short description | 80 | 78 | 77 | The same page; the first lines a visitor sees under the screenshots |
| Full description | 4000 | 2733 | 3188 | The same page |

The Greek text goes in the same page's "Manage translations" → "Add your own translation text" → Greek (el-GR).

Count again after any change. A count is the length of the text inside the block, newlines included, with no newline
at the end:
`python3 -c "import sys; print(len(sys.stdin.read().rstrip('\n')))" < field.txt`.

The full description is plain text: Play would render some HTML, and none is used. Play has no keywords field; it reads
the name and both descriptions.

Not in these files:
- **The other graphics** (the feature graphic, the phone screenshots): they wait for the Android UI.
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

## Before pasting

The text describes Android 1.0 as `docs/ROADMAP.md` plans it, before it is built. Check these against the build that
goes to production, and change the text here first if one doesn't hold:
- **The film.** The film spike decides whether it is in Android 1.0 (ADR-0084 §1). If it isn't, the section "Your
  saga, kept and made into a film" in both files loses the film from its heading and its text and keeps only the
  Timeline; the short descriptions stay as they are.
- **The widget and the weekly reminder** are in the release.
- **Accessibility:** every screen works with large fonts and TalkBack, and the avatars and the film's photos stay still
  with animations off.
- **The disclaimer** still fits the Health apps category chosen in App content.
- **"No in-app purchases."** holds only until the coffee tip ships after 1.0: that release removes the sentence in both
  files and redoes the content rating's questions.
