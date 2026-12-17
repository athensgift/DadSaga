# ADR-0145: What a first play of the five games showed: a find is one press, the bucket is taken wherever it is held out, the choices are lower on a short screen

**Status:** Proposed (2026-12-17). Accepted by the owner's merge of its pull request. It changes:
- **ADR-0140** §2: a button does a part of a walk, and the whole of any other step.
- **ADR-0142** §3: a find's button takes one press, not three.
- **ADR-0143** §1: the bucket is taken when it is held out, not only when it is pushed onto the child.
- **ADR-0138** §5: the choices on a short screen.

## Context
All five games were played in the simulator, on the closed iPhone Duo, two of them for the first time. Three things were not faults
in the code but in what had been decided:
- "Open your palm" pressed once moved the stick a third of the way and said nothing about the other two presses. It looked stuck.
- In the Land of No he has just learnt to hold things out beside the child. The bucket, the one thing it wants, did nothing there.
- With the Swamp's choices out the panel took 60% of a short screen, and the dad became small.

## Decision
1. **A find is one act, so one press.** It still plays at the pace of his hand. A walk keeps its three: there he goes along with the child.
2. **The bucket let go anywhere but at its own place is given.** Pushed onto the child it is taken at once, as before. Hats and boots
   keep their rule: beside the child an offer, onto it a "no".
3. **With the words under the picture, on a screen shorter than 700 points, the choices' buttons are 16 points lower,** by their
   padding alone, and never under 44.

## Rejected
- **A hint that says "three times":** words to read for a thing that needn't be so.
- **A panel that keeps 36% of the screen and not 45%,** so that less stands empty under a single line. It was built and looked at: the
  Why's tallest step needs 45%, so the picture changed size from step to step. The empty band is the price of a steady picture.
- **A choice's symbol beside its title on a short screen.** Also built: fewer titles fit in a row, the Plains' three took three
  rows, and the Swamp won nothing.
- **An outline that shows where the bucket goes:** once every place is right, none has to be shown.

## Consequences
- Nothing is stored, so there is no schema, sync, privacy or `contract/` change.
