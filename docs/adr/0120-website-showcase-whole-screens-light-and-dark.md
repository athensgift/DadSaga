# ADR-0120: The home page is a showcase of whole screens, each in the visitor's appearance

**Status:** Accepted (2026-12-11, by the owner, who chose it from six prototypes). It changes:
- **ADR-0070** §2 (the video "in the same phone frame"): the video has no drawn phone around it; it stands on a dark
  stage with the screen's own corner.
- **ADR-0070** §3 (real screens on the feature cards): the screens are whole and upright, 540 × 1174, not squares cut
  from them, and each has a light and a dark file. Its consequence "the screens are light only" no longer holds for
  the screens; it still holds for the video and its poster.
- **ADR-0039** (motion in CSS): the hero art's drift and the cards' lift are gone; a tile's screen lifts under the
  pointer instead. The rules stay: CSS only, never looping, nothing with Reduce Motion.

## Context
The home page of dadsaga.app read as plain: a two-column hero with the family, then white cards with a square cut
from a screenshot on top. The owner disliked the squares, and asked whether the screens could follow the visitor's
appearance, since the page already does. Six prototypes were drawn outside the repository (a quest log, a field
journal, a big-screen scroll, a journey, a showcase, a poster); the owner chose the showcase.

## Decision
1. **Layout.** The app is the picture. A centred hero (the same words and store badges) stands over a fan of three
   whole screens, boss, home and first, cut off by the page's background, with the family (ADR-0040) in front of
   them. "How it works" is a grid of four tiles, each in its part's colour (quest, boss, legendary, XP) with its
   screen rising out of the tile's floor. "Before the birth" is four columns of words. The demo video (ADR-0070)
   plays on a stage that is dark in both appearances, without a drawn phone around it. The four rules are numbered
   cards, privacy is two columns, and the last section repeats the store badges.
2. **Words.** Every sentence of the old page is kept as it was, in both languages. Each tile gains one short
   headline over its old paragraph ("Tap when you did one", "A calm guide for the hard parts", "Firsts, kept",
   "Five worlds, all open"; in Greek «Πάτα όταν την κάνεις», «Ήρεμος οδηγός για τα δύσκολα», «Οι πρώτες φορές,
   φυλαγμένες», «Πέντε κόσμοι, όλοι ανοιχτοί»), and the old card title becomes the small label above it, inside the same heading, so the parts keep their names for
   someone moving by heading.
3. **Screens.** Five screens per language, each in light and dark:
   `web/assets/screens/{home,quest,boss,first,map}-{en,el}-{light,dark}.jpg`, the whole screen at 540 × 1174 with the
   phone's own corner drawn in CSS and no device frame. A `<picture>` gives the dark file to
   `prefers-color-scheme: dark`, as the store badge and the family already do. They are taken from the demo sagas
   (`docs/demo/README.md` has the recipe); the old squares are deleted. The fan's boss and first are the tiles'
   screens again, so there they have an empty `alt`.
4. **Text pages.** Privacy, support and the 404 page keep their look; they share the header, footer and colours, and
   their header and footer follow the page's new width (1160, from 1080).

## Rejected
- **Dark screens only, on a dark page in both appearances.** Half the work, but the app's light side, which most
  screenshots in the stores show, would never be seen.
- **A device frame around each screen.** PR 201 took the frames off the App Store screenshots; a drawn phone ages
  with every new iPhone.
- **Keeping the squares for the tiles and whole screens only in the hero.** Two recipes to keep current.
- **A second video in dark.** It would double every recording (ADR-0070); the stage is dark in both appearances so
  the one light video reads as a lit phone on it.

## Consequences
- 20 screen files, about 1.9 MB in the repository; a visitor loads one language and one appearance, about 0.5 MB,
  the three of the fan at once and the rest as they come into view.
- Taking the screens again means both appearances and both languages: 20 captures, a script's work
  (`docs/demo/README.md`).
- The tiles' headlines are new copy, the only words on the page that the old page did not have.
- The quest screen is the quest's own sheet now, not home, and the fan shows home whole.
- Checked in the desktop app's browser at 1280 and 375 points wide, light and dark, in both languages. Not checked
  in Safari on an iPhone or with VoiceOver: look at the Cloudflare preview.
