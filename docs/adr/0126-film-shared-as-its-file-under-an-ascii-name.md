# ADR-0126: The film is shared as its own file, under an ASCII name

**Status:** Accepted (2026-12-12). The owner chose both fixes for iOS 1.0 build 3 after testing build 2 on an iPhone.
Changes ADR-0036 §6 (what the share sheet is handed) and ADR-0037 §4 (the shared item and the file's name). Android's
film takes the same name rule in its own change, which also changes ADR-0122 §3 and §8 and ADR-0123 §5 and §6
on its own branch.

## Context
- On a real iPhone (2026-12-12), a made film shared to Messages fails ("Unable to download Item") and Viber receives a
  black film of 00:00; Save Video, AirDrop and Mail work, and AirDrop's copy plays. ADR-0037 §4 shares a `Transferable`
  whose `FileRepresentation(exportedContentType: .mpeg4Movie)` returns `SentTransferredFile(url)`. Its
  `allowAccessingOriginalFile` defaults to `false`: "the receiver can only gain access to a copy of the file"
  (Core Transferable documentation), and receivers that read lazily get a copy they can't read. Developers report the
  same with a movie `Transferable` (a zero-length film in WhatsApp, Apple Developer Forums thread 776000), and the same
  file working when handed over as a URL.
- The file is named "<child's name> – DadSaga.mp4" (ADR-0037 §4). Gmail sends a non-ASCII attachment name encoded
  (RFC 2047), and iPhone Mail can't open "Νίκος – DadSaga.mp4" when it comes back. The name also holds an en dash and
  spaces.
- Android's film (ADR-0122, ADR-0123) is named the same way, and Android uses that one ASCII name everywhere: the
  file, the chooser's title and ClipData label, and the gallery's MediaStore DISPLAY_NAME (a film shared later from the
  gallery carries it as its attachment name). Only iOS shows a Greek title, in the share sheet's preview. A film should
  arrive under the same name from either app.

## Decision
1. **Shared as its file.** The sheet shares `made.url` itself: `ShareLink(item:preview:label:)`, where `URL` is
   `Transferable`, with `SharePreview(title, image: Image(systemName: "film"))`. The share sheet offers by the file's
   extension, `.mp4`: Save Video, Messages, AirDrop, Mail and Save to Files. `SagaFilmFile` is deleted.
2. **Its lifetime is ADR-0036 §6's.** Receivers now read the app's own file. It lives as long as the film sheet: it is
   deleted on the sheet's `onDismiss`, before the next film, and at launch. The share sheet sits over the film sheet, so
   nothing deletes the film while it is shared. Whether a receiver has read it before the film sheet is closed is
   checked on the device.
3. **The file is `DadSaga-<name>.mp4`, or `DadSaga.mp4` when nothing of the name is left.** `<name>` comes from the
   child's name:
   1. NFD, then every mark (Unicode general category M) dropped.
   2. Greek letter by letter, with no digraphs: α a, β v, γ g, δ d, ε e, ζ z, η i, θ th, ι i, κ k, λ l, μ m, ν n,
      ξ x, ο o, π p, ρ r, σ and ς s, τ t, υ y, φ f, χ ch, ψ ps, ω o. A capital gives the same letters with the first
      one capital (Θ Th, Χ Ch, Ψ Ps). Only Α to ω (U+0391 to U+03C9) are looked up; any other Greek sign, such as ϴ,
      counts as "anything else" in step 3.
   3. ASCII letters and digits are kept. Every run of anything else between two kept characters becomes one "-"; none
      is left at the start or the end.
   4. At most 40 characters: cut, then a trailing "-" dropped. A cut inside "th", "ch" or "ps" keeps its first letter
      ("a" and 30 Θ end in `…ThT`).

   | Child's name | File |
   | --- | --- |
   | Νίκος | `DadSaga-Nikos.mp4` |
   | Άννα Μαρία | `DadSaga-Anna-Maria.mp4` |
   | Θοδωρής | `DadSaga-Thodoris.mp4` |
   | Χλόη 👶 | `DadSaga-Chloi.mp4` |
   | Zoë, José | `DadSaga-Zoe.mp4`, `DadSaga-Jose.mp4` |
   | Άννα/Μαρία: η μικρή | `DadSaga-Anna-Maria-i-mikri.mp4` |
   | 👶, ϴ, an empty name | `DadSaga.mp4` |

   Both apps follow this rule, and each tests it by value with these examples. There is no contract golden for it yet.
4. **The title stays the child's.** The share sheet's preview shows "<child's name> – DadSaga" ("Νίκος – DadSaga"). It
   is not a path, so nothing in it is replaced or cut. The film's script carries both: `title` for the preview and
   `fileName` for the file, extension included. The 160-byte budget and the replacing of "/" and ":" go: the name rule
   covers both, and the longest file name, 52 ASCII characters, fits any file system and any mail header unencoded.
5. **Files:** `tmp/SagaFilms/<uuid>/DadSaga-<name>.mp4`; the folder's rules are ADR-0037 §4's.

## Rejected
- **`SentTransferredFile(url, allowAccessingOriginalFile: true)`:** keeps the `Transferable` and reaches the original,
  but on the route the reports show failing for movies. A file URL needs no type of ours.
- **ICU's `Any-Latin` with `Latin-ASCII`, or `.toLatin` and `.stripDiacritics`:** they turn η into e, and Android's ICU
  differs by version. One table both apps hold gives the same name everywhere.
- **Keeping the Greek name:** its encoding in a mail is the sending app's, not ours, and iPhone Mail fails on Gmail's.
- **`UIActivityViewController` in a representable:** more code for the same file URL. It is the fallback if the
  device check finds a target missing.

## Consequences
- Letters outside ASCII and Greek that NFD doesn't take apart are lost from the file name: "Łukasz" gives
  `DadSaga-ukasz.mp4`, a Cyrillic name `DadSaga.mp4`, and an all-capital Greek name "ThODORIS". The preview's title
  keeps the name whole. The file name only has to arrive.
- Before build 3, on a real iPhone: Messages, Viber, WhatsApp, Mail to a Gmail address and opened back in iPhone Mail,
  AirDrop, Save Video and Save to Files; in Messages and Viber also with the film sheet closed at once after sending.
- The saga copy (`SagaCopyFile`, ADR-0050) is still shared as the system's copy. It goes to Files, AirDrop and Mail,
  which read at once; it is checked in Messages and Viber on the same device before it is changed.
- No new API, framework or stored field: the privacy manifests and pages don't change.
