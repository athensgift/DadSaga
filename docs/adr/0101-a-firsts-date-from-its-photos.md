# ADR-0101: A first's date from its photos, until the dad sets it himself

**Status:** Accepted (2026-12-03; proposed 2026-12-03). The owner asked for it and agreed its behaviour (the date from the image's own
metadata, no photo-library permission, a date set by hand wins, no date or a future one changes nothing); the
architect decided the open points (§1–§5). Changes ADR-0042 §3 (a photo picked from the library is read for when it
was taken) and §5 (step 2's date can come from its photos).

## Context
- A first's date is asked in step 1, today by default, and stays editable in step 2 with its photos and note (ADR-0042
  §5). A dad catching up on a first, or leaving the date at today, has its day in his photos and must find it by hand.
- The only form with a date and photos is a first's page (`MomentDetailsStep`, from home and from the timeline). The
  quest and boss sheets and the timeline's note sheet have photos and no date: a quest or boss is dated when recorded,
  and its note and photos are edited without it (ADR-0022 §4). Step 1 has a date and no photos.
- An image carries when it was taken: EXIF `DateTimeOriginal`, or TIFF `DateTime`, a wall-clock time with no zone
  (`2026:03:14 18:05:12`); EXIF `OffsetTimeOriginal` (iOS 13+) may add the offset from UTC. ImageIO reads them from the
  picked bytes (`CGImageSourceCopyPropertiesAtIndex`, iOS 4+); Apple: retrieving metadata "doesn't require special
  permission". The field already loads those bytes (`loadTransferable(type: Data.self)`, `preferredItemEncoding:
  .compatible`, ADR-0042 §3).
- Apple also warns that a transcoded item "may not include all properties because of the transcoding process";
  `.compatible` turns HEIC into JPEG. Whether `DateTimeOriginal` survives it is not documented.
- Stored photos keep no metadata: `FilePhotoStore` writes a new JPEG from the decoded image (ADR-0016). The camera's
  JPEG is made from a `UIImage` and has none either. Only photos picked in the open form can be read.
- An entry's date is an instant shown in the device's zone; ages and worlds count by the day there (ADR-0048 §2). The
  date row's range is the first's own: from its earliest day (or the moment's own day, if earlier) to now, the range
  `UpdateMomentUseCase` checks again on Save (ADR-0078 §3).

## Decision
1. **Which photos may date a first:** those picked from the library into a first's page that opened with no photo,
   until the dad sets the date himself in that sheet, in step 2 or already in step 1 (its date row; the app moving the
   date to a first's earliest day is not his). So a new first's photos date it unless he chose its day in step 1, and
   an edited first's do while it has no photo yet. A first that already has photos keeps its date: their times are
   unknown (§Context), and a photo added to an album later is not when the moment happened. The camera never dates: a
   shot taken now says when the photo was taken, not when the first was.
2. **Which time:** the earliest taken time, among those photos, that the date row's range holds. The earliest is when
   the moment began, and it doesn't move when the dad changes the cover. A photo outside the range is passed over, so
   one wrong clock can't block the others. The date is derived, not written: removing that photo gives the next
   earliest, or the date the page opened with. Once the dad sets the date the photos never change it, and it stays
   editable throughout.
3. **Out of range, nothing changes; never clamped.** A photo taken after now, or before the first's earliest day, is
   not of this moment (an old photo, a camera whose clock was never set). Clamping would date the first on its earliest
   day, the birth day for most: a claim nobody made. A date from a photo is inside the range Save checks, so it is never
   refused.
4. **The wall clock in the device's zone; the offset is ignored.** `DateTimeOriginal`, else TIFF `DateTime`, parsed on
   the Gregorian calendar, is that time on that day in the device's current zone. The app counts days (ADR-0048): the
   photo's own day is the day where it was taken, the one the dad remembers. Through `OffsetTimeOriginal`, a photo
   taken late in the evening abroad would land on another day at home. A day that doesn't exist (`2026:02:30`), a blank
   or zero value (`0000:00:00 00:00:00`) or none: no time, nothing changes. A time a clock change skipped is kept only
   if `Calendar.date(from:)` resolves it on the same day.
5. **Said, not silent.** While the date comes from a photo, the date row says so under it: "Date from your photo" /
   «Ημερομηνία από τη φωτογραφία σου», read by VoiceOver as its own line before the date, and announced with the day
   ("Date from your photo: 29 November 2026") each time the photos set a new day. It is an unsaved change like any
   other (ADR-0050). Nothing asks for a photo or remarks on a date (ADR-0006).
6. **Save waits for the reading.** Picked photos are read while they load, before they join the field, so Save stays
   disabled (`PhotoDrafts.isLoading`) until the date is known, and a cancelled load reads nothing into the form.
7. **Where the code goes.** One reader and one rule, for any later form with a date:

   | Layer | Adds | Changes |
   |---|---|---|
   | Application | `PhotoTakenTimeReader` (port: `takenTime(of: Data) async -> DateComponents?`, the wall clock as written); `GetPhotoTakenDateUseCase` and `Default…` (§4, its zone injected) | |
   | Data | `ImageIOPhotoTakenTimeReader` (`@concurrent`; properties only, never decoded; EXIF, then TIFF) | |
   | Presentation | `EntryDateDraft` (§1–§3: the opened date, the row's range, whether photos may date it, the dad's own date); `PhotoTakenDateReader` closure | `PhotoDraft.takenAt`; `JournalPhotosField` reads it when given a reader, library only; `DateRow` caption; `MomentDetails.photosMayDate`; `MomentChoiceStep` reports a date set by hand; `MomentDetailsStep` holds an `EntryDateDraft`; `HomeViewModel` and `TimelineViewModel` gain `photoTakenDate(of:)` |
   | App | `ImageIOPhotoTakenTimeReader` | `AppContainer` wires the use case into home's moments and the timeline |

8. **Privacy:** read on the iPhone; nothing new stored or sent (the date becomes the first's date, a field it has).
   Reading image metadata is no required-reason API (Apple's categories: file timestamp, system boot time, disk space,
   active keyboards, user defaults), and no permission, Info.plist key or framework is added: neither privacy manifest
   changes. Both privacy pages gain one sentence under "Camera and photos" (ADR-0051): the app reads from each photo
   picked for a moment the date it was taken, to suggest the moment's date, and uses nothing else in it, such as where
   it was taken.

## Verification status
Before merging, on an iPhone: a HEIC photo from its camera, picked through the field, keeps its `DateTimeOriginal` after
`.compatible`, and the transcode doesn't write its own time into TIFF `DateTime` (§4's fallback would read it; today
such a time is after the range's "now" and passed over, by luck rather than design). If it doesn't, stop: the encoding
is ADR-0042 §3's decision, not this one's. Also a photo taken in another zone, a screenshot, and a photo saved from a
messaging app (no metadata: nothing changes). In the simulator its sample photos are dated years before any fixture
child (§3); one JPEG with a `DateTimeOriginal` inside the range, added with `xcrun simctl addmedia`, shows §2 and §5.

## Consequences
- A first caught up late takes its day from its photos, with nothing to type and nothing asked.
- An edited first with no photo, dated by hand long ago, moves to its photos' day; the caption says so and he can set
  it back before saving.
- A first's time of day becomes its photo's, so firsts recorded on one day are ordered by when their photos were taken.
- "A date set by hand wins" holds within one sheet: nothing stores that he set it. A first dated by hand in step 1,
  closed with "Not now" and opened later with no photo, takes its photos' day; the caption says so.
- A first that can be dated before the birth has no lower bound (`.distantPast`), so §3 doesn't catch a camera whose
  clock was never set (2000:01:01) there; the caption says where the date came from, and he can change it.
- TIFF `DateTime` is when software last wrote the file: an exported or scanned photo with no `DateTimeOriginal` gives
  that day. Kept as the fallback (§4): such a day is rarely inside a first's range, and it is said, never silent.
- No stored field, schema, copy format or sync record changes; no Domain rule, so no contract golden. Android's first's
  page (2.6d) follows this ADR; its reader is decided there.
- Two new UI strings, with their Android names (ADR-0085).
