# ADR-0124: Android's tab labels grow with the font scale only as far as their item's width allows, and are kept whole down to their default size

**Status:** Proposed (2026-12-11), for the owner to accept with its PR. It changes **ADR-0096** §5 (the bar and the
rail: "Labels are always shown, on one line", and they are also kept whole, at the size this record gives) and §10
(the root's device tests check the labels at a font scale of 2).

## Context
- At Android's largest font scale, 2.0, the labels of the bar and of the rail were cut with an ellipsis: "Περιπέτ…"
  and "Adventu…" in a 360 dp phone's bar and in the rail. Material's label style (`labelMedium`, 12 sp) doubled no
  longer fits a quarter of a phone's width, nor the rail's item.
- On iOS the tab bar is the system's: its labels keep their size at every Dynamic Type size, and at the
  accessibility sizes a long press shows the item large. ADR-0033 checked the largest sizes once by hand (ADR-0034
  snapshots them; both are paused for now).
- Android has no large content viewer, and its users expect the bar's text to follow their font scale.

## Decision
- A tab's label, in the bar and in the rail, is one line in the theme's label style, sized with Compose's
  `TextAutoSize.StepBased`: at most the style's size at the user's font scale, and as large as fits the item's width
  below that, but never smaller than the style's size at a font scale of 1. Below a scale of 1 it is the style's size.
  The label keeps `DSSpacing.xs` on each side, so a label grown to its item's width doesn't touch the window's edge or
  the next label.
- So every label grows with the font scale as far as its item allows, and stops there whole. The ellipsis stays only
  for a label that wouldn't fit at the default size, which none does today in either language.
- The labels stay shown (ADR-0096): the bar is the one place a tab is named on screen, and TalkBack reads the label.
- **Tests:** `RootScreenDeviceTests` lays the bar out in a 360 dp phone and the rail in a tablet at a font scale of 2,
  in Greek and in English, and asserts each label is one line with no ellipsis or overflow (ADR-0096 §10).

## Rejected
- **A fixed cap on the font scale** for the bar (say 1.3): the cap that fits a 360 dp phone's Greek wastes room on a
  wider one, and a new language or a renamed tab can still cut it.
- **Labels hidden at large scales**, the icon alone with the name as its content description: the dad loses the name
  on screen exactly when he asked for larger text.
- **Labels on two lines:** a single word doesn't break, so "Περιπέτεια" would still be cut.
- **iOS's fixed size:** the labels would ignore the font scale altogether, with nothing like the large content viewer
  to make up for it.

## Consequences
- At the largest scales the four labels can differ in size, each as large as its own item allows.
- A longer tab name in a later language is kept whole automatically, down to the default size.
