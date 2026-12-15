# ADR-0130: A film sheet deletes only its own film

**Status:** Accepted (2026-12-15, owner), written with the fix the owner approved on 2026-12-14. It changes **ADR-0037** §4 "Files"
and, with it, the second sentence of **ADR-0036** §6, on iOS only: ADR-0122 and ADR-0123 keep Android as it is.
ADR-0135 brings it to Android.

## Context
ADR-0037 §4 deleted the whole `tmp/SagaFilms` folder before each film, when the sheet is dismissed and at launch. One
renderer serves the whole app, and a sheet asked for while the last one slides away is already up when the last one's
`close()` runs. That close deleted the new sheet's film too, under its writer: `render` still returned a URL, and the
sheet would have shown a player and a share button over no file (found by the read of 2026-12-14, reproduced in
`SagaFilmRendererTests`). A person can hardly be that fast today; a sheet that starts its film by itself would be.

## Decision
1. `render` writes each film in a folder of its own, as before, and touches no other. A failure or a cancel deletes that
   folder only.
2. Whoever asked for a film deletes it: `SagaFilmRendering.discard(_:)` deletes one film with its folder. The view model
   calls it for the film it holds when the dad makes another and when the sheet closes, also for a film finished just
   as the sheet closed.
3. Deleting every film is for launch only. `discardLeftoverFilms()` is on `SagaFilmRenderer`, not on the protocol, so no
   view model can call it.

## Consequences
- Two sheets may each have a film on disk for the moment one replaces the other.
- A film whose sheet never closed (a crash, a kill) stays until the next launch, no longer until the next film.
- Films are still never kept (ADR-0036 §6), and what the privacy pages say stays true.
- Android's `discardFilms()` has the same shape; changing it is a change of its own.

## Alternatives considered
- **Have the new sheet wait for the earlier one's close:** the dad waits for a clean-up, and the next caller of
  `discardFilms()` brings the fault back.
