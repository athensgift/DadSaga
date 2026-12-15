# ADR-0135: An Android film sheet deletes only its own film

**Status:** Accepted (2026-12-16), written with the fix the owner asked for on 2026-12-15. It brings **ADR-0130** to Android
and changes **ADR-0122** §3 (the folder emptied before each film) and **ADR-0123** §7 (when films are discarded).

## Context
`discardFilms()` deleted the whole `cacheDir/SagaFilms` folder before each film, on "Make another", when a sheet closed
and at launch, with one renderer for the whole app: iOS's fault of ADR-0130. On Android a person can meet it. A closed
sheet waits for a save to the gallery to end before it deletes (ADR-0123 §6), and the next sheet can be opened
meanwhile. A film made there was deleted as the first sheet's save ended, under its player or under the app it was
being shared with (reproduced in `SagaFilmSheetHostTests`).

## Decision
1. ADR-0130 §1–§3 hold on Android, by the same names: `render` touches no other film, `SagaFilmRendering.discard(film)`
   deletes one film with its folder, and `discardLeftoverFilms()`, on `SagaFilmRenderer` alone, is for launch.
2. The view model holds its film from the moment the renderer returns it, shown or not. A film finished too late for its
   cancel therefore goes with the next one the sheet makes, or as the sheet closes.

## Consequences
- The film of a sheet whose process was killed stays until the next launch, no longer until the next film.
- A film is still deleted when its sheet closes: what the privacy pages and `docs/play/data-safety.md` say stays true.
- `AppContainer` holds the renderer by its class, not its interface, for the launch's clean-up.

## Alternatives considered
- **Have the next sheet wait for the earlier one's close:** the dad would wait for a save he has already left.
