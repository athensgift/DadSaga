# ADR-0085: Android's UI strings are generated in the build from two shared catalogs and Android's own, under names kept in `names.json`; a shared string that names an Apple product isn't generated

**Status:** Accepted (2026-11-29; proposed 2026-11-29). The architect drafted it for Android PR 1.5a (`android-plan.md` §5, Phase 1); the
plan is `pr-1.5a-strings-plan.md`, in the owner's planning notes, outside this repository. It changes:
- **ADR-0084:**
  - §2: a `:localization` module, the twin of iOS's `Localization` target; `:presentation`, `:widget` and `:app`
    depend on it.
  - §3, the "UI strings" row:
    - Android reads two catalogs, not three: `App/Resources/InfoPlist.xcstrings` isn't read.
    - The XML is generated in the build, not committed.
    - "Can't be used from Android" means not generated.
    - Its words gain `iPad`, `Mac`, `Mail`, `Apple`, `Face ID`, `Siri`, `Safari` and `TestFlight`.
- **ADR-0027** (§3, Consequences): a new key, or a key whose English changes, also gives or moves its Android name in
  `android/strings/names.json` in the same pull request, unless it names an Apple product. A change to the Greek, or to
  an English value whose key stays, needs nothing on Android.

## Context
- **What ADR-0084 §3 asks for:**
  - The three catalogs generate `strings.xml` for `values` and `values-el`, `<plurals>` included.
  - The names are stable and kept in `android/strings/names.json`. The keys are English sentences.
  - Android-only text lives in `android/strings/Android.xcstrings`.
  - The build fails on a key without el or en, or without a name.
  - A shared string naming iPhone, iOS, App Store, AirDrop, Files or iCloud can't be used from Android.
- **The catalogs today:**
  - **`Localization/Resources/Localizable.xcstrings`:** 259 keys, all with explicit el and en. 251 are plain, and 8
    are plurals with exactly `one` and `other` in both languages. There are no device variations and no
    substitutions.
    - Specifiers: `%@` and `%lld`, and in one Greek value `%1$@ · %2$@`.
    - 40 values hold a straight apostrophe, and one holds `&`.
    - 16 name an Apple product. Fifteen say iPhone, iOS or iCloud; one is "Mail couldn't open. Write to us at %@".
  - **`Widget/Localizable.xcstrings`:** 6 keys with el and en, which the widget gallery and its settings show, plus
    `"%@"`, marked not to translate.
  - **`App/Resources/InfoPlist.xcstrings`:** Info.plist keys, not sentences:
    - the bundle names, in English only and not translated;
    - the camera and photo-library prompts;
    - the copy's file-type name;
    - the privacy page's URL.
- **What Android uses of InfoPlist:** nothing.
  - Photos are taken through our own `FileProvider`, with no camera permission (ADR-0084 §4), so there is no camera
    prompt. How a film is saved is the film PR's to decide; whatever it shows the dad is Android's own text.
  - Android's copy is a format of its own.
  - The privacy pages have a section per app (ADR-0083 §7), so Android's link may carry its own anchor.
- **Android's resources** (developer.android.com, read 2026-11-29):
  - The escaping: `\@` and `\?` at the start, `\'`, `\"`, `\n`, `\t` and `\uXXXX`. Whitespace collapses after the XML
    is parsed.
  - In English a `zero` plural "is ignored even if the quantity is 0". iOS uses it for 0.
  - `getString` and `getQuantityString` format "as if using Formatter".
  - aapt2 flags several non-positional substitutions in one string.
- **AGP's variant API** takes a task's output as a generated resource directory (`addGeneratedSourceDirectory`), and
  Android Studio sees it.
- **iOS's `CatalogTests`** check the three catalogs:
  - completeness;
  - Greek placeholders against the key's, compared as sorted types;
  - the product words: no XP, a level only in «Επίπεδο %lld», no locks.

  No Swift test reads `android/`, and an Android-only pull request ends the Swift jobs at their scope step
  (ADR-0083 §5).
- **Nothing persists a resource name.** A Kotlin reference to one that is gone doesn't compile.

## Decision

### 1. Two shared catalogs and Android's own
- **Read:**
  - `Packages/DadSagaKit/Sources/Localization/Resources/Localizable.xcstrings` (id `localization`);
  - `Widget/Localizable.xcstrings` (`widget`);
  - `android/strings/Android.xcstrings` (`android`).
- **`App/Resources/InfoPlist.xcstrings` isn't read.** An Android need for one of its texts gets its own sentence in
  `Android.xcstrings`.
- **An entry marked not to translate is skipped:** it is never generated and has no name.

### 2. Generated in the build, in `:localization`
- **The module:** `:localization` is an Android library holding only the generated resources. It is the twin of
  ADR-0027 §1's target.
  - It depends on nothing.
  - `:presentation`, `:widget` and `:app` depend on it.
  - It is a row in `ModuleRules.kt`.
- **The task:** build-logic's `generateStrings` writes `values/strings.xml` and `values-el/strings.xml` into its build
  directory and adds them to every variant's resources.
  - English is the default folder, so every language but Greek gets English (ADR-0027 §2, ADR-0077).
  - Nothing generated is committed.
- **Any build that merges resources runs it,** so a broken input fails every build, not only `check`. The root `check`
  names the task and the app's release resource link, so aapt2 reads the XML in CI.
- **No `<string>`, `<plurals>` or `<string-array>` is written by hand** in any module. A check under `check` finds one.

### 3. Names
- **`android/strings/names.json` is the only source of names.** It is a JSON list of `{"name", "catalog", "key"}`,
  sorted by name, one per (catalog, key), each name unique.
  - A name is `[a-z][a-z0-9_]*`, at most 80 characters, and not a Java or Kotlin keyword or literal.
  - The generator never makes one up. A key without a name fails with a suggested entry, and every suggestion is
    written to a file beside the task's output.
- **Every generated entry has exactly one name, and every name points at one.** A name for a missing, skipped or
  denied key fails, and says which.
- **When a key's English changes, its entry's `key` is edited and the name stays.** A name changes only with every
  caller, in one pull request. The compiler finds a removed or renamed name that is still used. Reusing a name after
  its key went is harmless, since its callers went first and nothing stores it. Pointing a kept name at a sentence of
  another meaning is the reviewer's to catch.

### 4. A shared string that names an Apple product isn't generated
- **The words:** `iPhone`, `iPad`, `iOS`, `Mac`, `macOS`, `App Store`, `AirDrop`, `Files`, `iCloud`, `Mail`, `Apple`,
  `Face ID`, `Siri`, `Safari`, `TestFlight`. The last five, `Mac` and `macOS` match nothing today; they are listed
  before a string needs them.
- **How they match:** case-sensitive, with no letter or digit on either side, a plural `s` or a trailing `OS` included
  ("iPhones", "iPadOS"); the space of a two-word name matches any space, a non-breaking one included.
- **Where:** the key and every el and en form of a `localization` or `widget` entry.
- **What it means:** such an entry is not generated, so no Kotlin can refer to it, and `names.json` may not name it.
  Android writes its own sentence in `Android.xcstrings`.
- **Not matched:** Apple's app names that are ordinary words ("Photos", "Settings"), which begin ordinary sentences.
  Every string that means them today also says iPhone; review watches the rest.

### 5. Conversion
- **Specifiers:**
  - `%@` becomes `%n$s` and `%lld` becomes `%n$d`, always positional. Explicit positions are kept.
  - The key's specifiers are the signature. Each value's must match it by position and type, and a value may leave
    one out.
  - `%%` stays where the string has arguments. Without arguments it becomes `%`, with `formatted="false"`.
  - Any other specifier fails, and so does mixing sequential and positional ones.
- **Plurals:**
  - exactly `one` and `other` in both languages, the CLDR cardinal categories of el and en;
  - one number argument, the count.

  `zero`, `few`, device variations and substitutions fail, as do a missing language, an empty value, a source
  language other than `en` and a catalog version other than `1.0`. Unknown metadata is ignored.
- **Escaping:**
  - Android's first: `\`, `'` and `"`, newlines and tabs, a leading `@` or `?`, and any whitespace but U+0020 as
    `\uXXXX`.
  - aapt2 collapses and trims runs of U+0020 whether or not they are escaped (checked with aapt2 2.20 on 2026-11-29),
    so a value whose spaces lead, trail or touch is written inside `"…"`, where they are kept.
  - Then XML's: `&`, `<`, `>`.
  - Other control characters fail, `\r` included.
- **The files:** sorted by name, deterministic, `tools:locale="en"` on the default, a header saying they are
  generated.

### 6. Android's own catalog
- **Format and rules:** `Android.xcstrings` has the catalogs' format and §5's rules.
- **Apple words:** not checked. Android's text may say a copy was made on an iPhone (ADR-0084 §4).
- **`CatalogTests`' word rules, in the build:** no "XP", no level, no lock, in any case or accent, with no exception.
  No Swift test reads this file.
- **No key the Localization catalog has:** Android uses the shared one. The widget's catalog, which holds what the
  system shows, may repeat a word.
- **Its first entry** is `app_name`, the launcher label.

## Rejected
- **Committing the generated XML and checking that regenerating changes nothing.**
  - It is a second copy of every string.
  - Every Greek or English wording edit on iOS would then regenerate Android files in the same pull request, which an
    iOS session doesn't build.
  - It would double every string pull request's diff.
  - It detects drift where generating in the build removes it. The converter's tests pin its output instead.
- **Reading InfoPlist, or reading only the keys `names.json` names:** a second mode of the generator for a URL Android
  may want with its own anchor, and prompts it doesn't have.
- **Generating denied strings and flagging their use:** a lint rule or a review would have to find every use. A string
  that isn't generated can't be used.
- **Names derived from the English text:** every copy edit would rename a resource and break its callers.
- **`names.json` as an object keyed by name or by key:** a duplicate key in a JSON object is read as the last one,
  silently.
- **A ledger of every name ever given, or a check of `names.json` against the base branch:**
  - The compiler already catches a removed or renamed name in use.
  - Reuse after a removal is harmless.
  - The diff would need a full-depth checkout in `android-tests`, and pushes have no base.
- **A prefix on every name,** against a library's resource of the same name: it adds noise at every call site. The
  replay in Deferred reads every name back through the app's merged resources.
- **Matching Apple's app names ("Photos", "Settings") as words:** they begin ordinary sentences.

## Deferred
- **Android PR 2.2b, with Robolectric:** a replay reads every name back through the app's resources:
  - in `en`, `el` and a third language that falls back to English;
  - each compared with the catalog value formatted as Swift formats it;
  - plurals at 0, 1, 2 and 5.
- **Android PR 2.5a:** how view states carry text, and whether the generator also writes typed Kotlin accessors. Then
  a new argument under a kept name would break the compile, which no check does today.
  - A string with no arguments that holds `%%` is written as a bare `%` with `formatted="false"`. Whatever resolves a
    text id with its arguments must call `getString(id)` when there are none: `getString(id, *emptyArray())` still
    formats, and throws on that `%`. Typed accessors would decide it from the same parse.
- **Android PR 2.9b:** the per-app language and the generated locale config.

## Verification status
Built in Android PR 1.5a (2026-11-29). `./gradlew check` generates the strings and links the release's resources
with aapt2. `aapt2 dump resources` on the debug APK showed, as the catalogs have them: "Couldn't save. Please try
again." with its apostrophe, "Hero & family", the Greek «Φτιάχτηκε: %1$s · %2$s», the English plural "Done once" /
"Done %1$d times" and «%1$dος χρόνος»; the launcher label is `@string/app_name`, "DadSaga" in both languages. The
read-back through Android's own `Resources` waits for 2.2b (Deferred).

## Consequences
- **Android has every shared sentence it can say, under a name that outlives copy edits.** The 16 that name Apple's
  products need Android's own words as their screens come.
- **An iOS pull request that adds or rewords an English key** edits one line of `android/strings/names.json`, or
  `android-tests` fails with the line to add. A Greek edit, or one to an English value whose key stays, costs Android
  nothing.
- **An iOS pull request that removes a key, or rewords one so that it names an Apple product,** deletes its entry in
  `names.json`, and moves any Kotlin that used the name, to a sentence of `Android.xcstrings` or off the string, in
  the same pull request. ADR-0083 §6's pending list is for rule goldens and doesn't cover strings.
- **What the generator refuses:** a format the catalogs don't use today (a device variation, a substitution, `zero`,
  another specifier). The first string that needs one brings its conversion and its tests.
- **No privacy change:**
  - no stored field, permission, manifest component, library, Info.plist key or required-reason API;
  - the label becomes a resource reference.
