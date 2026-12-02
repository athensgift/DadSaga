# Android's UI strings (ADR-0085)

`:localization` generates `values/strings.xml` (English, the default) and `values-el/strings.xml` in
`android/localization/build/generated/strings/res` on every build, from:
- `Packages/DadSagaKit/Sources/Localization/Resources/Localizable.xcstrings` (catalog id `localization`);
- `Widget/Localizable.xcstrings` (`widget`);
- `android/strings/Android.xcstrings` (`android`): Android's own text.

`App/Resources/InfoPlist.xcstrings` isn't read. Nothing generated is committed, and no module writes a `<string>` or
`<plurals>` by hand. Kotlin uses the generated `Strings` in `…/strings/kotlin` (ADR-0096 §2): `Strings.tryAgain`, or a
function of the key's arguments, `Strings.questsCount(count)`, each a `LocalizedText` resolved with
`resolve(context.resourcesInAppLanguage())`. detekt refuses an import of `:localization`'s `R`.

## `names.json`
The only place names come from: a list of `{"name", "catalog", "key"}`, sorted by name, one per key. A name is
`[a-z][a-z0-9_]*`, at most 80 characters, and not a Java or Kotlin keyword or literal. Its camelCase form is its member
in `Strings` (`try_again` → `tryAgain`): two names with one camelCase form, or one whose form is a keyword (`do_` →
`do`), fail the build. The generator never makes one up.

| Change | What the pull request does |
|---|---|
| A new key | adds its entry; the build fails with the entry to add, and writes every suggestion to `android/localization/build/tmp/generateStrings/names-suggested.json`. Read the suggestion and shorten it if you like: the name is then fixed |
| A key's English changes | edits that entry's `key`; the **name stays**. A changed argument changes the member's parameters, so every caller fails to compile until it moves |
| Only the Greek, or the English value of a key that stays | nothing here |
| A key removed | deletes its entry, and moves any Kotlin that used it in the same pull request |
| A key comes to name an Apple product | deletes its entry; Kotlin that used it gets its own sentence in `Android.xcstrings` in the same pull request |
| A name renamed | only with every caller, in one pull request |

## The Apple words
A string of the `localization` or `widget` catalog whose key or any el or en form says `iPhone`, `iPad`, `iOS`, `Mac`,
`macOS`, `App Store`, `AirDrop`, `Files`, `iCloud`, `Mail`, `Apple`, `Face ID`, `Siri`, `Safari` or `TestFlight`
(case-sensitive, as a whole word, a plural `s` or a trailing `OS` included) isn't generated, so Kotlin can't use it and `names.json` may not name it. Android writes its own sentence in `Android.xcstrings`.

## `Android.xcstrings`
Xcode's catalog format. Every entry has el and en, plurals only `one` and `other`, specifiers only `%@` and `%lld`
(written positional on Android). It may name an iPhone. It may not say XP, a level or a lock (iOS's `CatalogTests`
rules), and it may not repeat a key the Localization catalog has: use that one's name.

## The command
```bash
. /Volumes/LionDisk/Projects/DadSaga-planning/spike-swift-android/env.sh
(cd android && ./gradlew :localization:generateStrings -q)
```
