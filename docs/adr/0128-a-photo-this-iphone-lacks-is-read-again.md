# ADR-0128: A photo this iPhone lacks is read again by its record, at launch and after each fetch of the family

**Status:** Accepted (2026-12-13, owner), drafted by the architect for the third sync gap of the 2026-11-25 audit, before
ADR-0065's PR 5. Nothing a dad sees changes: 1.0 wires sync to `NoCloudFamilySync` (ADR-0067). It changes ADR-0065:
- **§1, "A photo an entry names but this iPhone lacks … is fetched again from `photo-<id>` when it is asked for":** it
  is read again without being asked, at launch and after each fetch of the family's database. What is lacking is
  worked out each time from what is already kept; nothing new is stored (1, 2).
- **§8, "Seams":** besides the `SyncEngine` protocol over `CKSyncEngine`, `SyncCloud` reads records by name outside
  any engine, as it already reads `saga` (3).

The review of its PR, the same day, added three things: each name of a read is answered by itself (3), a read of
which nothing could be placed ends (4), and the zone a join left (6).

## Context
- `SyncCoordinator.apply(fetched:deleted:)` places each fetched photo under its id before the entry that lists it is
  applied (ADR-0065 §1). A placement that fails is logged and swallowed. `SyncLedger.fetched` then keeps the photo
  record's system fields, knows it for its entry (`KnownPhotoRecord`) and forgets any save that waited for it: a
  photo's record is final. The engine's change token moves past the batch, so no fetch brings the record again. The
  entry stays without its picture on this iPhone until a zone is rebuilt.
- What `Sync.store` says is true: the zone holds the photo. What is missing is the one path ADR-0065 §1 promised and
  no PR built: reading again a photo the iPhone lacks.
- A placement fails when the staged file is gone, the disk is full, or the bytes aren't a JPEG the app stores
  (`FilePhotoStore.PhotoError.notAnImage`). A server record handed back with `serverRecordChanged` comes with no asset
  at all, so `place` skips it.
- What Apple documents (checked 2026-12-13):
  - `CKAsset`: "When you fetch a record that contains an asset, CloudKit stores the asset's data in a staging area …
    The system regularly deletes files in the staging area to reclaim disk space. To avoid this behavior, move the
    data into your app's container as soon as you fetch it." `CKAsset.fileURL`: after a `serverRecordChanged`, "CloudKit
    doesn't download assets for the copy of the server's record", and `fileURL` is nil.
  - `CKSyncEngine` (iOS 17) has `database: CKDatabase`, `fetchChanges(_:)`, `sendChanges(_:)` and
    `cancelOperations()`. `CKSyncEngineFetchChangesScope` names zones only (`zoneIDs`, `excludedZoneIDs`): an engine
    can't be asked for one record, or for a record it has fetched already.
  - `CKDatabase.records(for:desiredKeys:)` (iOS 15): "Fetches the specified records". It "throws an error if the
    request fails, such as when the network is unavailable or the device doesn't have an active iCloud account;
    otherwise, the returned dictionary includes any individual record errors."
  - Nothing here needs more than iOS 26 (ADR-0002).

## Decision
1. **What this iPhone lacks is derived, never stored.** A photo is lacking when an entry in the saga store lists it,
   `Sync.store` knows the zone holds it (`KnownPhotoRecord`), its id is a UUID, and the moments folder has no file for
   it. Each of the three is already kept for its own reason, so a kill, a relaunch, an entry deleted, a photo taken
   off and put back, and a zone fetched whole again (an account that returned, iCloud turned on again: the known
   photos are forgotten, and the fetch brings every photo's record, and with it its file, again) all change the
   answer by themselves. A photo whose record hasn't come yet is not lacking: it is on its way in the same fetch.
   A move to another zone forgets the known photos for good: (6). No column is added to `SyncSchemaV1` or `SchemaV1`.
2. **When it is read again:** once `resume()` has given the engines what waits, at every launch; and after a fetch of
   the family's database ends (`didFetchChanges`), so a placement that failed in a fetch is read again at that fetch's
   end. Not while signed out, nor while the family waits (a family to follow, a zone to fetch whole). One read runs at
   a time; a trigger while one runs asks for one more after it.
3. **How it is read: `SyncCloud.records(_:in:of:)`,** the records of some names as a zone of a database holds them now,
   outside any engine, as `sagaRecord()` is. CloudKit's: `records(for:desiredKeys:)` on the private or the shared
   database (PR 5). Each name is answered by itself, in one of three ways (`RecordRead`): the record; the zone holds
   none (`unknownItem`); or no answer, for any other error of that one record, a zone the database doesn't show
   (`zoneNotFound`) included. Only a request that fails itself throws. Without the third answer a real read could
   only be mapped wrongly: an error that passes would read as "the zone doesn't hold it", or one bad record would
   fail its whole chunk, and every chunk after it, at every read. The read is off the coordinator's chain (nothing on
   the chain waits for the network), in chunks of 25 names; each chunk is placed in one turn on the chain, at once,
   because the staged files go. A photo is placed only if an entry still lists it and still has no file, through the
   same `place` the fetch uses (byte for byte, ADR-0042 §1), so an entry deleted during the read leaves no file.
4. **A read that can't help is not repeated in the same run.** A photo the zone no longer holds, or whose record came
   and whose file can't be placed, is not read again until the next launch: kept in memory only. A photo that got no
   answer, and every photo of a read that failed whole (no network, the account), stays lacking and is read at the
   next trigger. A chunk whose records came and of which none could be placed (a full disk) ends the read: the
   chunks after it would be downloaded for nothing, and are read at the next trigger.
5. **Nothing is said on screen.** An entry shows without its picture until the picture comes, as ADR-0065 §1 has it,
   and nothing nags about a missing photo (ADR-0042, ADR-0006). Nothing is sent, but for (6): a read changes no
   record, and a photo placed from the family's zone meets `Sync.store` already knowing it.
6. **After a join, a photo only the zone the parent left holds is read from that zone.** A join forgets what was
   known of the parent's own zone and sends the saga into the family's; a photo without its file can't be sent, and
   the zone left is kept until the family's is known to hold every photo an entry lists (`endMove`), which without
   this would be until another of the parent's iPhones sent the photo. While that zone stands (`oldFamilyZoneID`)
   and the family's has been fetched whole, a listed photo with no file that the family's zone isn't known to hold
   is read from the zone left, in the parent's private database, by the same read. Once placed it is sent to the
   family's zone as a launch sends a photo never sent, and the zone left goes when that is saved. An iPhone that
   only follows keeps no zone left: what it lacks comes with the family's zone. **Not covered:** a family rebuilt in
   this parent's own iCloud after the partner's sharing ended. The zone that held the photo can no longer be read
   from this iPhone and the new one never held it, so the entry stays without its picture unless another of the
   parent's iPhones has the file and sends it.

## Rejected
- **Not keeping the record's system fields, or not knowing the photo, so "the next fetch brings it":** the engine's
  change token has moved on and an unchanged record is never fetched again. At launch the entry's photo would read as
  one the zone lacks and queue an upload of a file this iPhone doesn't have (dropped when its batch is built), and an
  entry that stops listing it would never delete it from the zone.
- **A stored list of photos owed** (a `Sync.store` row per failed placement): a copy of what the saga store, the known
  photos and the folder already say, which every deletion, unlisting, rebuild and start over would have to keep in
  step. Gap 2 (#228) was closed the same way, by the cause, not a flag.
- **Fetching the zone again through the engine:** a fetch scope names zones, not records; starting the engine from no
  state downloads every photo of the family again.
- **Reading when a screen asks** (ADR-0065 §1 as written): the widget and a copy read the files directly and can't ask
  sync, Application would learn of sync for a picture, and a photo would load only once shown.
- **Trying the placement again inside the same apply:** the same staged file and the same cause, holding the chain.

## Risks
- **Swift 6:** the read is a `Task` the coordinator keeps (`[weak self]`), on the actor; only `RecordRead` (Sendable)
  crosses. Placing goes back on the chain, so it never runs beside an applied batch or a drain.
- **The staging area:** between the read and its chunk's turn on the chain the system may delete a staged file; the
  placement then fails and waits for the next launch (4). Chunks keep that window to one turn.
- **Cost:** a photo that can never be placed is downloaded once per launch, about 1 MB (ADR-0042 §1). With a full
  disk, one chunk (25 photos at most) per read, and each of its photos once per launch.
- **The zone a join left (6):** between the entry and the photo of one save by the partner, a fetch may end with the
  photo listed and not yet known; it is then asked of the zone left, which answers that it holds none, and it is not
  read again this run. Its own record still comes through the engine and is placed there; only a placement that
  fails then waits for the next launch. The window closes when the zone left goes.

## Consequences
- PR 5's `CloudSync` implements `SyncCloud.records(_:in:of:)`: `unknownItem` is "the zone holds none", any other
  error of one record is no answer, and only an error of the request throws. It checks on devices what a zone the
  database doesn't show answers, and the staged files.
- `FakeCloud` gains reads by name answered name by name, a record with no answer, staged files the system took
  back, and a read that fails whole.
- No schema, privacy manifest or privacy page changes: nothing new is stored and nothing new leaves the iPhone.
