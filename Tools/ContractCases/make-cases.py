#!/usr/bin/env python3
"""Writes the cases of contract/content/invalid/ and contract/content/valid/ (contract/README.md).

Each case is a whole copy of one or more files of contract/catalog/ with the edits listed here, and, for an invalid
case, the error both apps must answer with. An edit is (old text, new text, how many times the old text must be in the
file): a catalog edit that moves the text an edit needs stops the run instead of writing a wrong case.

Run from anywhere, after any edit to contract/catalog/ or to this list:

    python3 Tools/ContractCases/make-cases.py

Then list a new case in ContractInvalidContentTests or ContractValidContentTests, and run the Contract suites.
"""
import json
import os
import shutil

root = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'contract')
cases = []


def case(name, expected, **files):
    """An invalid case: `expected` is its expected.json."""
    cases.append(('invalid', name, expected, files))


def valid(name, **files):
    """A valid case: it must load and pass validation."""
    cases.append(('valid', name, None, files))


# --- Invalid: the checks that were tests of the bundled content
case('worldWithoutQuest', {'code': 'worldWithoutQuest', 'worldID': 'w2-trail'},
     quests=[('"worldID": "w2-trail"', '"worldID": "w1-nest"', 5)])
case('worldWithoutBoss', {'code': 'worldWithoutBoss', 'worldID': 'w2-trail'},
     bosses=[('"worldID": "w2-trail"', '"worldID": "w1-nest"', 2)])
case('belowWorldAge.quest', {'code': 'belowWorldAge', 'itemID': 'q-w2-crawl'},
     quests=[('"xp": 32, "minAgeMonths": 8', '"xp": 32, "minAgeMonths": 5', 1)])
case('belowWorldAge.boss', {'code': 'belowWorldAge', 'itemID': 'b-w2-teeth'},
     bosses=[('"xp": 121, "minAgeMonths": 6', '"xp": 121, "minAgeMonths": 3', 1)])
case('emptyText.tip-step', {'code': 'emptyText', 'itemID': 'q-w1-walk'},
     quests=[('"el": "Τρίτο: το νερό."', '"el": ""', 1)])
case('emptyText.guide-en', {'code': 'emptyText', 'itemID': 'b-w1-nights'},
     bosses=[('"en": "Ask for help."', '"en": ""', 1)])
case('emptyText.world-tagline', {'code': 'emptyText', 'itemID': 'w1-nest'},
     worlds=[('"el": "Μικρές νύχτες, μεγάλες αγκαλιές."', '"el": ""', 1)])
case('emptyText.option', {'code': 'emptyText', 'itemID': 'beard.short'},
     appearance=[('{ "part": "beard", "id": "short", "title": { "el": "Κοντά", "en": "Short" } }',
                  '{ "part": "beard", "id": "short", "title": { "el": "Κοντά", "en": "" } }', 1)])

# --- Invalid: the validator's and the mappers' other errors
case('emptyText.title-name', {'code': 'emptyText', 'itemID': 't-handy'},
     titles=[('"el": "Επιδέξιος μπαμπάς"', '"el": ""', 1)])
case('unknownSkill.quest', {'code': 'unknownSkill', 'itemID': 'q-w2-crawl', 'skill': 'juggling'},
     quests=[('"skill": "play", "xp": 32', '"skill": "juggling", "xp": 32', 1)])
case('unknownSkill.boss', {'code': 'unknownSkill', 'itemID': 'b-w2-move', 'skill': 'Care'},
     bosses=[('"skill": "play", "xp": 122', '"skill": "Care", "xp": 122', 1)])
case('unknownSkill.gear', {'code': 'unknownSkill', 'itemID': 'g-mug', 'skill': 'luck'},
     gear=[('"id": "g-mug", "skill": "patience"', '"id": "g-mug", "skill": "luck"', 1)])
case('unknownSkill.curve', {'code': 'unknownSkill', 'itemID': 'skills', 'skill': 'luck'},
     skills=[('{ "skill": "resilience", "halfGrownXP": 1000 }',
              '{ "skill": "resilience", "halfGrownXP": 1000 },\n  { "skill": "luck", "halfGrownXP": 70 }', 1)])
case('duplicateID.id', {'code': 'duplicateID', 'id': 'f-smile'},
     firsts=[('"id": "f-word"', '"id": "f-smile"', 1)])
case('duplicateID.across-kinds', {'code': 'duplicateID', 'id': 'q-w0-list'},
     gear=[('"id": "g-flask"', '"id": "q-w0-list"', 1)], titles=[('"g-flask"', '"q-w0-list"', 1)])
case('duplicateID.former-id', {'code': 'duplicateID', 'id': 'f-smile'},
     firsts=[('"formerIDs": ["f-turn"]', '"formerIDs": ["f-smile"]', 1)])
# A former id nothing refers to: a title names its gear by `g-toy`, so repeating that one would let a port that looks
# gear up before it checks ids answer with another error.
case('duplicateID.former-id-twice', {'code': 'duplicateID', 'id': 'h-brave'},
     gear=[('{ "id": "g-mug", "skill"', '{ "id": "g-mug", "formerIDs": ["h-brave"], "skill"', 1)])
case('duplicateID.skill-curve', {'code': 'duplicateID', 'id': 'care'},
     skills=[('{ "skill": "resilience", "halfGrownXP": 1000 }',
              '{ "skill": "resilience", "halfGrownXP": 1000 },\n  { "skill": "care", "halfGrownXP": 70 }', 1)])
case('duplicateID.option', {'code': 'duplicateID', 'id': 'hair.short'},
     appearance=[('  { "part": "hair", "id": "curly"',
                  '  { "part": "hair", "id": "short", "title": { "el": "Κοντούλια", "en": "Shortish" } },\n  { "part": "hair", "id": "curly"', 1)])
case('unknownWorld.quest', {'code': 'unknownWorld', 'itemID': 'q-w2-book', 'worldID': 'w3-nowhere'},
     quests=[('"id": "q-w2-book", "worldID": "w2-trail"', '"id": "q-w2-book", "worldID": "w3-nowhere"', 1)])
case('unknownWorld.boss', {'code': 'unknownWorld', 'itemID': 'b-w2-move', 'worldID': 'W2-trail'},
     bosses=[('"id": "b-w2-move", "worldID": "w2-trail"', '"id": "b-w2-move", "worldID": "W2-trail"', 1)])
case('emptyTip', {'code': 'emptyTip', 'itemID': 'q-w1-rock'},
     quests=[('"steps": [{ "el": "Μέτρα αργά ως το δέκα.", "en": "Count slowly to ten." }]', '"steps": []', 1)])
case('longTip', {'code': 'longTip', 'itemID': 'q-w1-walk'},
     quests=[('        { "el": "Έκτο: «πάμε»!", "en": "Sixth: “off we go”!" }',
              '        { "el": "Έκτο: «πάμε»!", "en": "Sixth: “off we go”!" },\n        { "el": "Έβδομο: γύρνα πίσω.", "en": "Seventh: come back." }', 1)])
case('emptyGuide', {'code': 'emptyGuide', 'itemID': 'b-w2-teeth'},
     bosses=[('"guide": [{ "el": "Κράτα τον κοντά σου.", "en": "Keep him close." }]', '"guide": []', 1)])
case('invalidXP.quest', {'code': 'invalidXP', 'itemID': 'q-w2-spoon'}, quests=[('"xp": 31,', '"xp": 0,', 1)])
case('invalidXP.boss', {'code': 'invalidXP', 'itemID': 'b-w1-early'}, bosses=[('"xp": 112,', '"xp": -1,', 1)])
case('invalidXP.first', {'code': 'invalidXP', 'itemID': 'f-scan'}, firsts=[('"xp": 43,', '"xp": 0,', 1)])
case('unknownAppearanceOption.part', {'code': 'unknownAppearanceOption', 'part': 'hat', 'id': 'cap'},
     appearance=[('  { "part": "glasses", "id": "round"',
                  '  { "part": "hat", "id": "cap", "title": { "el": "Τζόκεϊ", "en": "Cap" } },\n  { "part": "glasses", "id": "round"', 1)])
case('unknownAppearanceOption.id', {'code': 'unknownAppearanceOption', 'part': 'beard', 'id': 'braided'},
     appearance=[('  { "part": "glasses", "id": "round"',
                  '  { "part": "beard", "id": "braided", "title": { "el": "Πλεγμένα", "en": "Braided" } },\n  { "part": "glasses", "id": "round"', 1)])
# A child's parts are named apart from the dad's, and each has its own options: a bun is the dad's alone.
case('unknownAppearanceOption.child-part', {'code': 'unknownAppearanceOption', 'part': 'childBeard', 'id': 'full'},
     appearance=[('  { "part": "childGlasses", "id": "round"',
                  '  { "part": "childBeard", "id": "full", "title": { "el": "Γεμάτα", "en": "Full" } },\n  { "part": "childGlasses", "id": "round"', 1)])
case('unknownAppearanceOption.child-id', {'code': 'unknownAppearanceOption', 'part': 'childHair', 'id': 'bun'},
     appearance=[('  { "part": "childHair", "id": "braids"',
                  '  { "part": "childHair", "id": "bun", "title": { "el": "Κότσος", "en": "Bun" } },\n  { "part": "childHair", "id": "braids"', 1)])
case('missingAppearanceOption', {'code': 'missingAppearanceOption', 'part': 'glasses', 'id': 'round'},
     appearance=[('  { "part": "glasses", "id": "round", "title": { "el": "Στρογγυλά", "en": "Round" } },\n', '', 1)])
case('missingAppearanceOption.child', {'code': 'missingAppearanceOption', 'part': 'childGlasses', 'id': 'none'},
     appearance=[('  { "part": "childGlasses", "id": "none", "title": { "el": "Καθόλου", "en": "None" } },\n', '', 1)])
case('unknownAudience.quest', {'code': 'unknownAudience', 'itemID': 'q-w2-fall', 'audience': 'twoHomes'},
     quests=[('"onlyFor": ["youngerSibling"]', '"onlyFor": ["twoHomes"]', 1)])
case('unknownAudience.boss', {'code': 'unknownAudience', 'itemID': 'b-w0-plan', 'audience': 'Partner'},
     bosses=[('"onlyFor": ["partner"]', '"onlyFor": ["Partner"]', 1)])
case('invalidWorldAges.no-ages', {'code': 'invalidWorldAges', 'worldID': 'w2-trail'},
     worlds=[('"order": 2, "minAgeMonths": 6, "maxAgeMonths": 11,', '"order": 2,', 1)])
case('invalidWorldAges.before-birth-with-ages', {'code': 'invalidWorldAges', 'worldID': 'w0-dock'},
     worlds=[('"order": 0, "beforeBirth": true,', '"order": 0, "beforeBirth": true, "minAgeMonths": 0,', 1)])
case('invalidWorldAges.only-a-last-month', {'code': 'invalidWorldAges', 'worldID': 'w2-trail'},
     worlds=[('"order": 2, "minAgeMonths": 6, "maxAgeMonths": 11,', '"order": 2, "maxAgeMonths": 11,', 1)])
case('worldAgesNotInARow.gap', {'code': 'worldAgesNotInARow', 'worldID': 'w2-trail'},
     worlds=[('"maxAgeMonths": 5', '"maxAgeMonths": 4', 1)])
case('worldAgesNotInARow.overlap', {'code': 'worldAgesNotInARow', 'worldID': 'w2-trail'},
     worlds=[('"maxAgeMonths": 5', '"maxAgeMonths": 6', 1)])
case('worldAgesNotInARow.ends-before-it-starts', {'code': 'worldAgesNotInARow', 'worldID': 'w2-trail'},
     worlds=[('"maxAgeMonths": 11', '"maxAgeMonths": 5', 1)])
case('worldAgesNotInARow.open-before-the-last', {'code': 'worldAgesNotInARow', 'worldID': 'w2-trail'},
     worlds=[('"order": 1, "minAgeMonths": 0, "maxAgeMonths": 5,', '"order": 1, "minAgeMonths": 0,', 1)])
case('misplacedBeforeBirthWorld.second', {'code': 'misplacedBeforeBirthWorld', 'worldID': 'w9-second'},
     worlds=[('“first time” 🚀." } }',
              '“first time” 🚀." } },\n  { "id": "w9-second", "order": 5, "beforeBirth": true,\n    "title": { "el": "Η Δεύτερη Αποβάθρα", "en": "The Second Dock" },\n    "tagline": { "el": "Ένα λιμάνι παραπάνω.", "en": "One harbour too many." } }', 1)],
     quests=[('"id": "q-w0-pack-b", "worldID": "w0-dock"', '"id": "q-w0-pack-b", "worldID": "w9-second"', 1)],
     bosses=[('"id": "b-w0-plan", "worldID": "w0-dock"', '"id": "b-w0-plan", "worldID": "w9-second"', 1)])
case('misplacedBeforeBirthWorld.not-first', {'code': 'misplacedBeforeBirthWorld', 'worldID': 'w0-dock'},
     worlds=[('"order": 0, "beforeBirth": true', '"order": 3, "beforeBirth": true', 1)])
case('agedBeforeBirth.quest', {'code': 'agedBeforeBirth', 'itemID': 'q-w0-pack-b'},
     quests=[('"xp": 12, "minAgeMonths": 0', '"xp": 12, "minAgeMonths": 2', 1)])
case('agedBeforeBirth.boss', {'code': 'agedBeforeBirth', 'itemID': 'b-w0-wait'},
     bosses=[('"xp": 101, "minAgeMonths": 0', '"xp": 101, "minAgeMonths": 1', 1)])
case('noWeeklyQuest', {'code': 'noWeeklyQuest', 'worldID': 'w0-dock'},
     quests=[('"xp": 11, "minAgeMonths": 0,', '"xp": 11, "minAgeMonths": 0, "weekly": false,', 1),
             ('"xp": 12, "minAgeMonths": 0,', '"xp": 12, "minAgeMonths": 0, "weekly": false,', 1),
             ('"xp": 13, "minAgeMonths": 0,', '"xp": 13, "minAgeMonths": 0, "weekly": false,', 1)])
case('invalidTitleOrder.gap', {'code': 'invalidTitleOrder', 'titleID': 't-legend'},
     titles=[('"id": "t-legend", "order": 4', '"id": "t-legend", "order": 5', 1)])
case('invalidTitleOrder.starts-at-one', {'code': 'invalidTitleOrder', 'titleID': 't-waiting'},
     titles=[('"order": 4', '"order": 5', 1), ('"order": 3', '"order": 4', 1), ('"order": 2', '"order": 3', 1),
             ('"order": 1', '"order": 2', 1), ('"order": 0', '"order": 1', 1)])
case('missingSkillCurve', {'code': 'missingSkillCurve', 'skill': 'patience'},
     skills=[('  { "skill": "patience", "halfGrownXP": 400 },\n', '', 1)])
case('invalidSkillCurve', {'code': 'invalidSkillCurve', 'skill': 'play'},
     skills=[('"halfGrownXP": 150', '"halfGrownXP": 0', 1)])
case('invalidTitleThresholds.first', {'code': 'invalidTitleThresholds', 'titleID': 't-waiting'},
     titles=[('"minCards": 0, "minXP": 0', '"minCards": 0, "minXP": 5', 1)])
case('invalidTitleThresholds.cards', {'code': 'invalidTitleThresholds', 'titleID': 't-steady'},
     titles=[('"minCards": 9, "minXP": 210', '"minCards": 2, "minXP": 210', 1)])
case('invalidTitleThresholds.xp', {'code': 'invalidTitleThresholds', 'titleID': 't-steady'},
     titles=[('"minCards": 9, "minXP": 210', '"minCards": 9, "minXP": 200', 1)])
case('unknownGear', {'code': 'unknownGear', 'titleID': 't-new', 'gearID': 'g-hat'},
     titles=[('"gear": ["g-mug"]', '"gear": ["g-mug", "g-hat"]', 1)])
case('gearWithoutTitle', {'code': 'gearWithoutTitle', 'gearID': 'g-flask'},
     titles=[('"gear": ["g-flask"]', '"gear": []', 1)])
case('gearInTwoTitles', {'code': 'gearInTwoTitles', 'gearID': 'g-mug'},
     titles=[('"gear": ["g-flask"]', '"gear": ["g-flask", "g-mug"]', 1)])
case('undecodable.missing-key', {'code': 'undecodable'}, quests=[('"skill": "care", "xp": 31, ', '"skill": "care", ', 1)])
case('undecodable.quoted-number', {'code': 'undecodable'}, quests=[('"xp": 31,', '"xp": "31",', 1)])
case('undecodable.fraction', {'code': 'undecodable'}, quests=[('"xp": 31,', '"xp": 31.5,', 1)])

case('emptyText.world-title', {'code': 'emptyText', 'itemID': 'w2-trail'},
     worlds=[('"en": "The Trail"', '"en": ""', 1)])
case('emptyText.quest-title', {'code': 'emptyText', 'itemID': 'q-w2-spoon'},
     quests=[('"en": "The first spoon"', '"en": ""', 1)])
case('emptyText.quest-description', {'code': 'emptyText', 'itemID': 'q-w2-crawl'},
     quests=[('"el": "Μπουσούλα κι εσύ."', '"el": ""', 1)])
case('emptyText.tip-title', {'code': 'emptyText', 'itemID': 'q-w2-book'},
     quests=[('"el": "Δύο βήματα"', '"el": ""', 1)])
case('emptyText.boss-title', {'code': 'emptyText', 'itemID': 'b-w0-wait'},
     bosses=[('"el": "Η Μεγάλη Αναμονή"', '"el": ""', 1)])
case('emptyText.boss-intro', {'code': 'emptyText', 'itemID': 'b-w1-early'},
     bosses=[('"en": "He came sooner than you said."', '"en": ""', 1)])
case('emptyText.boss-badge', {'code': 'emptyText', 'itemID': 'b-w2-move'},
     bosses=[('"en": "The mover"', '"en": ""', 1)])
case('emptyText.first-title', {'code': 'emptyText', 'itemID': 'f-word'},
     firsts=[('"el": "Πρώτη λέξη"', '"el": ""', 1)])
# Below 0 months in the world before birth: agedBeforeBirth is only for ages above 0.
case('belowWorldAge.before-birth', {'code': 'belowWorldAge', 'itemID': 'q-w0-pack-b'},
     quests=[('"xp": 12, "minAgeMonths": 0', '"xp": 12, "minAgeMonths": -1', 1)])
# A retired quest doesn't count as one of the world's own: the three left are never weekly.
case('noWeeklyQuest.only-weekly-is-retired', {'code': 'noWeeklyQuest', 'worldID': 'w0-dock'},
     quests=[('"xp": 11, "minAgeMonths": 0,', '"xp": 11, "minAgeMonths": 0, "retired": true,', 1),
             ('"xp": 12, "minAgeMonths": 0,', '"xp": 12, "minAgeMonths": 0, "weekly": false,', 1),
             ('"xp": 13, "minAgeMonths": 0,', '"xp": 13, "minAgeMonths": 0, "weekly": false,', 1)])

# --- Valid: what a stricter port would wrongly refuse
# A space is text: only an empty text is refused.
valid('text-of-one-space',
      quests=[('"description": { "el": "Μπουσούλα κι εσύ.", "en": "You crawl too." }',
               '"description": { "el": " ", "en": " " }', 1)])
# A retired quest still makes its world one with a quest, and a world with no quest on offer needs no weekly one.
valid('world-with-only-a-retired-quest',
      quests=[('"worldID": "w2-trail"', '"worldID": "w1-nest"', 5),
              ('"formerIDs": ["q-w1-older", "q-w1-oldest"], "worldID": "w1-nest"',
               '"formerIDs": ["q-w1-older", "q-w1-oldest"], "worldID": "w2-trail"', 1),
              ('"minAgeMonths": 2, "retired": true', '"minAgeMonths": 6, "retired": true', 1)])
# The last world may be open-ended: no last month.
valid('open-ended-last-world', worlds=[('"minAgeMonths": 6, "maxAgeMonths": 11,', '"minAgeMonths": 6,', 1)])
# No world before birth: the content may start at birth. Its cards move to the first world, at 0 months.
valid('no-world-before-birth',
      worlds=[('''  { "id": "w0-dock", "formerIDs": ["w0-pier"], "order": 0, "beforeBirth": true,
    "title": { "el": "Η Αποβάθρα", "en": "The Dock" },
    "tagline": { "el": "Περιμένεις το πλοίο.", "en": "You wait for the ship." } },
''', '', 1)],
      quests=[('"worldID": "w0-dock"', '"worldID": "w1-nest"', 4)],
      bosses=[('"worldID": "w0-dock"', '"worldID": "w1-nest"', 2)])
# No titles at all: then no gear needs one. A string is the whole file.
valid('no-titles', titles='[]\n')

for kind in ('invalid', 'valid'):
    shutil.rmtree(os.path.join(root, 'content', kind), ignore_errors=True)
for kind, name, expected, files in cases:
    folder = os.path.join(root, 'content', kind, name)
    os.makedirs(folder)
    for resource, edits in files.items():
        with open(os.path.join(root, 'catalog', resource + '.json'), encoding='utf-8') as file:
            text = file.read()
        # A string is the whole file; a list is edits to the catalog's.
        if isinstance(edits, str):
            text = edits
        else:
            for old, new, count in edits:
                assert text.count(old) == count, (name, old, text.count(old))
                text = text.replace(old, new)
        with open(os.path.join(folder, resource + '.json'), 'w', encoding='utf-8', newline='\n') as file:
            file.write(text)
    if expected is not None:
        line = ', '.join(f'{json.dumps(key)}: {json.dumps(value, ensure_ascii=False)}' for key, value in expected.items())
        with open(os.path.join(folder, 'expected.json'), 'w', encoding='utf-8', newline='\n') as file:
            file.write('{ ' + line + ' }\n')
for kind in ('invalid', 'valid'):
    print(kind, sum(1 for case in cases if case[0] == kind))
