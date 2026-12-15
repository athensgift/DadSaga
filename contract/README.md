# The contract

What keeps the Android app in step with the Swift core ([ADR-0083](../docs/adr/0083-one-repository-two-apps.md) §6,
[ADR-0084](../docs/adr/0084-android-native-client.md) §3). The Swift core is the reference: its tests write these
files, and Android's Kotlin tests replay them. Apart from the inputs below, it flows one way, from Swift to Kotlin.

## What is here
| Path | What | Made by |
|---|---|---|
| `catalog/` | A small frozen fixture catalog, in the format of the bundled content (`Packages/DadSagaKit/Sources/Data/Resources`). The rules are recorded on it, so a card edit never records them again. Its text is invented and is not advice | hand |
| `content/invalid/<code>.<variant>/` | Content each validator must refuse: resource files laid over `catalog/`, and `expected.json`, the error | `Tools/ContractCases/make-cases.py` |
| `content/valid/<name>/` | Content each validator must accept, laid over `catalog/` the same way | `Tools/ContractCases/make-cases.py` |
| `content/catalog.json` | `catalog/` as the Swift core reads it, with every default filled in | `ContractCatalogTests.recordedCatalog` |
| `rules/calendar-day.json` | `CalendarDay`: which days exist, the day of an instant, the start of a day, adding and counting days and months | `ContractCalendarDayTests.recordedDays` (DomainTests) |
| `rules/child-age.json` | `Child.age(on:)` and `Child.day(atMonths:)` | `ContractChildAgeTests.recordedAges` (DomainTests) |
| `rules/weeks.json` | `WeeklyQuest.week(containing:calendar:)` and `weekNumber(of:calendar:)` under every first weekday, and the same week under other calendar systems | `ContractWeeksTests.recordedWeeks` (DomainTests) |
| `rules/family-facts.json` | `FamilyFacts(profile:child:)` | `ContractFamilyFactsTests.recordedFacts` (DomainTests) |
| `rules/unlock-rules.json` | `UnlockRules` on `catalog/`, and on two valid cases laid over it | `ContractUnlockRulesTests.recordedRules` (DataTests, since the fixture loads through Data) |
| `rules/weekly-quest.json` | `WeeklyQuest`'s rank, its pick over runs of weeks (on `catalog/` and three valid cases), the same weeks under other calendar systems, and `isDone` | `ContractWeeklyQuestTests.recordedWeeklyQuest` (DataTests) |
| `rules/timeline.json` | `Timeline.entries(from:catalog:)` over the sagas of `Tests/DataTests/ContractEvents.swift` | `ContractTimelineTests.recordedTimeline` (DataTests) |
| `rules/family-moments.json` | `FamilyMoments` over the same sagas and four of its own, one recorded in both orders | `ContractFamilyMomentsTests.recordedMoments` (DataTests) |
| `rules/profile-rules.json` | `ProfileRules`: a profile at onboarding, a family edit against the family as it stands, the limit of four, and a hero edit | `ContractProfileRulesTests.recordedRules` (DomainTests) |
| `rules/family-edits.json` | `FamilyEdit(shown:hasPartner:edited:hasPartner:)`, its `isEmpty`, and `applied(to:)` | `ContractFamilyEditTests.recordedEdits` (DomainTests) |
| `rules/dad-progress.json` | `DadProgress(of:events:catalog:)` and `SkillGrowth.all`, for each parent and a stranger, over the timeline's sagas and four of its own | `ContractDadProgressTests.recordedProgress` (DataTests) |
| `rules/skill-growth.json` | `SkillGrowth(skill:xp:curve:)`, its value as bits | `ContractSkillGrowthTests.recordedGrowth` (DomainTests) |
| `rules/dad-standing.json` | `TitleRules.reached`, `KeptStanding.keeping`, `DadStanding(progress:catalog:kept:)` and `DadStanding.asOf`, on `catalog/` and `valid/no-titles` | `ContractDadStandingTests.recordedStanding` (DataTests) |
| `rules/gear-rules.json` | `GearRules.ordered` and `GearRules.equipped` | `ContractGearRulesTests.recordedGear` (DataTests) |
| `rules/weekly-reminder.json` | `WeeklyReminder`'s clamping and `nextDates(after:count:calendar:)`, across clock changes and under other calendar systems | `ContractWeeklyReminderTests.recordedReminders` (DomainTests) |
| `rules/saga-copy-rules.json` | `SagaCopyRules.checked(_:)` and `StoredSaga.replacingPhotoIDs(_:)` | `ContractSagaCopyRulesTests.recordedRules` (DomainTests) |
| `rules/saga-film-rules.json` | `SagaPeriod.interval` and `available`, `SagaOccasions.latest` for a child and for a family, `SagaOccasion.isID`, and `SagaPacing.standard`, on `catalog/` and on its cards with a case's own worlds | `ContractSagaFilmRulesTests.recordedRules` (DataTests) |
| `rules/saga-storyboard.json` | `SagaStoryboard.make` (the scenes, each one's seconds, the film's days and the child's age), and the photos chosen for it: `photosShownAlone`, `photoChoices` and `choosingPhotos`, on the recorder's own cards | `ContractSagaStoryboardTests.recordedStoryboards` (DataTests) |
| `rules/saga-film-timing.json` | `SagaFilmTiming` (each scene's frames, the fade it asks for and its photo's glide, and the music's fade-out), `FilmClip.fadeFrames` and `FilmTimeline.frameCount` for every film and photo choice of `saga-storyboard.json`, and a few lengths rounded to frames (ADR-0118 §5, ADR-0122 §2) | `ContractSagaFilmTimingTests.recordedTiming` (DataTests) |
| `rules/saga-film-camera.json` | `SagaFilmMotion`: the close-up and the subject's zoom limit, and the camera's start and end for photo shapes × both formats × subjects × a child or not × both glides (ADR-0122 §2) | `ContractSagaFilmCameraTests.recordedCamera` (PresentationTests) |
| `rules/photo-subject.json` | `PhotoSubject.isInForeground` and `framing`: which of a photo's faces are near and what a film's camera frames, for faces that look like a child's, an adult's or neither, and salient objects (ADR-0121 §3) | `ContractPhotoSubjectTests.recordedSubjects` (DomainTests) |
| `rules/weekly-reminder-schedule.json` | The four weekly notes `DefaultScheduleWeeklyRemindersUseCase` sets on `catalog/` (ADR-0111 §12): one child, siblings taking turns with one past the content, this week's note already arrived, a note due later today, this week's quest done, Athens across both clock changes and Lord Howe's half hour (the wall-clock time only: which moment is due is `weekly-reminder.json`'s, through `nextDates`), and a saved note time in a skipped hour | `ContractWeeklyReminderScheduleTests.recordedSchedule` (DataTests, since the fixture loads through Data) |
| `rules/screen-queries.json` | Home's overview and the timeline (`DefaultGetHomeOverviewUseCase`, `DefaultGetTimelineUseCase`) over four sagas on `catalog/`: the child's fallback, a world choice dropped or unknown, ahead and beyond content, the situational split, the family filter (the children and the entries the timeline reads in one query), the day in the phone's zone and the film offered | `ContractScreenQueriesTests.recordedQueries` (DataTests) |
| `smoke/screen-queries.json` | The same sagas and queries on the bundled content: the one check that the real cards give Android the same home as iOS (ADR-0084 §3) | `ContractScreenQueriesTests.recordedSmoke` (DataTests) |
| `links.json` | `AppLink.url` and `AppLink(url:)`: each link written and read back, and URLs read as links or none. At the root, as an interface rather than a rule over `catalog/` | `ContractAppLinkTests.recordedLinks` (ApplicationTests) |
| `hero-art/geometry/dad.json` | The dad's description (`HeroFigureArt.figure`) over 45 figures: each one's inputs and its tree of shapes; the canvas and the ground inset (ADR-0093) | `ContractHeroArtTests.recordedDad` (HeroArtTests) |
| `hero-art/geometry/children.json` | The children's description (`ChildFigureArt.figure`) over 40 figures: each one's inputs and its tree of shapes; the canvas and the ground inset (ADR-0094) | `ContractHeroArtTests.recordedChildren` (HeroArtTests) |
| `hero-art/geometry/items.json` | The wardrobe's icons (`HeroItemArt.icon`), each of the eight items detailed on its 24 x 24 canvas: stitching dashed, the blocks' letters as text, a legendary item's glow part way (ADR-0108) | `ContractHeroArtTests.recordedItems` (HeroArtTests) |
| `hero-art/geometry/shapes.json` | The custom shapes' paths (trapezoid, shield, crest letter, mouth, sparkle), each in the rectangle it is drawn in and in an odd one | `ContractHeroArtTests.recordedShapes` (HeroArtTests) |
| `hero-art/palette.json` | HeroArt's own colours: the skin tones' base and shade, the hair colours, each tone's natural hair, each style's tint and the children's clothes by stage | `ContractHeroArtTests.recordedPalette` (HeroArtTests) |
| `hero-art/reference/*.png` | The reference set: 20 dads and 14 children, each in one appearance, drawn by iOS at 3 px a unit, which Android's showcase draws to be checked by eye (ADR-0094) | `Tools/LaunchLogo` (not a test) |
| `design-tokens.json` | DesignSystem's tokens: the grounds, text, tints, photo label, hero and film colours, spacing, radii and font roles (ADR-0086). At the root, as an interface | `ContractDesignTokensTests.recordedTokens` (DesignSystemTests) |

## Nothing here is edited by hand, except the inputs
- **By hand:** `catalog/` and this README.
- **By a tool, not a test:** `hero-art/reference/`, drawn by `Tools/LaunchLogo` with the launch images. No test
  compares it: it is looked at, side by side with Android's showcase.
- **By the tool:** the cases under `content/invalid/` and `content/valid/`. Their list is in
  `Tools/ContractCases/make-cases.py`: add or change a case there, then run it.
- **Every other file is recorded** by a Swift test. Change the Swift, then record; never the file. These inputs are
  `ContractCoverage.inputs` in `Packages/DadSagaKit/Tests/ContractTestSupport`: a new kind of input goes there and
  in Android's `ContractCoverageTests` too.
- `.gitattributes` keeps every file here with LF line ends, so the bytes are the same on every machine.

## Recording
From `Packages/DadSagaKit`:

```bash
DADSAGA_RECORD_CONTRACT=1 swift test --build-system swiftbuild --filter Contract
```

- A recorded file is written only when its bytes differ, so a second run leaves `git status` clean.
- Without the variable, the same tests compare bytes, on a Mac and in `package-tests` alike. A stale file fails with
  the first line that differs.
- With `CI` set, recording fails: CI only checks.
- **One writing test per file.** Exactly one `@Test` calls `Contract.check` for a given path. A suite that records is
  `.serialized` (ADR-0084 §3), but that orders only the tests of one suite: suites still run beside each other, so
  the one-writer rule is what keeps two tests off one file.
- The suites that record or run cases are named `Contract…`, and the Kotlin suites that replay them keep their names.

## How each side compares
- **Swift compares bytes** of what it encodes with the file.
- **Kotlin compares parsed values. Key order and whitespace mean nothing; array order, value types and missing keys
  do.** So the layout of a recorded file is not part of the contract, only its values.
- A set is written as an array, ascending by raw value: Kotlin writes it in that order too.
- For the reader of a diff: keys are sorted by code point.
- Values are strings, whole numbers and booleans. A missing value is a missing key, never `null`.
- A rule golden holds its cases' inputs and the Swift core's answers side by side. Kotlin keeps no case list of its
  own: it answers each case's inputs through `:domain` and compares the whole file, so a case added on the Swift side
  is replayed with no Kotlin change.
- **A day** is `yyyy-MM-dd`; a year below 0 is a minus and four digits (`-0001-12-15`), as `java.time` writes it.
- **An instant** is ISO 8601 in UTC with whole seconds: `2025-09-07T04:00:00Z`. **A time zone** is its IANA identifier.
- **A weekday** is a number, 1 = Sunday to 7 = Saturday, as Foundation counts (ADR-0084 §7).
- **An age** is `ageMonths`; a missing key is before the birth. **A family** is its three facts, as booleans.
- **A fraction** is the 16 lowercase hex digits of its IEEE 754 binary64 bits (Swift's `bitPattern`, Kotlin's
  `toRawBits()`), compared exactly: never a decimal, which Swift and Java write differently (`1e-05` against
  `1.0E-5`). Kotlin pads the unsigned digits; `Long.toString(16)` would write a minus before a set sign bit. The
  one exception is the hero art's geometry, which writes Swift's shortest decimal text, parsed and compared by bits
  ("Hero art", below).
- **A dictionary** is an object keyed by its keys' raw values; a key with 0 is not a missing key.
- **Whole numbers** in a golden fit in 32 bits, Kotlin's `Int`.
- Ids of children and entries are uppercase UUID strings, as Swift writes them. A replay refuses one that isn't.
- **A 64-bit hash** is 16 lowercase hex digits, the bits of Swift's `UInt64`.
- **An event** is its id, author, kind (`quest`, `boss` or `first`), content id, child, instant, note and photo ids. A
  missing note is a missing key; an empty one is `""`.
- **A child** is `{id, name, birthDay?, gender, skinTone, hair?, hairColor?, accessory?, glasses?}`, the gender, skin
  tone and look by raw value; a child not born yet has no `birthDay` key, and a part of the look not chosen no key of
  its own (`accessory: "none"` is the dad's choice of none).
- **A set of fields** of a family edit is written by name, ascending: `accessory`, `birthDay`, `gender`, `glasses`,
  `hair`, `hairColor`, `name`, `skinTone` (Swift's `ChildField` has no raw value, so the names are the goldens'). A
  field named there whose key is missing from the child is cleared: no birth day, a part of the look not
  chosen. A family edit's `removedIDs` is ascending by the uppercase string; `added` and `changed` keep their order; a
  missing `hasPartner` is the answer unchanged.
- **An error of `ProfileRules`** is `{"code": …}`, the case's name (`noChildren`, `tooManyChildren`,
  `emptyChildName`, `birthDateInFuture`, `unknownHeroClass`), plus `"id"`, the id refused, for `unknownHeroClass`. A
  case that passes writes its answer and no `error`; one that fails writes the `error` and no answer.
- **A hero edit** writes each part it sets by raw value; a missing key leaves the stored value. `beard: "none"` is a
  part set, not a missing one.
- **A kept standing** is `{titleID?, seenTitleID?}`; **a standing** `{titleID?, gearIDs, news?, seenAfterUndoID?,
  titleToKeepID?}`, `news` being `{titleID, gearIDs}`; **an outfit** an object by skill, each `{"choice": "automatic" |
  "hidden" | "item", "id"?}`, a missing skill no choice. Titles and gear are named by their current ids.
- **A reminder** is `{isEnabled, weekday, hour, minute, wasOffered}`, the weekday as above.
- **A stored saga** is `{playerID, children, removedChildren, events}`; its hero, wardrobe and kept standing are read
  by no rule recorded, and stay out, except in the screen queries' (below), which add `hasPartner`, `outfit` and
  `kept`. **An error of `SagaCopyRules`** is `{"code": …}`, the case's name.
- **A link** is `{kind, id?, eventID?, childID}`, `kind` being `quest`, `moment` or `child`; a missing link is a URL
  that is no link.

## What Kotlin replays, and what is the fixture's own
| Swift test | Kotlin does the same with |
|---|---|
| `ContractCatalogTests.recordedCatalog` | its own mappers on `catalog/`, compared with `content/catalog.json`; its validator must also pass `catalog/` as it is |
| `ContractInvalidContentTests.refused` | every case of `content/invalid/`: refused, with the error in `expected.json` |
| `ContractValidContentTests.accepted` | every case of `content/valid/`: loaded and passed by its validator |
| `ContractCalendarDayTests.recordedDays`, `ContractChildAgeTests.recordedAges`, `ContractWeeksTests.recordedWeeks`, `ContractFamilyFactsTests.recordedFacts`, `ContractUnlockRulesTests.recordedRules`, `ContractWeeklyQuestTests.recordedWeeklyQuest`, `ContractTimelineTests.recordedTimeline`, `ContractFamilyMomentsTests.recordedMoments`, `ContractProfileRulesTests.recordedRules`, `ContractFamilyEditTests.recordedEdits`, `ContractDadProgressTests.recordedProgress`, `ContractSkillGrowthTests.recordedGrowth`, `ContractDadStandingTests.recordedStanding`, `ContractGearRulesTests.recordedGear`, `ContractWeeklyReminderTests.recordedReminders`, `ContractSagaCopyRulesTests.recordedRules`, `ContractSagaFilmRulesTests.recordedRules`, `ContractPhotoSubjectTests.recordedSubjects`, `ContractAppLinkTests.recordedLinks` | the `:domain` or `:application` rule of the same name, answering each case of its file (`rules/<name>.json`, or `links.json`); the rules that read the content on its own loader's fixture catalog |
| `ContractWeeklyReminderScheduleTests.recordedSchedule` | `:application`'s `DefaultScheduleWeeklyRemindersUseCase` over its test fixtures and the loader's fixture catalog, the note's words written by `EnglishReminderText` |
| `ContractScreenQueriesTests.recordedQueries`, `.recordedSmoke` | `:application`'s `DefaultGetHomeOverviewUseCase` and `DefaultGetTimelineUseCase` over its test fixtures, on the loader's fixture catalog and on the bundled content |
| `ContractHeroArtTests.recordedDad`, `.recordedItems`, `.recordedShapes`, `.recordedPalette` | `:heroart`'s `HeroFigureArt.figure` over each figure's inputs, `HeroItemArt.icon` over each item, `HeroShapePaths`' elements and the palette's values, the figures and paths read back into the model and compared by bits (its `HeroArtContract` names the first part that differs), the palette compared as JSON |
| `ContractSagaFilmCameraTests.recordedCamera` | `:presentation`'s `SagaFilmMotion.motion` over each case, through `:contractreplay` from `:presentation`'s tests (ADR-0122 §2) |
| `ContractDesignTokensTests.recordedTokens` | read by the build, not replayed: `:designsystem:generateDesignTokens` generates Android's values from it in every build, and `DSTintContrastTests`, `DSTextContrastTests` and `DSFilmContrastTests` run iOS's rules on them |

- The other tests of `ContractCatalogTests` are the fixture's own checklist (below). Kotlin doesn't replay them.
- **The record's shape** is `Packages/DadSagaKit/Tests/DataTests/CatalogContract.swift`: its keys, which collections
  are sorted by `order` (`worlds`, `firsts`, `heroClasses`, `titles`) and which keep the file's order (the rest).
- **The errors' codes and labels** are `Packages/DadSagaKit/Tests/DataTests/ContentDataError+Contract.swift`.

## The fixture catalog
- `catalog/` has the nine files of the bundled content, under the same names.
- `ContractCatalogTests` holds the checklist of what it must keep having: worlds in a row, every audience, former ids,
  a retired card, files out of `order`, a key no reader knows, and so on. An edit that drops one fails there.
- **It is frozen.** An edit records `content/catalog.json` again and, later, every rule golden that reads it. The
  cases under `content/` are copies of its files and don't follow an edit by themselves: run the tool again.

## The cases
- Each folder is one case. It holds whole resource files, each a copy of the one in `catalog/` with the case's edit;
  the files it doesn't hold are the catalog's. Folders are listed ignoring dot-files.
- **An invalid case has one defect,** so the error can't depend on the order of the checks. A case of several files
  still has one: the other files only keep it the only one (a second world before birth gets a quest and a boss).
- **A valid case** is what a stricter port would wrongly refuse: a text of one space, a world whose only quest is
  retired, an open-ended last world, no world before birth, no titles (a whole file: `titles.json` is `[]`).
- **Making them:** `python3 Tools/ContractCases/make-cases.py` writes every case from the list it holds. Each edit
  says how many times its text must be in the catalog's file, so a catalog edit that moves it stops the run. A new
  case is then listed in `ContractInvalidContentTests` or `ContractValidContentTests`: a folder that isn't listed, or
  a listed one that is missing, fails there.

## How an error is named
`expected.json` has `"code"`, the name of the Swift `ContentDataError` case, then that case's labels as strings.
Kotlin needn't copy the order of Swift's checks, only these rules:
- **Reading comes before validating.** An error of decoding or of a mapper (`undecodable`, `unknownSkill`,
  `unknownAudience`, `invalidWorldAges`, an unknown part in `unknownAppearanceOption`) is the answer whatever a
  validator check would have said.
- **Ids and references come before everything that looks an item up.** `duplicateID` first, then `unknownWorld`,
  then the other checks: a check that finds a card's world or a title's gear may rely on both.
- **A world or title error names the first item, by `order`, that breaks the rule.** With ages `0–5` then `6–5`, the
  second world is named. When a world before the last is open-ended, it is the world after it that isn't in a row.
- `noWeeklyQuest` is only for a world that has quests of its own on offer: retired ones don't count, and a world with
  none is not refused by it.
- `unknownAppearanceOption` and `missingAppearanceOption` name the part as the content does: a child's is `childHair`,
  never `hair`.
- `duplicateID` has `"id"`. For a look option it is `<part>.<id>`, and so is the item of its `emptyText`. For a skill
  with two curves it is the skill.
- The item of a curve's unknown skill is `"skills"`.
- `emptyText` means empty, not blank: a space is text.
- `missingResource` (packaging) and `unknownLicence` (the film music) have no case.

### `undecodable`
A file that can't be read at all is `{"code": "undecodable"}`, with no labels: what a decoder says differs between
the two apps. Swift's `JSONDecoder` is the reference for what can't be read. The three cases:
- `undecodable.missing-key`: a quest without `xp`.
- `undecodable.quoted-number`: `"xp": "31"`.
- `undecodable.fraction`: `"xp": 31.5`.

A default kotlinx.serialization `Json` accepts a quoted integer, so the port needs a strict `Int`. It also needs
`ignoreUnknownKeys` (the catalog has a key no reader knows) and nullable fields with defaults (a key may be missing
or `null`).

Below the values, the two parsers still differ. Each difference found so far makes one app's tests fail on the
file, so neither app reads a card the other reads differently. What was tried on 2026-11-29, Swift's `JSONDecoder`
against kotlinx serialization 1.13.0:
- A key twice in one object: Swift keeps the first value, kotlinx the last. Android refuses the file
  (`rejectDuplicateKeys`, which compares keys decoded), since otherwise both would load it and read different cards.
- A trailing comma, or a UTF-8 byte-order mark at the start: Swift reads the file, Android refuses it.
- A raw tab or newline inside a string, or a lone surrogate (`"\ud800"`): Android reads it, Swift refuses it.
- A UTF-16 file: Swift detects the encoding and reads it, Android refuses it.
- Bytes that aren't UTF-8: Android reads them as U+FFFD, Swift refuses the file.

## Dates, time zones and weeks
The rule goldens of `rules/` pin where `java.time` and Foundation could part. What they leave out, and why:
- **Nothing through a time zone before 1583.** Foundation's Gregorian calendar is Julian before 15 October 1582;
  `java.time` is proleptic. Making a day, its start, and adding or counting days go through a time zone in Swift, so
  their cases start at 1583-01-01. Adding and counting months is pure arithmetic on both sides, so those cases take any
  year, below 0 too, where only floor division gives the right month.
- **Only past clock changes.** The Mac, the CI image, the JDK and the phone carry different tzdata releases; past rules
  don't move. Before 1970 only UTC, Asia/Tokyo and America/New_York, whose history every build of tzdata keeps.
- **The first weekday is an input**, every one from 1 to 7. Which one a locale gives is the platform's data, and a JVM
  test would check the JDK's (it reads `el` as `el-US`, a Sunday), not the phone's ICU (`el` → Greece, a Monday). The
  locale's reader and its golden come with Android's calendar provider, checked against `android.icu`.
- **One calendar system.** The app hands the rules the phone's calendar, which may be Buddhist, Persian, Hebrew and so
  on. `weeks.json`'s `calendars` records that each gives the Gregorian week, and `weekly-quest.json`'s the
  Gregorian pick, so Android has only that one. If a recording ever finds one that doesn't, the question is the Swift
  core's, not the port's.
- **A week around a skipped day.** Samoa and Tokelau skipped 30 December 2011, Kiritimati 31 December 1994. Foundation
  mishandles the week around such a day: one that ends a day late, over the next week's start, or one that doesn't
  hold the date asked for. No such skip is ahead, so those weeks aren't recorded: only the weeks that start after it.
  So no golden pins the floor in `weekNumber`: between two week starts the day count is a multiple of seven but there.

## Ids, hashes and ties
- **The hash is over the uppercase string.** `WeeklyQuest`'s rank is FNV-1a over the UTF-8 of
  `"<uuidString>/<quest id>"`, then a finaliser. Java's `UUID.toString()` is lowercase, so every byte of a letter
  would differ; Kotlin reads `uuidString` from `:domain`'s `UuidString.kt`, the one place the case is made.
- **Unsigned throughout.** Each byte is masked (`Byte.toULong()` sign-extends), the shifts are logical, and ranks
  compare unsigned. The ranks are recorded in both halves of the 64-bit range and over 2-, 3- and 4-byte characters.
  Neither side normalises: an accent as NFC and as NFD hashes apart.
- **An order of ids is the string's,** the same in either case, and never Java's `UUID.compareTo`, which compares two
  signed halves, so `F0…` sorts before `0A…`. The timeline's and the moments' ties are recorded with ids whose two
  orders disagree.
- **Equal instants.** The timeline lists entries at one instant in descending id; a child's moments at one instant
  keep ascending id (a stable sort on the date alone). Both are the Swift core's, recorded.
- **The walk steps by days.** The pick walks back from a week by Foundation's `.weekOfYear`; Kotlin steps seven
  calendar days at a time. `ContractWeeklyQuestTests` checks both land on the same day on every week its runs walk,
  across two midnights the clocks skipped (Santiago and Havana).
- **Not recorded:** a 64-bit rank collision (the quest id decides, but no such pair is known to write down), and an
  order or a lookup of non-ASCII ids. Swift's `String` order and Kotlin's UTF-16 order differ past the BMP, and
  Swift's `==` and `<` treat canonically equivalent strings as one, so `q-é` as NFC and as NFD is one key in Swift and
  two in Kotlin. The fixture's ids and the content's are ASCII.

## Names
- **A name is trimmed as Foundation's `whitespacesAndNewlines` trims it,** which is CoreFoundation's own list, not a
  Unicode category: U+0009–U+000D, U+0020, U+0085, U+00A0, U+1680, U+2000–U+200B, U+2028, U+2029, U+202F, U+205F and
  U+3000. The zero width space U+200B is in it; U+180E, U+FEFF and the other format characters aren't.
  `ContractProfileRulesTests` sweeps every scalar and fails if Foundation's list ever changes.
- Kotlin trims with a predicate of its own over that list, never `trim()` (which also drops U+001C–U+001F and keeps
  U+0085 and U+200B), Java's `strip()` (which keeps U+00A0, U+2007, U+202F, U+0085 and U+200B, and drops U+001C–U+001F)
  or Java's `String.trim()` (which drops everything up to U+0020 and nothing past it). Every character in the list is in
  the BMP, so a `Char` is enough.
- So a name of only U+001F is a name on both sides, and a combining mark after a trailing space keeps the space: the
  trim goes by scalar, not by grapheme. `profile-rules.json` records each.
- **A name compared** is compared as Swift compares strings, by canonical equivalence: a name shown as NFC and saved
  as NFD is not a change. Kotlin compares the NFD forms; its `==` alone compares UTF-16 units. A name stored is never
  normalised, on either side.
- **Every child of an edit is checked before the edit is applied,** so a blank rename of a child no longer there, or a
  blank name on an added id already there, is still refused.
- **A hero is checked by its current id;** a former id is refused (`ContentCatalog`'s lookups honour former ids, the
  rule doesn't).
- **Which error wins** is the Swift core's order: each added child, then each changed one, a name before its day; then
  no children; then the limit; then the hero. The limit refuses only a write that adds a child (ADR-0065 §4).
- **First and last.** Of a duplicated id in what "My family" showed, the first is compared; of two changes to one
  child, the last lands; of an id added twice, the first. Kotlin's `associateBy` keeps the last, so the first is kept by
  hand.

## Progress, titles and gear
- **A player's progress is from their own entries alone,** and is asked as that player's own phone asks it
  (ADR-0065 §3.5): `DadProgress.of(player, …)`, never a bare author id. A first both parents captured counts for each
  capturer once. The replay's player has no children, so a removed child's entries still count (ADR-0065 §4).
- **A card's journal** is the last counted entry with a note or photos, `""` and a lone space included, under the
  card's current id. A boss or a first counts once per child, the earlier, so its journal is that entry's: a later note
  on the same boss isn't it.
- **XP is summed in `Int` with `Math.addExact`,** which throws as Swift's `+` traps, so a total never wraps to a lower
  title. A skill's growth divides as doubles over a `Long` sum, as Swift's `Int` is 64-bit.
- **The title** is the highest order whose cards and XP are both reached, the first of equal orders (Swift's
  `max(by:)`, Kotlin's `maxByOrNull`). A kept title the content doesn't know is never replaced and never asked to be;
  a former id is kept as written.
- **Two gear orders:** the hero's gear is by slot, then by the title that brings each (`GearRules.ordered`, stable);
  a standing's `news` lists gear in title order.
- **Not recorded:** an XP sum that overflows, since the two sides overflow at different sums: Kotlin's `Int` throws
  past 2³¹ − 1, Swift's 64-bit `Int` traps past 2⁶³ − 1. Nor a skill's value at 1, which Swift reaches only past about
  2⁵³ × `halfGrownXP` XP.

## The weekly note
- **Each date is found anew on its own day,** seven calendar days after the last, never 7 × 24 hours on: the first
  moment that day the clock reads the reminder's time. Asked from between the two readings of a repeated time, the
  next date is a week on.
- **A time the clocks skip is the moment they jump** (Athens' Sunday 03:30 on 30 March 2025 is 04:00), never
  `ZonedDateTime.of`'s shift by the gap's length (04:30). Kotlin takes the transition's instant.
- **A time skipped at the end of a day is the jump, which reads the next day:** Nuuk's Saturday 23:30 on 29 March 2025
  is Sunday 00:00, and the next note is six calendar days on: under a Sunday-first week, both in one week.
- Neither side uses its platform's "next matching date": Foundation's `Calendar.nextDate` with `.nextTime` skipped a
  whole week at some changes (Lord Howe's half hour, Nuuk, Chatham) and gave the next whole hour in a gap that doesn't
  start on one (Chatham's 02:45 became 04:00, not 03:45); a repeating trigger drifts across clock changes (ADR-0024 §2).
- The weekday is mapped to `DayOfWeek` in `Weekday.kt` alone; the first weekday changes no date, and every calendar
  system gives the Gregorian dates.
- **The four notes ahead** (`rules/weekly-reminder-schedule.json`) are recorded through the use case. Each scenario is
  `{name, playerID, children, events, reminder, noteTimes, zone, firstWeekday, now, pending, savedNoteTimes}`; a note
  waiting is `{time, questID, childID, body}`. **A wall-clock time** (a note time) is `yyyy-MM-ddTHH:mm` with no zone:
  what the clock reads, turned into a moment only in the zone of the run (ADR-0072 §3). The body is the quest's English
  title, after the child's name and ` · ` when there are several children: both sides' test text, not the app's.
- **A saved note time is read back as Foundation's `Calendar.date(from:)` reads it,** to tell whether this week's note
  has arrived: a time the clocks skip is shifted later by the gap's length (Athens' 03:30 on 29 March 2026 is 04:30),
  not the jump a due date takes. Kotlin's `WallClock.readBack` (`atZone`); `savedTimeInAGap` records it.

## A saga from a copy
- **What every copy must be, whatever its format,** is `SagaCopyRules`: at least one child in the family, any number
  from one; children's ids unique and names non-empty (trimmed as Foundation trims) across the family and the removed;
  entries' ids unique; at most five photos an entry; no photo on two entries or twice on one. Checked in that order,
  the first failing check is the error. Never checked: content ids, the hero, a birth day after today, an entry's
  child or author, the entries' order.
- **What each format checks for itself isn't here:** entry sizes, a photo's pixels, photo ids as UUIDs, the
  manifest's counts, checksums, the format's kind and version, how dates are written. iOS's `.dadsaga` is Apple Archive
  with LZFSE; Android's copy is its own format (ADR-0084 §4), and its 2.3a writes its limits down.
- Photo ids are ASCII in every case: Swift's sets compare strings by canonical equivalence and Kotlin's by UTF-16
  units, and each format's reader refuses a photo id that isn't a UUID.

## The saga film
- **The shape:** a period is `{kind, number?, worldID?}`, `kind` being `year`, `world` or `everything`. An interval is
  `{start?, end?}`: a missing one is open (Swift's `.distantPast` and `.distantFuture`), and no interval at all is a
  missing `interval`. An occasion is `{id, answerIDs, kind, years?, worldID?, childID, date, period}`, `kind` being
  `birthday` or `newWorld` and `worldID` the world left; `answerIDs` and `answered` are ascending. A case's own `worlds`
  are `{id, order, min?, max?, formerIDs}`: no `min` is before birth, no `max` open-ended; without them it is on
  `catalog/`. Each look of an offers case asks for every child alone and for the family in the case's order.
- **An occasion's id starts with the child's uppercase id:** an answer is kept by it, so a lowercase one is another id.
- **A birthday comes before a world's end on the same day** (ADR-0078); otherwise the newest is offered, and an
  answered one is replaced by no older one. Of two worlds that end on one day, the first in the catalog's order: Swift's
  `max(by:)` and Kotlin's `maxWithOrNull` both keep the first of equals.
- **The 30 days are days on the calendar,** recorded across both clock changes, where 720 hours would be an hour off.
- **The pacing** is the standard one, its seconds as bits.
- **A film** is `{name, worlds, zone, child, heroID, events, period, now, storyboard?, choices}`; the credits count the
  hero's entries alone. Its storyboard is `{asOf, ageMonths?, spanStart, spanEnd, seconds, scenes, photosShownAlone}`, a
  missing one a period with no film. A scene is `{kind, seconds, worldID?, number?, entryID?, photoID?, questsDone?,
  bossesBeaten?}`, `kind` being `opening`, `chapter`, `entry`, `photo` or `credits`. Seconds and a rating's score are
  bits: the film's length is added in the scenes' order, and the firsts' share of the time left is one division.
- **The storyboard's cards** are the recorder's own, since `catalog/` has too few to fill a film: the quest `q1`, the
  bosses `b1` to `b40` and the firsts `f1` to `f30`, all from birth, with each case's own `worlds`.
- **Thinning rounds a half away from zero,** as Swift's `.rounded()`: the place kept is `i × (n − 1) ÷ (keep − 1)`, and
  4.5 is 5. Kotlin's `round` takes it to 4. Four films show the difference, one for each kind of scene thinned.
- **Each of a film's `choices`** is `{name, ratings, unreadable, photoChoices, storyboard}`: the photos as rated and
  read, and the film with them chosen. Ratings go by photo id, and the sets are ascending. A score of `-0` ties with
  `0`, as Swift's `==`; Kotlin's `compareTo` and a data class's `equals` tell them apart.

## The film's timing
- **The films are the storyboard's** (ADR-0118 §5): each film of `saga-storyboard.json` that has one, then each of its
  choices as `"<film> / <choice>"`, made again from that file's inputs on both sides. `{framesPerSecond, rounding,
  films}`; a film is `{name, clips, frameCount}` and a clip `{frames, transitionFrames?, fadeFrames?}`, the first clip
  with neither (it cuts in). `transitionFrames` is the fade asked for (12, or 9 between two photos alone),
  `fadeFrames` the one `:filmkit` gives (cut short so a clip ends as itself; no case's clip is short enough for that,
  so the unit tests on both sides hold the cut).
- **A scene's frames** are its seconds × 30 rounded half away from zero, at least 1, each scene on its own: a 90 s film
  can be 2,701 frames. `rounding` holds lengths no case has, as bits, with their frames: 0.75 s and 2.75 s are where rounding
  to even would differ.
- **Not recorded:** the camera's motion, the cards, the photos and the music; the read-back on a device checks what is
  drawn and when (`:filmkit`'s `FilmReadBackTests`).

## Photo subject
- **A case is a photo as a device saw it** (ADR-0047 §3, ADR-0121 §3): `{name, faces, salientObjects}`, then the
  answers `foreground` and `framing?`. A face is `{region, isChild?}`: `isChild` is a missing key when the device
  couldn't tell, which is every face Android's detector finds. A region is `{left, top, width, height}` in the photo's
  unit square, (0, 0) its top left, each number as bits.
- **`foreground`** has one answer for each face, in order: whether it is at least a third of the tallest face's height,
  among all the photo's faces. The third is `tallest × (1 ÷ 3)`, multiplied, never divided: the cases hold a face at
  exactly that height, which is near, and an ulp either side.
- **`framing`** is `{region, showsChild}`, or a missing key for a photo with no subject. The near faces that look like
  a child's, or every near face when none does, each grown by 35 % of its own size on every side and cut to the photo,
  then joined; with no face, the salient objects joined as they are. A photo with a face never frames its salient
  objects: its tallest face is always near. A width or height below zero is zero.
- **Not recorded:** how a device finds a face. iOS's Vision gives boxes and Android's `FaceDetector` gives eyes, which
  Android turns into a box with its own tested numbers (ADR-0121 §2).

## Screen queries
- **Recorded through the use cases.** Each saga is written to an in-memory store with one `replaceAll(with:)`, then
  read by `DefaultGetHomeOverviewUseCase` and `DefaultGetTimelineUseCase` as home and the timeline read it. Kotlin
  seeds `:application`'s test fixtures with the same saga and runs its use cases of the same names.
- **The shape:** `{"sagas": [{name, saga?, timeline, homes}]}`. A `saga` is `{playerID, hasPartner, children,
  removedChildren, events, outfit, kept}`, a missing one no saga at all; the hero and the look are read by no query
  and stay out. `timeline` is the entries' ids, newest first. A home is `{childID?, worldID?, instant, zone,
  answered, overview?}`: `answered` the ids of the film offers the dad has answered, ascending, and a missing
  `overview` home with no family. An overview is `{childID, today, ageMonths?, isBeyondContent, currentWorldID?,
  reachedWorldIDs, shownWorldID?, isShowingCurrentWorld, isShowingWorldAhead, family, questIDs, bossIDs,
  situationalBossIDs, defeatedBossIDs, capturedFirstIDs, totalXP, cardsDone, skills, titleID?, news?, gearIDs,
  equippedGearIDs, worlds, sagaOffer?}`: `skills` is `[{skill, value}]`, the value as bits; `worlds` the map's
  counts, `{worldID, questsDone, bossesDone}` in the catalog's order; the two boss and capture sets ascending;
  `sagaOffer` an occasion as `rules/saga-film-rules.json` writes it, missing when no film is offered.
- **The cards are picked by position** (`Tests/DataTests/ScreenQueriesContract.swift`): the worlds after birth; the
  first quest not retired of the first two of them and of the world before birth; the second world's first boss that
  isn't situational; the first situational boss; the first first after birth that isn't retired; the first former
  quest id; the first two titles; and the first gear item. So a card renamed or added needs no recorder edit.
- **The zone case:** at `2026-01-14T22:30:00Z` Athens is on 15 January and UTC on the 14th, a plain +2 offset far from
  any clock change. Child A is born so that the day moves her from one world to the one before.
- **The film offer:** in Athens child A left her first world that day, so home offers its film, whichever child it
  shows; in UTC she hasn't yet. Her answer takes the offer away; the same id in lowercase is another id, and other
  children's answers leave hers.
- **Not recorded:** the rules underneath (the film's periods and offers, the unlock rules, progress, moments, standing,
  gear, the timeline), which have goldens of their own.
- **A card change records `smoke/` again:** any change but its text (an id, an age, an audience, XP, a skill, a flag,
  a world's span, a title or its gear, a card's place in its file); a change of text alone doesn't, since the file
  holds no text. Kotlin reads the cards in place, so nothing is pending: record, commit, and Android follows. A card
  change that leaves the content without what the recorder picks (a situational boss, a second title) fails it with
  a `ContractValueError` that names it. `rules/` is on `catalog/` and is never recorded again for a card edit.

## Links
- **The inputs are URIs by RFC 3986,** read with `URL(string:encodingInvalidCharacters: false)`. A string that isn't
  one (a space, a raw `é`) is each platform's parser's, and isn't recorded.
- Kotlin splits a URL by RFC 3986's Appendix B and decodes each part after splitting, as `URLComponents` does; never
  `java.net.URI` (RFC 2396, which decodes the query first), `URLDecoder` (a `+` as a space) or `android.net.Uri`.
- **The path is split at every `/` scalar,** never by grapheme: Swift's `Character` split would keep a `/` followed
  by a combining mark (`q1/%CC%81`) inside one part.
- The scheme and host are compared as written: `DADSAGA://` and `//CHILD/` are no links. A user, a port and a fragment
  are ignored, empty path parts dropped, the first `child` item read.
- **An id is read as `UUID(uuidString:)` reads one, in exactly 36 characters** (Kotlin's `uuidOrNull`): never
  `UUID.fromString` alone, which takes `1-1-1-1-1`. `AppLink` checks the length itself, since `UUID(uuidString:)` stops
  at a NUL.
- **The URL Kotlin writes is Swift's to the byte:** the sweep of printable ASCII in `urls` shows which characters the
  path keeps and which become `%XX`, in uppercase hex.

## Design tokens
- **A colour** is `#RRGGBB`: six uppercase hex digits, zero-padded, sRGB and opaque (`ContractValues.colorText`).
  **A pair** is exactly `{light, dark}`. **A fraction** is its 64 bits in hex (`fractionText`). **Points** are whole
  numbers, drawn as dp on Android.
- **A font** is `{textStyle, weight?, design?}` in SwiftUI's names: one of the 11 text styles, one of the nine
  `Font.Weight`s (`ultraLight` … `black`), and `default`, `serif`, `rounded` or `monospaced`. A missing key is the
  style's own.
- **Name → value groups** (`ground`, `text`, `tint.colors`, `heroInk`, `spacing`, `radius`, `font`): a new key needs
  nothing on Android. A name is `[a-z][A-Za-z0-9]*` and not a Kotlin keyword.
- **The fixed groups** (`tint`'s `onTint`, `washOpacity` and `ghostOpacity`, `photoLabel`, `filmInk`, `filmLayout`: the
  film's type, spacing and margins as fractions of its frame, ADR-0122 §4) are an exact set
  of keys, as is the set of groups. A new field or group fails Android's build until the generator knows it, in the
  same pull request.
- **Never pending:** the file is read by the build, not replayed by a test, so Android follows it at once. A token
  change on iOS records it in the same pull request, and `android-tests` regenerates on it.
- A new token gets its line in `Tests/DesignSystemTests/DesignTokensContract.swift`; each token enum in
  `Tokens.swift` and `FilmTokens.swift` says so.

## Hero art
The dad and the children as descriptions (ADR-0093, ADR-0094): `HeroArt`'s builders make a tree of `ArtNode`s that
each platform's renderer draws. `dad.json` holds that tree for 45 figures and `children.json` for 40, which Kotlin's
builders must make to the bit.

### What a node means
- **Coordinates** are the figure's design units, y down; the canvas is 110 × 160 for the dad and 80 × 120 for a child
  (`metrics.canvas`), and the root node's centre is the canvas's centre. A node's centre sits at its parent's centre
  plus its `offset`.
- **The ground** is `metrics.groundInset` (11 for the dad, 6 for a child) above the canvas's bottom: the figure stands
  on it. An avatar drawn `size` high is the canvas scaled by `size / 160` (`size / 120`), so its ground is
  `size × 11 / 160` (`size × 6 / 120`) above the bottom of its frame. Every child stage stands on the same ground:
  its body is one group scaled about its centre, which is the ground point at rest and moves with the bob and the
  cheer's hop.
- **Each node is drawn in one order,** `ArtView`'s:
  1. the content in its frame: a shape filling its `size`, a symbol, a text, or the children back to front;
  2. the clip, on the content only: the effects drawn later spread beyond it;
  3. the opacity, before the effects, so the shadows take the faded alpha;
  4. the effects, in the node's own frame, so inside its scale, rotation and offset: they turn and scale with it;
  5. the scale, then the rotation, then the offset. Pivots are measured from the node's centre. Positive degrees turn
     clockwise on screen.
- **Children** are drawn in order, back to front. `part` is unique among siblings.
- **The cheer changes numbers only:** a figure's cheering description has its resting one's tree, the same parts in
  the same order, the same kinds of content, shape and paint and the same colour references; only numbers differ.
  iOS's spring animates each number through SwiftUI's modifiers; Android's blends the two descriptions number by
  number (ADR-0095), and its tests hold every figure to the rule.
- **Opacity and clip** are on leaves only. A clip `rect` is in the leaf's frame, its origin at the frame's top left; a
  clip shape fills the frame.
- **Effects** act on the node drawn as one layer, in order, two at most: `outline` is four hard shadows, +width and
  −width horizontally, then vertically, each in the colour at the alpha of what is drawn so far; `glow` is one soft shadow.
- **Shapes** fill their frame: `circle` is inscribed in the shorter side and centred; `ellipseArc <start> <end>` is
  the ellipse's arc between two fractions of a turn, `0 ≤ start < end ≤ 1`, measured from its rightmost point
  clockwise on screen (SwiftUI's `Ellipse().trim(from:to:)`, Compose's `addArc` from `start × 360°` sweeping
  `(end − start) × 360°`), filled with its chord closing it or stroked and open; `ellipseArc 0.5 1.0` is a dome.
  Fractions other than quarter turns are only used on a square frame, where a trim along the outline and an arc by
  angle agree to well under a pixel (iOS trims along Bézier curves). A corner radius never exceeds half the shorter
  side; iOS draws corners continuous, Android circular.
- **Paints:** a gradient is vertical, top colour then bottom, over the leaf's frame, not its visible outline. A
  `stroke` is centred on the outline, a `strokeBorder` lies inside it: as SwiftUI's `inset(by: width / 2)` then
  `stroke`, the frame is inset by half the width on each side and a corner radius loses half the width, never going
  below 0 (a capsule and a circle stay a capsule and a circle in the smaller frame). Only the rectangles, the capsule,
  the ellipse and the circle can be inset: on `ellipseArc` and the custom shapes a `strokeBorder` is drawn as a
  `stroke`, as `ArtView` draws it (no golden asks for one).
- **Symbols** are named as on iOS (`bolt.fill`, `lightbulb.fill`), at a point size.

### The grammar
`dad.json` and `children.json` are `{metrics: {canvas, groundInset}, figures: [...]}`; `shapes.json` is `{shapes: [...]}`.

A node is one object whose fields are strings, plus `effects` (an array of strings) and `children` (an array of
nodes). **A node is a group exactly when it has `children`,** which may be `[]`; a leaf has `size` and `shape` with
one paint, or `symbol`, or `text`. A missing field is the identity or nothing: an offset of 0, a rotation of 0
degrees and a scale of 1 × 1 whatever their pivots, an opacity of 1; ±0 alike.

| Field | Text |
|---|---|
| `part` | its name |
| `size` | `"13.0 22.0"` (width, height) |
| `offset` | `"-9.0 40.0"` |
| `rotation` | `"8.0 0.0 -16.0"` (degrees, pivot x, pivot y) |
| `scale` | `"1.0 0.1 0.0 0.0"` (x, y, pivot x, pivot y) |
| `shape` | `rectangle`, `roundedRectangle 5.0`, `unevenRoundedRectangle 4.0 3.0 3.0 4.0` (top leading, bottom leading, bottom trailing, top trailing), `capsule`, `ellipse`, `circle`, `ellipseArc 0.1 0.8` (start, end), `trapezoid 0.55`, `shield`, `crestLetter`, `mouth 1.0`, `sparkle` |
| `fill` | one colour, `"ink.ink@0.15"`, or a gradient's top and bottom, `"ink.gold ink.orange"` |
| `stroke`, `strokeBorder` | `"ink.ink 1.8"`; the cap and join after the width unless both are the defaults (butt, miter): `"ink.highlight 2.2 round round"`; then `dash` and its lengths, if any |
| `clip` | `"rect 0.0 0.0 40.0 10.0"` (x, y, width, height), or a shape |
| `opacity` | `"0.0"` |
| `effects` | `["outline 0.7 ink.ink@0.75", "glow ink.gold@0.675 3.5"]` (`glow <colour> <radius>`) |
| `symbol` | `"bolt.fill 11.0 ink.gold"` (name, point size, colour) |
| `text` | `"A 5.5 ink.highlight"` (the text, point size, colour; black, rounded): the wardrobe's block letters, in no golden yet |

- **A colour** is `ink.<token>` (the `heroInk` names of `design-tokens.json`), `skin.<tone>.base` or
  `skin.<tone>.shade`, `hair.<hair tone>`, `clothes.<stage>.base` or `clothes.<stage>.shade` (a child's clothes, by
  `baby`, `toddler`, `preschooler` or `kid`) or `text.secondary`, with `@<opacity>` only when the opacity isn't 1.
  The renderer resolves it in the current appearance; `palette.json` holds the skin, hair and clothes values.
- **A figure** is `{name, inputs, figure}`. `inputs` is `{style, skin, features: {hair, hairColor, beard, glasses},
  items, medals, pose: {bob, breath, eyeScale, look, sway, glow, pump}, isCheering}`, names being Swift's case names
  and the pose's numbers decimal text. **A child** is the same, its `inputs` being `{stage, gender, skin, traits,
  features?, pose, isCheering}`, `traits` a list of `smile`, `tooth`, `walks` and `partyHat`; a baby who walks is drawn
  standing, as a toddler. `features` is `{hair?, hairColor?, accessory?, glasses?}`: a part left out isn't chosen and is
  the standard for the age and gender, as is a child without the key; accessory `off` is the dad's choice of none. A baby
  with a style he can't wear is drawn with `short`, which is settled before a walking baby becomes a toddler. `metrics` holds the `canvas` and the `groundInset`.
- **A path** (`shapes.json`) is `{shape, rect, path}`: `rect` is `x y width height`; `path` is the elements
  `HeroShapePaths` and `Sparkle.elements(in:)` compute in `Double`: `move x y`, `line x y`, `quad <to x> <to y>
  <control x> <control y>`, `cubic <to x> <to y> <c1 x> <c1 y> <c2 x> <c2 y>`, `close`. In the rect, `maxX` is
  `x + width` and `midX` is `x + width / 2`, and likewise down. They are recorded before SwiftUI's `Path`, which
  stores `Float`, sees them; Kotlin's `ShapePath` computes them in `Double` too and rounds only to draw. Compose takes
  the control points first: `quadraticTo(control, to)` and `cubicTo(c1, c2, to)`.
- **The palette** is `{skin: {<tone>: {base, shade}}, hair: {<hair tone>}, naturalHair: {<tone>: <colour>}, styleTint:
  {<style>: <ink>}, clothes: {<stage>: {base, shade}}}`, each colour a pair `{light, dark}` of `#RRGGBB`. A hair
  tone is what is painted; salt and pepper is a choice made of two of them (ADR-0131 §7). A style's
  tint is a `heroInk` name, without `ink.`.

### Numbers as decimal text
- **A number here is Swift's `description` of the `Double`,** the shortest text that reads back to the same bits:
  `-10.35`, `-9.450000000000001`. The recorder refuses one that isn't finite or doesn't read back
  (`ContractValues.decimalText`). Kotlin parses it with `toDouble()`, which rounds correctly, and compares bits.
- **Why not hex, as the rest of the contract writes fractions:** an art change's diff is read by a reviewer, and
  `-9.0 40.0` reads where `c022000000000000 4044000000000000` doesn't. A decimal parsed on both sides is as exact as
  hex. Kotlin never writes one, so the two platforms' ways of writing numbers (`1e-05` against `1.0E-5`) never meet.
- **Only +, −, × and ÷ on recorded inputs** reach the golden, which IEEE 754 rounds the same on both sides. Kotlin keeps
  Swift's order and parentheses: the "low" pose's inexact decimals catch a reordered sum or a fused multiply-add.

### The cases
- **The first 13 figures** are 1.0's dads, whose trees change only by the patch at the
  temples, `hair.under` (ADR-0131 §7). They hold every style twice (Super
  Dad three times), each style cheering once, every hair, hair colour, beard and glasses choice of 1.0, every skin tone
  and item, and 0 to 6 medals; the pairs the code ties together: Super Dad's quiff and
  a shaved head, the shades over glasses and Smart Dad's glasses without the choice, Strong Dad's wider arm holding
  the mug, two items in one slot.
- **The 32 looks** after them are ADR-0131's, named by the whole look: each new hair free, under a hat and with Strong
  Dad's band, the turban in their place, each new beard, salt and pepper and white once on every kind of hair,
  some with a beard and some without, and each glasses choice on Smart Dad, Cool Dad and another.
- **Poses are inputs:** rest; "high", the top of every idle wave; "low", decimals no binary fraction holds with the
  eyes mid-blink. `HeroPose(time:)` uses `sin`, which neither platform rounds correctly, so it isn't recorded;
  Kotlin's port has tests of its own (ADR-0095).
- **The first 10 children** are 1.0's, whose trees change only by the girls' pigtails and ponytail (ADR-0131
  §7). They hold every stage and gender, each trait (the dummy without a smile or a tooth), every skin tone
  twice, each stage cheering once and a baby who walks, in the same three poses.
- **The 30 after them** are ADR-0131's: each style at each stage that can wear it, each accessory, colour and pair of
  glasses, some parts not chosen, and a baby with a style he can't wear. Their inputs have `features`, which holds only
  the parts that are chosen; a child with nothing chosen has no such key.
- **Not recorded:** the wardrobe's detailed icons (letters, dashed strokes), which come with Android's 2.9a.

### The reference set
- `reference/` holds 34 images drawn by iOS through `Tools/LaunchLogo`: 12 dads (every style at rest and cheering,
  with looks, gear and medals) and 8 children (every stage and gender, with traits) of 1.0, then 8 dads and 6 children
  with the looks of ADR-0131, numbered after them. Each is on its own canvas at 3 px a unit, on
  `DSColor.background`, in one appearance, named `dad-NN-<style>-<rest|cheer>-<light|dark>.png` and
  `child-NN-<stage>-<gender>-<rest|cheer>-<light|dark>.png`. Android's showcase draws the same figures, captioned
  with these names, to be compared by eye (ADR-0084 §3).
- They are drawn again only with an art change: renders vary by a pixel from run to run, so an image that changed
  without an art change is restored, not committed, as `web/assets/og.png` is.

## The pending list
- **Every recorded file here is replayed by a Kotlin test, or listed.** `android/contract-pending.json` is for a
  replay that fails after a rule change whose Kotlin port is deferred (ADR-0083 §6), and for a file recorded before
  its Kotlin replay exists (no replay counts as a failing one; such an entry never passes, so it leaves the list when
  its replay lands): the pull request lists each such file there, and the list blocks only Android's releases.
  Swift's `ContractCoverageTests` (DataTests) fails on a file here that is neither an input nor the `at:` path of a
  `Contract.check` in a Swift test, so deleting a Swift test deletes its file too, and Kotlin stops replaying it.
  Android's `ContractCoverageTests` fails on a file under `contract/` that is neither an input, a case, replayed by
  a Kotlin test, read by the build (`design-tokens.json`) nor listed, so a pull request on the Swift side that
  records a new golden without its Kotlin replay lists it.
- A pull request that changes a rule records again, and ports the Kotlin or lists the file.
