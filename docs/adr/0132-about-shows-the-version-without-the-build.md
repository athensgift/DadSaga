# ADR-0132: About shows the version without the build number

**Status:** Accepted (2026-12-13). The owner's decision for 1.0. Numbered 0128 on `release/ios/1.0.0`.
Changes ADR-0030 (the About table and "Real versions": what the Version row reads) and, for Android, ADR-0109, which
copies that row.

## Context
- Settings' About "Version" row reads `version (build)`, such as "1.0.0 (2)" (ADR-0030).
- The owner does not want the build number shown to the dad in Settings.

## Decision
The Version row shows the version alone, such as "1.0.0", on both apps.

The build stays where it helps to trace a problem: the body of the support mail and the manifest of a saga copy.

## Consequences
- Two builds of one version look the same in Settings. To tell them apart, read the support mail, TestFlight or Play
  Console.
- Android follows in its own change.
