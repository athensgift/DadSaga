---
paths:
  - "Packages/DadSagaKit/Sources/Domain/**"
  - "Packages/DadSagaKit/Sources/Data/**"
---
- Domain imports only Foundation, and its entities are not `Codable`. Stored and wire formats are DTOs in Data.
- From the first App Store release (`docs/RELEASE.md`): a released schema is never edited. A change to a stored property
  is a new `SchemaVn` with a migration stage and a test that opens a store from the previous version, read-write (app)
  and read-only (widget) (ADR-0026). The store fixtures in `Tests/DataTests/Fixtures` are never regenerated.
  `SchemaV2` and format 2 of the copy change in place until a 1.1 build is on TestFlight, and never after.
- From the first store release of either app: `ShippedContentIDs.json` only grows. A new id adds a line in the same PR,
  and no line is ever removed (ADR-0048).
