# The contract

What keeps the Android app in step with the Swift core ([ADR-0083](../docs/adr/0083-one-repository-two-apps.md) §6,
[ADR-0084](../docs/adr/0084-android-native-client.md) §3). The Swift core is the reference: its tests write these
files, and Android's Kotlin tests replay them. Apart from the hand-made inputs below, it flows one way, from Swift to
Kotlin.

## What is here
| Path | What | Made by |
|---|---|---|
| `catalog/` | A small frozen fixture catalog, in the format of the bundled content (`Packages/DadSagaKit/Sources/Data/Resources`). The rules are recorded on it, so a card edit never records them again. Its text is invented and is not advice | hand |
| `content/invalid/<code>.<variant>/` | Content each validator must refuse: the resource files with one defect, laid over `catalog/`, and `expected.json`, the error | hand |
| `content/catalog.json` | `catalog/` as the Swift core reads it, with every default filled in | `ContractCatalogTests` |

## Nothing here is edited by hand, except the hand-made inputs
- **Hand-made inputs:** `catalog/` and `content/invalid/`, and this README. No test writes them.
- **Every other file is recorded** by a Swift test. Change the Swift, then record; never the file.

## Recording
From `Packages/DadSagaKit`:

```bash
DADSAGA_RECORD_CONTRACT=1 swift test --build-system swiftbuild --filter Contract
```

- A recorded file is written only when its bytes differ, so a second run leaves `git status` clean.
- Without the variable, the same tests compare bytes, on a Mac and in `package-tests` alike. A stale file fails with
  the first line that differs.
- With `CI` set, recording fails: CI only checks.
- **One writing test per file.** Exactly one `@Test` calls `Contract.check` for a given path. Suites run in parallel,
  and `.serialized` orders only the tests of one suite.
- The suites that record are named `Contract…`, and the Kotlin suites that replay them keep their names.

## Format
- JSON in UTF-8: keys sorted, two-space indentation, `/` not escaped, one trailing newline.
- Arrays keep the order the rule gives. A set is sorted before it is written.
- Only strings, whole numbers and booleans. A missing value is a missing key, never `null`.
- Ids of children and entries are uppercase UUID strings, as Swift writes them. Days are `yyyy-MM-dd`.

## The fixture catalog
`catalog/` has the nine files of the bundled content, under the same names. `ContractCatalogTests` holds the checklist
of what it must keep having (worlds in a row, every audience, former ids, a retired card, and so on): an edit that
drops one fails there. Adding to it records `content/catalog.json` again, and later every rule golden that reads it.

## Invalid content
- Each folder under `content/invalid/` is one case, named `<code>.<variant>`. It holds whole resource files, each a
  copy of the one in `catalog/` with **one defect**, so the error can't depend on the order of the checks.
- `expected.json` is written by hand: `"code"` is the name of the Swift `ContentDataError` case, then that case's
  labels, as strings. `duplicateID` has `"id"`. A file that can't be decoded at all is `{"code": "undecodable"}`.
- The case names are listed in `ContractInvalidContentTests`. A folder that isn't listed, or a listed one that is
  missing, fails there.
- `missingResource` (packaging) and `unknownLicence` (the film music) have no case.

## Replaying from Kotlin, and the pending list
- Kotlin loads `catalog/` with its own mappers and compares with `content/catalog.json`, and its validator must
  refuse each invalid case with the expected error. That replay arrives with Android's port of the content.
- **A recorded file with no replay yet is not "pending".** `android/contract-pending.json` is for a replay that
  fails after a rule change whose Kotlin port is deferred (ADR-0083 §6): the pull request lists each such file there,
  and the list blocks only Android's releases.
- A pull request that changes a rule records again, and ports the Kotlin or lists the file.
