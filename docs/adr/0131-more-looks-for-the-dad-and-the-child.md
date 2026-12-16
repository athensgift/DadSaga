# ADR-0131: More looks for the dad, and looks for the child

**Status:** Accepted (2026-12-15, owner). Drafted by the architect for 1.1, on both apps. The owner decided the list of the
dad's and the child's options, that Smart Dad and Cool Dad can take their glasses off, that the child's hair, hair
colour, hair accessory and glasses are free of gender, and one schema migration per platform. His answers on
names, the turban and the widget are under "Decided by the owner".

It changes:
- **ADR-0013:** gender decides a child's hair until the dad chooses hair, and the bow, clips or band until he chooses an
  accessory (§2).
- **ADR-0044 §1, §3, §4:** more options; an option's id is no longer always the stored value; the dad's choice of
  glasses wins over the hero's; brows and beard don't always take the hair's one colour (§1, §3, §7).
- **ADR-0057 §3, §4** and **ADR-0090 §3, §8:** format 2 of each copy, written only when format 1 can't name the saga (§5).
- **ADR-0065 §1:** the `Child` record gains `hair`, `hairColor`, `accessory` and `glasses` (§6).
- **ADR-0088 §5:** the Room schema's version 2 (§4).
- **ADR-0093 §3, §4, ADR-0094 §1, §3, §5:** a hair colour in a description is one of seven tones; more figures in
  the goldens and the reference set, two more tones in the palette; a child's description also takes the look (§7).
- **ADR-0108 §5, §8:** the glasses menu depends on the hero; a child's card on "My family" has a look (§8).

## Context
- **What 1.0 stores and draws.** The dad's hair, hair colour, beard and glasses are strings on his row; an unknown one
  reads as the standard look. A child has a gender and a skin tone. `HeroArt` draws a child's hair from the stage and the
  gender, in the skin tone's natural colour, and an accessory on girls: a bow on a baby, two gold clips on a
  preschooler, an orange band on a kid, nothing on a toddler. Gender is used for nothing else: no card or text reads it.
- **Two stored values already hide a choice.** Glasses `none` is also the default, so every Smart Dad of 1.0 has `none`
  and wears his round pair. And a Cool Dad may hold `round`, which 1.0 covers with his shades. Reading either as "what
  the dad wants to see" would change a hero nobody touched.
- **Frozen by 1.0:** `SchemaV1`, Room's version 1, format 1 of both copies, every content id.
- **1.0 and a newer copy** (read in the code on both apps): a `formatVersion` above its own is refused calmly as "made by
  a newer version of DadSaga", after the manifest alone. A format 1 copy with a look it can't name is "damaged".
- **Both apps read one `appearance.json` in place,** and each refuses a file that doesn't list exactly its Domain's
  options. So a new option can't reach the file while one of the apps doesn't know it: `android-tests` would fail on
  iOS's pull request, and `contract-pending.json` covers goldens, not the bundled content (§9).

## Decision

### 1. The dad's options, and glasses that can come off

| Part | 1.0 | New (stored value) |
|---|---|---|
| Hair | short, curly, long, shaved | `thinning`, `afro`, `braids`, `bun`, `ponytail`, `sidePart`, `turban` |
| Hair colour | black, brown, blond, red, grey | `darkBlond`, `saltAndPepper`, `white` |
| Beard | none, short, full | `moustache`, `goatee`, `stubble`, `long` |
| Glasses | see below | see below |

Bald is 1.0's `shaved`; `thinning` is short hair at the sides and a bare top. The standard colour of each skin tone doesn't
change, and a new colour, being chosen, stays when the skin tone changes. The beard has no colour of its own to choose:
it and the brows follow the hair colour, as §7 says.

**Glasses stay one field, with no new column.** New stored values say what the old ones can't:

| `DadAppearance.Glasses` | Stored | Drawn | Menu option (content id) |
|---|---|---|---|
| `heros` | `none` (1.0's default) | what the hero wears: Smart Dad's round pair, Cool Dad's shades, nothing on the others | `hero` |
| `roundUnderHeros` | `round` (1.0's Round) | round, but Cool Dad's shades stay over them, as 1.0 drew it | none: read, never written again |
| `off` | `off` | none, on every hero | `none` |
| `round` | `roundFrames` | round, in place of the hero's own | `round` |
| `square` | `square` | square, in place of the hero's own | `square` |

- So nothing is rewritten: a 1.0 saga reads back the same values and draws the same hero, also after he switches hero.
- The standard look keeps `heros`. `HeroArt` decides what is worn from the style and the choice, in the one function that
  does it today (`wornGlasses`). A Cool Dad without shades keeps his cap.
- `optionID(for:)` and `choosing(_:for:)` map glasses with an explicit `switch`; the other parts keep id = raw value.
- No glasses case is named `none` any more: in Swift, `HeroEdit.glasses = .none` is the optional's nil, "unchanged".

### 2. The child's look
- **Domain:** `ChildLook(hair: Hair?, hairColor: HairColor?, accessory: Accessory?, glasses: Glasses?)` on `Child.look`,
  every part optional. **nil is "not chosen"**, and draws for that part what 1.0 draws, at every stage (one fix: §7).

  | Part | Options (stored value) | nil |
  |---|---|---|
  | Hair | `little` (little or none), `short`, `curly`, `afro`, `long`, `ponytail`, `pigtails` (two), `braids` | by age and gender |
  | Hair colour | `black`, `brown`, `darkBlond`, `blond`, `red` | the skin tone's |
  | Hair accessory | `none`, `bow`, `clip`, `headband` | today's, by age and gender |
  | Glasses | `round`, `square` | none |

- **Each part stands alone.** Choosing hair changes the hair and leaves a girl's bow, clips or band where they are;
  choosing an accessory, or none, changes it on today's hair too. No style brings a tie of its own. So gender decides
  the hair only while hair isn't chosen, and the accessory only while that isn't.
- **`none` and nil are different accessories:** `none` is the dad's choice, nil is today's. In Swift the case is
  `Accessory.off`, stored as `none`, so `.none` can't be read as the optional's nil. Glasses need no stored `none`: 1.0
  draws none on every child, so nil says it.
- **Every option is offered to every child.** Only hair depends on age: a baby is offered `little`, `short` and `curly`;
  from the toddler stage, all. A stored style a baby can't wear (the birth day was changed) is drawn as `short` and
  stays stored and shown in the menu. A chosen look stays as the child grows until the dad changes it. Nothing suggests
  changing it, and nothing speaks of hair that "should" have grown (ADR-0006). A child not born yet has no look to choose.
- `ChildField` gains `hair`, `hairColor`, `accessory`, `glasses`, so `FamilyEdit` carries only what changed.

### 3. Names are content
- `appearance.json` stays one file. Its parts gain `childHair`, `childHairColor`, `childAccessory` and `childGlasses`;
  `DadAppearanceOption` becomes `LookOption(part: LookPart, id, title)`, `LookPart` being `dad(DadAppearance.Part)` or
  `child(ChildLook.Part)`, and `ContentCatalog.appearanceOptions` becomes `lookOptions`. The validator's rule is the same
  for every part: each Domain option exactly once. `childGlasses` lists `none` too, which is nil; `childAccessory`'s
  `none` is the stored one.
- The shipped ids `none` and `round` stay. 1.0 never stored a menu id apart from the raw value, so giving `none` the
  value `off` touches no saga.
- "Not chosen" is the app's word, not content: the catalog's existing "Automatic" / «Αυτόματα».
- Words (reviewed by `content`), neuter plural with «μαλλιά», «γένια», «γυαλιά» where they are adjectives:

  | | el | en |
  |---|---|---|
  | `thinning` | Αραιά | Thinning |
  | `afro` | Άφρο | Afro |
  | `braids` | Πλεξούδες | Braids |
  | `bun` | Κότσος | Bun |
  | `ponytail` (dad and child) | Κοτσίδα | Ponytail |
  | `sidePart` | Με χωρίστρα στο πλάι | Side parting |
  | `turban` | Τουρμπάνι | Turban |
  | `darkBlond` (dad and child), `saltAndPepper`, `white` | Σκούρα ξανθά · Αλατοπίπερο · Λευκά | Dark blond · Salt and pepper · White |
  | `moustache`, `goatee`, `stubble`, `long` | Μουστάκι · Μουσάκι · Αξύριστα · Μακριά | Moustache · Goatee · Stubble · Long |
  | glasses `hero`, `square` | Του ήρωα · Τετράγωνα | The hero's own · Square |
  | child `little` | Λίγα ή καθόλου | Little or none |
  | child `pigtails`, `braids` | Κοτσιδάκια · Πλεξούδες | Pigtails · Braids |
  | child accessory `none`, `bow`, `clip`, `headband` | Κανένα · Φιόγκος · Κλιπ · Στέκα | None · Bow · Clip · Headband |

  Two Greek names changed before 1.1 shipped (owner, 2026-12-16): `ponytail` is «Αλογοουρά», for dad and child, and
  `sidePart` is «Χωρίστρα στο πλάι».

  Never "dreadlocks", "balding" or a joke: a name says what is seen. No name is tied to a faith, a people or a gender.

### 4. One new schema version per platform
- **iOS, `SchemaV2` (2.0.0):** version 1 with four optional `String`s on `ChildRecord`: `hair`, `hairColor`,
  `accessory`, `glasses`. Its other three models are version 1's types. `DadSagaMigrationPlan` gains `SchemaV2` and
  `.lightweight(fromVersion: SchemaV1.self, toVersion: SchemaV2.self)`; `CurrentSchema` is `SchemaV2`. `SchemaV1` isn't
  touched. No column changes on the dad's row: his new options are new values in the ones he has.
- **The widget, between the update and the first time the app opens:** it opens the store read-only and without the plan
  (ADR-0026 §2), so a version 1 store fails to open, untouched, and the widget says "Open DadSaga to start the
  adventure." Once the app has migrated, it reads as before. Accepted: a widget that migrates could meet the app doing
  the same, and reading version 1 as well would mean a second set of repositories for hours of one day.
- **Android, Room version 2:** four nullable `TEXT` columns on `child` (`hair`, `hair_color`, `accessory`, `glasses`),
  with `AutoMigration(from = 1, to = 2)`, which Room generates from the two committed schemas; adding a column needs no spec.
  `2.json` is committed beside `1.json`. The Glance widget runs in the app's process through the same `StoreConnection`,
  so whichever opens first migrates. Still no destructive fallback.
- An unknown value reads as nil for a child, as it reads as standard for the dad, and stays in the store.

### 5. The copy: format 2, written only when it is needed
- **Format 2** on each platform is format 1 with optional `hair`, `hairColor`, `accessory` and `glasses` on a child, and
  names for the new values, the dad's included. It has its own types and name tables (`SagaCopySagaV2`, `SagaCopyNamesV2`; on Android `SagaCopyV2Json`,
  `SagaCopyNamesV2`). Format 1's reader stays as it is, forever.
- **The app writes the lowest format that can name the whole saga.** A saga with no new choice, the dad's or a child's,
  is written as format 1, which 1.0 reads; any new choice makes it format 2. `SagaCopyNamesV1`'s writing side returns nil
  for a value format 1 has no name for, and that decides the format: no list of "new" values is kept by hand.
- **1.0 given a format 2 copy** says it was made by a newer version and to update the app, and touches nothing. That is why
  the format rises: a new name inside format 1 would be called damaged. 1.1 reads both. A format 1 copy brings children
  with nothing chosen and the dad's glasses with 1.0's meaning.
- The coverage tests (every stored property, every case has a name) move to format 2. Copies still don't cross platforms.

### 6. Sync (built, not wired in 1.x)
- `SyncField.Child` gains the four as optional strings, absent meaning nil. The dad's fields don't change: only their
  values do. No released app syncs, so no record exists without them.
- An iPhone that meets a value it doesn't know keeps the string, draws the standard or nil, and never writes it back
  unless the dad changes that field (ADR-0065 §1). `namesEveryValue` covers the child's four, so the export page says
  so too.

### 7. Drawing: every hair under every hat
Each hair style has a free form and a form under a hat; no form rises above the hat's lower edge, and nothing reaches the
eyes or the crest's letter.

| Hair | Free (Super, Smart) and with Strong Dad's band | Under Cool's cap, Chef's toque, Fixer's hard hat |
|---|---|---|
| `thinning` | short hair at the sides, a bare top | the sides |
| `afro` | a round mass, the band across it | volume at both sides below the edge |
| `braids` | a cap of braids falling to the jaw | the same, from the edge down |
| `bun` | pulled back, the bun on top | the bun at the nape, seen at one side |
| `ponytail` | pulled back, the tail falling at one side | the tail from the nape, at one side |
| `sidePart` | a dome with an off-centre line | as `short` |
| `turban` | the turban | **the turban, in place of the hat or band** |

- **The turban is never covered and covers no one's hero:** the cap, toque, hard hat or band isn't drawn over it, and the
  hero keeps his clothes, tools and tint. Cool Dad's shades stay. It is drawn in the hero's own tint, so no colour token
  is added. The hair colour then shows on the brows and the beard.
- Super Dad's quiff stays for short, curly and long alone. The afro, the bun and the ponytail stop short of Smart
  Dad's bulb; over the turban, which is round and higher than other hair, it rises.
- **Beards:** `moustache` alone; `goatee` with it; `stubble` dots over a faint shadow along the jaw, with skin
  between them, so it isn't read as a short beard; `long` tapers
  to above the crest's letter. A beard that leaves the lip bare gives the smile its outline, as `none` does.
- **The hair colour, the brows and the beard.** Every colour but two is one tone for all three, as today. The other two:

  | Colour | Hair and quiff | Brows | Beard, moustache and goatee |
  |---|---|---|---|
  | `saltAndPepper` | black on top with grey strands, grey at the temples | black | grey with dark strands |
  | `white` | white, with a thin grey edge around it, behind the head, so no line crosses the face | grey | white, with a grey edge |

  - White brows would vanish on the lighter skin tones, and a white smile in a white beard: the brows are grey, and the
    smile gets the outline it has on bare skin.
  - Where hair is only a shadow, on a shaved head or as `stubble`, both colours draw it in grey.
  - Salt and pepper is a mix of two tones the palette has. So `HeroArt` splits the choice (`HeroFeatures.HairColor`) from
    the paint (`HairTone`: black, brown, dark blond, blond, red, grey, white); a description names tones, under today's names.
- **Glasses:** `square` in the same place and ink as the round pair, for dad and child.
- **The child's accessory:** not chosen, today's: the bow, the two clips or the band in today's place, on whatever hair is
  worn. Chosen, one form for every age and gender: the bow in today's place, one gold clip at the side, a band across
  the hair from ear to ear. Each sits on every style, on `little` too, and beside the party hat, which sits on every
  style as on today's. Pigtails on a toddler are today's buns.
- **A fix to 1.0's dads** (owner, 2026-12-15): between short hair and the curve of the head the background
  showed through at the temples. A patch of the hair's colour behind the face (`hair.under`) closes it; every style that
  had the gap has the patch. The dad's look is the one he chose, drawn whole.
- **And one to 1.0's girls** (owner, 2026-12-15): from the preschooler on, the pigtails and the ponytail leaned inwards and
  hid behind the head. Hair not chosen is now one of the same styles the dad can choose (`ChildFeatures.Hair.standard`),
  so they fall outwards, beside it. A girl nobody chose hair for shows the fix.
- **What proves nothing else moved:** without that patch and the girls' `hairBehind`, the trees of the 13 dads and 10
  children already in `dad.json` and `children.json` stay the same; only the name of a glasses input may change. New
  figures are added after them: each hair on a free, a capped and a banded hero, each beard, the two mixed colours with
  and without a beard, each glasses choice on Smart, Cool and one other; each child style at each stage, each accessory.
  Beside them, rules tested over every combination: no hair part above a hat's edge, a turban with no hat, the worn
  glasses table of §1, the tones table above, a girl's tied hair beside her head, chosen hair the same for both genders,
  and the whole figure the same once hair and accessory are both chosen.
- `palette.json` gains the tones `darkBlond` and `white`, read against all five skin tones in light and dark; the values it
  has don't change. `design-tokens.json` doesn't change.

### 8. Where he chooses
- **"Your hero"** keeps its four menus: at most ten names each, the live preview above. The glasses menu shows "The
  hero's own" only for a hero with a pair of his own (Smart, Cool); on the others a stored `heros` shows as "None". On a
  hero with his own pair, `roundUnderHeros` shows as "The hero's own", else as "Round". Opening a menu and picking what
  is already marked stores nothing. The rule is Presentation's (`HeroLook.hasOwnGlasses`), with a test that it agrees with
  `HeroArt`.
- **"My family"** alone asks for a child's look; onboarding doesn't, and nothing points to it. A born child's card gains a
  row, "Look" / «Στυλ», closed at first. Open, it shows the child at 120 pt and four menus (Hair, Hair colour, Hair
  accessory / «Αξεσουάρ μαλλιών», Glasses), "Automatic" first in all but the last. It is saved by the page's Save with the rest, and a dismissed page asks as it
  does for any change.
- Names, never swatches or pictures alone: each menu is one element to VoiceOver and TalkBack, "Hair, Automatic"; the
  figure is skipped. At the largest text sizes a row stacks its name over its value. No new component or library.
- The page reads the options through a query of its own, `GetFamilyUseCase` (the profile and the child's options), in
  place of `GetProfileUseCase` there.

### 9. One pull request holds the shared content
Drawing and storing come first, iOS then Android, each app's Domain knowing the new values while `optionIDs(for:)` still
lists 1.0's. Then one pull request adds the names to `appearance.json` and opens the list on both apps. So `develop` is
green throughout, and no app ever shows a name it can't draw, store or copy.

### 10. Privacy
- **iOS manifests, Info.plist, Android's allow-list:** checked, no change. They declare no stored field by name, and no
  required-reason API, permission or library is added.
- **`docs/play/data-safety.md`:** the child's hair, hair colour, hair accessory and glasses join what the store and the copy hold.
- **Both privacy pages:** "Each child: name, gender, skin tone and birth date" stops being complete, and gains "look" /
  «στυλ» in both languages. The hero's line already says look. All of it is on the phone, as before.

## Risks
- **SwiftData migration.** Apple's reference gives `lightweight(fromVersion:toVersion:)` (iOS 17) no text on which changes
  it covers, and developers report trouble with plans. So the migration is believed only when a store written by the
  shipped 1.0 opens: the `StoreV1` fixture, read-write by the app and read-only by the widget (the file unchanged, then
  read after the app migrates). If sharing version 1's unchanged types between versions fails there, `SchemaV2` gets
  copies of its own.
- **No way back:** 1.0 can't open a migrated store and shows its calm screen. No store offers a downgrade; a tester who
  goes back from a 1.1 build meets it.
- **Swift 6:** every new type is a `Sendable` value or enum; the models stay on the store's one queue; no actor or task is
  added. **iOS 26:** `Menu`, `Picker` and `DisclosureGroup` are older than it.
- **ADR-0006:** every option is free, unranked and never announced as new; no XP; a child's hair says nothing of growth.

## Rejected
- **A second column or a flag for "takes the hero's glasses off":** two fields that say one thing can part when sync merges
  by field, and it would put the dad's row in the migration.
- **A migration that rewrites `none` to "round" or "shades" by hero:** it needs content ids in a migration, and a dad who
  then switches hero would carry the last one's glasses.
- **"None" taking the glasses off as stored:** strips every Smart Dad of 1.0.
- **A stored "automatic" for the child:** nil already says it, and is what a migrated row holds.
- **Choosing a starting style or accessory for each child by gender:** it stores a choice nobody made.
- **The accessory as part of a hair style, or dropped when hair is chosen:** a bow would need its own version of every
  style, and choosing hair would take away a bow nobody asked to remove.
- **White or salt-and-pepper brows and beard in the hair's one tone:** they disappear on light skin, or hide the mix.
- **A beard colour of its own:** one more menu and field for what the two new colours already show.
- **Always writing format 2:** a dad with nothing new chosen would make copies his 1.0 phone refuses, for no reason.
- **Hiding a style a hat covers:** the dad would lose his hair by changing hero.
- **A second content file for the child, or options the validator lets pass unknown:** the first splits one list, the
  second removes the check that every name has a drawing.
- **The child's look in onboarding:** more questions before the game, for something free to set later.

## Decided by the owner
On 2026-12-15:
1. The dad's `braids` is one option, «Πλεξούδες» / "Braids".
2. `thinning` is «Αραιά» / "Thinning"; "bald" stays the existing Shaved.
3. The turban sits in the Hair menu, in the hero's colour, and takes the place of his hat.
4. The accessories are «Φιόγκος», «Κλιπ», «Στέκα», under «Αξεσουάρ μαλλιών».
5. The iOS widget asks him to open DadSaga until the app has opened once after the update (§4).

## Deferred
- An avatar from a photo: it would fill these same fields.

Not in 1.1: the dad's body type, freckles or birthmarks, a wheelchair, clothes and their colours.

## Verification status
- Read on 2026-12-15: Apple's `MigrationStage.lightweight` and `SchemaMigrationPlan` (iOS 17, no discussion text), WWDC25
  session 291 (a plan lists versions in the order released, with a lightweight stage between), `DisclosureGroup` (iOS 14);
  Google's `androidx.room3.AutoMigration` (needs the exported schemas; a spec only for a rename or a delete) and Room's
  migration guide (`room3-testing` 3.0.3).
- The drawings are built on both platforms, with the same trees (§7). The words of §3 are in the
  content and the dad's menus on both. Seen on 2026-12-16 on the iPhone 17 and Android's emulator: nothing is clipped in
  Greek or English, at the largest text too. The hair menu has eleven names, not §8's ten, and the last can be reached.
- `HeroLook.hasOwnGlasses` (§8) is `HeroStyle.hasOwnGlasses` on Android, computed from `wornGlasses`.
- The store 1.0.0 (3) wrote (`StoreV1`) migrates to `SchemaV2` with every row as it was, version 1's unchanged types
  shared between the two. Read-only, it throws and its files keep every byte until the app has migrated it
  (`StoreV1FixtureTests`, on the Mac's SwiftData; not yet on an iPhone).
- The store Android's 1.0 wrote migrates to Room's version 2 with every row as it was, by an `AutoMigration` with no
  spec, and has then the schema a new store has (`StoreV1FixtureTests` on the JVM; `StoreV1DeviceTests` with the
  bundled SQLite as built for the device, on the emulator; not yet as an update of the app on a phone).

## Consequences
- A dad can look like himself on every hero, glasses off included, and a child like themselves, with no one's figure
  changed by the update but for §7's two fixes.
- Each platform has a second schema version and a second copy format, with 1.0's kept forever.
- `round` and `none` in the store mean what 1.0 meant; whoever reads them must use the Domain's names.
- A new option is again a name, a case and a drawing on both apps, and a name in format 2 or a later one if 1.1 shipped.
