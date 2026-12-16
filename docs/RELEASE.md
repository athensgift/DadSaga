# Releasing DadSaga

Each app releases on its own, from the one trunk, `develop`
([ADR-0083](adr/0083-one-repository-two-apps.md), which changes [ADR-0009](adr/0009-gitflow.md)'s Gitflow):

| | iOS | Android |
| --- | --- | --- |
| Release branch, cut from `develop` | `release/ios/<version>` | `release/android/<version>` |
| Tag, on the commit that shipped | `ios/v<version>`, at App Store approval | `android/v<version>`, at the Play production rollout |
| Hotfix branch, from that app's last tag | `hotfix/ios/<version>` | `hotfix/android/<version>` |
| Build number, which only goes up | `CURRENT_PROJECT_VERSION` | versionCode |
| Checklist | this file | [`docs/RELEASE-android.md`](RELEASE-android.md) ([ADR-0084](adr/0084-android-native-client.md) §9, [ADR-0112](adr/0112-android-release-build-signing-and-versions.md)) |

- There is no `main`. A tag says what each app shipped, and a GitHub Release is made for each tag. A release or hotfix
  branch merges back into `develop` through a PR and is then deleted.
- `major.minor` is shared: it names the same features and rules on both apps, and each app releases it as `x.y.0` when
  it has them. The patch is each app's own (ADR-0083 §3).

The rest of this file is the checklist for iOS: a TestFlight build and an App Store release. Signing, versioning and
the privacy manifests are in [ADR-0051](adr/0051-signing-versioning-and-privacy-manifest.md). What counts as shipped is
in [ADR-0060](adr/0060-nothing-ships-before-the-first-app-store-release.md) and ADR-0083 §4: only a store release, and
"Once, at the first store release of either app" below says which release freezes what. The store and the copy of 1.1
freeze earlier, with its first TestFlight build ("Once, at iOS 1.1").

## Once, before the first upload
- [x] The app record in App Store Connect, with bundle id `app.dadsaga` (and the widget's
      `app.dadsaga.widget`) under the organization's team.
- [x] `DEVELOPMENT_TEAM` in `project.yml` (ADR-0051 §4).
- [x] The App Group `group.app.dadsaga` registered for both ids (ADR-0116).
- [x] Trader details for the EU (Digital Services Act): verified in App Store Connect, active since 2026-12-10.
- [x] Privacy label: "Data Not Collected" (published 2026-12-10). It must match `web/privacy` and the privacy manifests.
- [x] Age rating: 13+, with the answers in `docs/appstore/README.md`.
- [ ] Accessibility Nutrition Labels: claim only what has been checked on every screen, in light and dark (the
      accessibility audit, ADR-0033); "Sufficient Contrast" only once dark mode has been checked too. Owner,
      2026-12-11: the audit and the snapshots wait until after 1.0, so 1.0 claims no label.
- [ ] App Store listing from `docs/appstore/` (text, screenshots, settings): the price is Free (ADR-0071), and the
      text claims only what the build does (no iCloud, no co-op, no restore from an iCloud backup).
- [x] The six map screenshots retaken (`08-map.jpg` on the iPhone, `06-map.jpg` on both Duo displays, en-US and el):
      World 2 is "9–23 months" (2026-12-10).
- [x] App Review contact (name, phone, email) and notes (2026-12-10): no sign-in; where the film (Timeline), the copy of the saga
      (Settings › Export and import) and the widget are.
- [x] Content Rights: the app shows no third-party content (the music is original, `Tools/SagaMusic`).
- [ ] Release: **manual**, so the website's App Store badge can go live with the app.
- [x] The App Store id in `DadSagaAppStoreID` (`project.yml`), so "Rate" and "Tell a friend" show: 6845707094
      (2026-12-11), from build 2 on; build 1 in TestFlight has none.
- [x] The website's accessibility line (`web/index.html` and `web/el/index.html`: large text, VoiceOver, Reduce Motion)
      holds after the accessibility audit; otherwise soften it with the description's. Owner, 2026-12-11: kept, as the
      description's.
- [ ] The website's video recorded again (`docs/demo/README.md`) if what it shows has changed. Known: the boss sheet's
      title is in the column since PR 109. The screens (taken from the demo sagas on 2026-12-11, light and dark,
      ADR-0120) are taken again, same recipe, when a screen they show changes.
- [ ] Privacy policy and support URLs per language, as `docs/appstore/README.md` lists them.
- [x] The description's accessibility line (large text, VoiceOver, Reduce Motion) holds after the accessibility audit;
      otherwise soften it in `docs/appstore/` before submitting. Owner, 2026-12-11: kept as it is without the audit
      (built in from the start, VoiceOver tried on the Duo); the audit comes after 1.0.
- [ ] ADR-0042 §7, never written: snapshots of the grid of firsts and a first's page (with three photos, ADR-0104),
      the photo viewer and the timeline with photos; the audit of a first's page and the viewer, from a debug launch argument that starts on a saga with
      photos (`DeviceData`). Today the audit opens no moment, boss sheet, "My family", reminder or Export and import.
      Owner, 2026-12-11: after 1.0, with the audit.
      Write them when the snapshots and the audit come back (`.claude/rules/ios.md`), or drop them in an ADR.

## Once the app is live
- [x] The website, in both languages (ADR-0031): the App Store badge instead of "coming to the App Store", and the
      Smart App Banner (`apple-itunes-app`). Put up before launch, with Google Play's badge beside it (the owner,
      2026-12-11): each link shows its store's "not available" page until that app is released.
- [x] Whether a schema version that has only been in TestFlight builds since the release may still change (ADR-0060,
      Deferred): no. 1.1's freezes with its first TestFlight build (the owner, 2026-12-16; "Once, at iOS 1.1").
- [ ] Before the first update goes to TestFlight: decide the same for a content id (ADR-0060, Deferred).

## Once, at the first store release of either app
Content ids, XP, titles and skill curves freeze with the first store release of either app: the App Store's or Play's
production release, whichever comes first (ADR-0083 §4). That release's branch writes the record below, for the build
submitted for review. If review asks for another build, the record follows that build; it is fixed once the build is
released, and reaches `develop` when the release branch is merged back. From then on its guard holds for both apps.
- [x] `Tests/DataTests/Fixtures/ShippedContentIDs.json`, from the bundled content: every world, hero, quest, boss,
      first, gear item and title id; each quest's and boss's skill and XP, and each first's XP; each gear item's skill;
      each title's order, cards, XP and gear; each skill's `halfGrownXP`. From then on it only grows.
- [x] `ShippedContentIDsTests` (as ADR-0060 deleted it, without the `skillXPBeforeTitles` checks): every shipped id
      stays, as an id or a former id; every current id is listed; every former id and retired card shipped; nothing
      earned goes down or moves skill; no title asks for more or moves; no curve grows slower.
- [x] `.claude/rules/domain-and-data.md`: drop the "until the first store release of either app" rule.

## Once, at the first App Store release
What iOS's own first release freezes: `SchemaV1`, `StoreV1` and format 1 of the iOS copy (ADR-0083 §4). On
`release/ios/1.0.0`, for the build submitted for review (ADR-0060 §5), following that build as above. Android's Room
schema and its own copy format freeze with its first Play production release (`docs/RELEASE-android.md`).
- [x] ADR-0065's PR 1 is on `develop` (merged before the release branch): the profile id, the entries' authors, a child's
      `isRemoved`, `#Unique` ids and ids kept in history in `SchemaV1`; `hero.id`, `author` and each child's `removed`
      in format 1, whose reader takes any number of children from one. Both freeze with this build.
- [ ] What 1.0 ships of ADR-0065 (ADR-0067): PRs 1, 2a, 2b and 3, and PR 4, the sync core, all on
      `develop`. Of PR 4 only the history trim runs, at launch through `NoCloudFamilySync` (ADR-0081); the rest is wired
      to nothing: no `import CloudKit` in any target, no iCloud entitlement, no `CKSharingSupported` or
      `remote-notification`, and no build creates `Sync.store`. `SyncSchemaV1` doesn't freeze with this build; it
      freezes with the co-op version (PR 5 and PR 6), whose release adds its own checks here: CloudKit's schema to
      production before its first TestFlight build, `aps-environment` as `production` in the archive.
- [ ] The Data tests run once on an iOS 26 simulator: the saga store's one queue (ADR-0068), the `hasChanges` gate and
      the history trim (`NoCloudFamilySyncTests`, `ChangeFeedHistoryTests.trimEmptiesTheHistory`, ADR-0081) run in 1.0,
      and `StoreV1FixtureTests` reads the store the Mac's SwiftData recorded with iOS 26's.
      The other history pins (token expiry, another store's token, tombstones) run there again before the co-op version.
- [x] `Tests/DataTests/Fixtures/StoreV1`, written by that build and never regenerated: a dad with a look and a partner
      answer; a child born and one not born yet; a quest, a boss and a first, with photos and a note; a wardrobe
      choice; a kept title and a closed title card; what ADR-0065 freezes with it: a removed child, an entry by the
      partner, and an entry, a child and a wardrobe choice deleted, whose ids the history keeps. Its tests: the app
      opens a copy read-write and finds everything, column by column; the widget opens a copy read-only and reads it.
      Recorded with the code of 1.0.0 (3) through `LocalStore.live(in:)` under `swift test` on the Mac; each recorder
      in `Tests/DataTests` is gated by a variable and refuses to write over its fixture.
- [x] `Tests/DataTests/Fixtures/SagaCopyV1`: recorded again with that build (a format-1 copy of the saga, ADR-0057 §4),
      then fixed: never recorded again.
- [x] `.claude/rules/domain-and-data.md`: drop the "until the first App Store release" rule.

## Once, at iOS 1.1
What it freezes: `SchemaV2` and format 2 of the iOS copy (ADR-0131 §4, §5), on `release/ios/1.1.0`, with the first 1.1
build sent to TestFlight: it migrates a saga 1.0 recorded, with no way back. After that build, a change to the store is
`SchemaV3` and to the copy format 3. The first three steps are done before that build is uploaded.
- [ ] `Tests/DataTests/Fixtures/StoreV2`, written by that build as `StoreV1` was, with looks on the dad and the children,
      and its tests: the app and the widget find everything, and version 2 opens it read-only as `SchemaV2`
      (`versionOneIsFrozen`'s twin).
- [ ] `Tests/DataTests/Fixtures/SagaCopyV2`: recorded again with that build, then never again.
- [ ] Every comment and line `git grep -n "1.1 build is on TestFlight"` lists says it is frozen.
- [ ] On an iPhone: 1.0 from the App Store with a family, entries, photos and a widget, then updated to this build. The
      widget before the app is opened and after; everything there after; a copy made by 1.0 imported. Before that
      update, or on a phone kept on 1.0: a copy made by 1.1 with no new look opens in 1.0, and one with a new look is
      refused as a newer version's, with nothing changed.

## Open device checks
What the ADRs say is still to be checked on a real phone or a real iPhone Duo; each ADR's own list has the details.
Checked on 2026-11-26 on the owner's iPhone Duo with a `develop` build from Xcode ("Duo, 2026-11-26" below); a note
after it names what was done when only part was, and what is left.
- [x] ADR-0055, titles: a title then Undo, the first quest after onboarding, deleting an old entry, no XP on screen, a
      Greek film on an English phone. Not its "installing over a version 6 build" (ADR-0060). Duo, 2026-11-26.
- [x] ADR-0056 and ADR-0058, home: what is left of them (ADR-0061, ADR-0066) on a real iPhone Duo, with VoiceOver and at
      the accessibility text sizes. Duo, 2026-11-26.
- [x] ADR-0057, the copy of the saga: making and importing a large saga was checked on a device (2026-11-22). Left:
      sharing it, refusing a damaged or a newer copy; with VoiceOver, at the accessibility text sizes and on the iPhone
      Duo folded. Duo, 2026-11-26.
- [x] ADR-0059, the skills' marks: under a celebration, after an Undo, light and dark, VoiceOver. Duo, 2026-11-26.
- [x] ADR-0060: the calm screen with a store that can't be opened was checked on a device (2026-11-22). Left: the same
      in the other language, if only one was seen; a fresh install's first quest, first with photos, widget, film and
      start over. Duo, 2026-11-26: all of them, the calm screen in English and Greek from a build without the App Group.
- [x] ADR-0061, the four tabs, the map and Settings half-open, "My family" holding changes while a widget link waits, a
      link while a question is up. Duo, 2026-11-26.
- [x] ADR-0066, home in one column, on a real iPhone Duo. Duo, 2026-11-26.
- [x] ADR-0048, data and age: the time zone set to Auckland and to Los Angeles, an Islamic and a Hebrew calendar; a
      Release build without the App Group; the app killed while it saves an entry with photos. Duo, 2026-11-26: the App
      Group one as a Release build under its own bundle id, without the entitlement, beside the real app.
- [x] ADR-0030, Settings: the language row and the relaunch, haptics off, the test mail and a phone with Mail deleted,
      start over with a reminder pending. Duo, 2026-11-26.
- [x] ADR-0044, the dad's look: every look in light and dark, the film's card with another look, "Your hero"'s failure
      message, VoiceOver. ADR-0049: the appearance choice with a sheet open. Duo, 2026-11-26: all but the failure
      message, which can't be made by hand (tests cover it). The shaved head's shadow stood out above the scalp and the
      short beard began below the top of the smile; both fixed (`HeroFaceDrawingTests`) and checked again.
- [x] ADR-0047, the film's photos: the time to make a film on the oldest iPhone at hand, and the child/adult
      classification on real photos; write the numbers here. Also: leave the app for a minute mid-film and come back.
      Duo, 2026-11-26: leaving mid-film. Owner, 2026-12-11: the time and the classification passed on a real iPhone
      (no numbers recorded).
- [x] ADR-0023: restoring an offloaded app keeps the saga and the widget. ADR-0046: a preview with the silent switch on.
      Duo, 2026-11-26: the silent switch. Owner, 2026-12-11: the offloaded app restored with its saga and widget, and a
      restore from a copy, on a real iPhone.
- [x] The website in Safari on an iPhone (ADR-0039, ADR-0040, ADR-0070): motion, the family, the demo video. Duo,
      2026-11-26.
- [x] PR 121's screens with VoiceOver: a celebration and its title heard once, the delete question of a first. Duo,
      2026-11-26.
- [ ] ADR-0126, iOS 1.0 build 3, the film shared as its file under an ASCII name, on a real iPhone: Messages and Viber
      (also with the film sheet closed at once after sending), WhatsApp, Mail to a Gmail address opened back in iPhone
      Mail, AirDrop, Save Video, Save to Files; the saga copy in Messages and Viber.
- [ ] From the audit of 2026-11-25: the weekly notification with the app closed; adding a photo from the camera; saving
      with the disk full. Duo, 2026-11-26: the notification and the camera. Tapping the notification with the app
      closed crashed it (its handler finished off the main thread); fixed in `App/NotificationDelegate.swift`, and the
      tap checked again. Owner, 2026-12-11: notification and camera passed again on a real iPhone. Left: the full disk
      (skipped: too much free space to fill by hand).

## Every TestFlight build before the first App Store release
- [ ] Compare with the last uploaded build: the release branch's commit that set its build number (ADR-0060 §6). The
      build "changes the store or the ids" if `SchemaV1` changed, or a content id was renamed or removed, since then.
- [ ] If it does, its notes for testers ("What to Test") say, in Greek and English, to delete DadSaga before installing
      it, and that what was recorded in earlier builds isn't kept.
- [ ] If it changes format 1 of a copy so that copies from earlier builds no longer import (ADR-0065's PR 1 does), its
      notes say that too.

## Every release
1. **Branch.** `git switch develop && git pull`, then `git switch -c release/ios/<version>`.
2. **Number it** in `project.yml`: `MARKETING_VERSION` to `<version>`, `CURRENT_PROJECT_VERSION` to the last uploaded
   build plus one. `xcodegen generate`. Commit. A new `major.minor` is the one both apps share; a patch is iOS's own.
3. **Checks**, all green:
   - the three commands in `.claude/rules/ios.md`
   - the screen snapshots and the accessibility audit (`.claude/rules/ios.md`), every image looked at
   - a Release build on a device: onboarding, a quest, a first with photos, the film, the widget, start over
4. **Privacy.** If anything the app touches changed since the last release: the manifests, both privacy pages
   and the App Store label agree (ADR-0051 §1, ADR-0115).
5. **Archive** in Xcode (for 1.1, only after the first three steps of "Once, at iOS 1.1"): scheme `DadSaga`, destination
   "Any iOS Device", Product → Archive, then Distribute App → App Store Connect.
6. **TestFlight.** Install it, and repeat the device checks on the build Apple processed. Before the first App Store
   release, install it on a phone without a `develop` build, so it starts from onboarding as a dad's would.
7. **Submit** for review with release notes in Greek and English.
8. **Tag and merge** once Apple approves: tag the commit of the approved build `ios/v<version>` on the release branch,
   push the tag and make a GitHub Release for it. Then merge `release/ios/<version>` into `develop` through a PR, with a
   merge commit (never squashed or rebased, so the tagged commit stays in `develop`'s history), and delete the branch.
   A tag is never moved or deleted (the tag ruleset refuses it). 1.0's release branches reach `develop` through
   `feature/1.1` instead, once both stores have approved (ADR-0134 §3). Before that pull request, this must
   print nothing (a name printed is not in `feature/1.1` yet):
   ```bash
   git fetch --tags origin && for r in ios/v1.0.0 android/v1.0.0 $(git tag -l 'ios/v*' 'android/v*') origin/release/ios/1.0.0 origin/release/android/1.0.0; do git merge-base --is-ancestor $r origin/feature/1.1 || echo $r; done
   ```
   Once that pull request is merged, take `feature/1.1` out of the ruleset "Gitflow: protect develop", which
   refuses its deletion, then delete it (ADR-0134).

A TestFlight build that is never released still takes its build number, and the next upload takes the next one. It
gets no tag, and the release branch stays open until a build is released.

## A hotfix
`hotfix/ios/<version>` from iOS's last tag (`ios/v*`), where `<version>` is that tag's with the patch raised. Set
`MARKETING_VERSION` to it and `CURRENT_PROJECT_VERSION` to the last uploaded build plus one, then follow steps 3–8 as
above: the shipped commit is tagged `ios/v<version>` and the hotfix branch merges
into `develop` (while `feature/1.1` exists, into that, on a branch of its own: ADR-0134 §2 and §4).
