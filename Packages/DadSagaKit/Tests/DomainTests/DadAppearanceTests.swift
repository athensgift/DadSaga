import Domain
import Foundation
import Testing

@Suite("DadAppearance")
struct DadAppearanceTests {
    @Test("Given each skin tone, when nothing is chosen, then the dad has short hair, a full beard and the tone's hair colour",
          arguments: [
              (SkinTone.light, DadAppearance.HairColor.brown), (.mediumLight, .brown), (.medium, .brown),
              (.mediumDark, .black), (.dark, .black)
          ])
    func standardLook(tone: SkinTone, hairColor: DadAppearance.HairColor) {
        #expect(DadAppearance.standard(for: tone)
            == DadAppearance(hair: .short, hairColor: hairColor, beard: .full, glasses: .heros))
    }

    @Test("Given a look, when choosing no beard, then only the beard changes")
    func choosingChangesOnePart() {
        let look = DadAppearance(hair: .curly, hairColor: .red, beard: .full, glasses: .roundUnderHeros)

        #expect(look.choosing("none", for: .beard)
            == DadAppearance(hair: .curly, hairColor: .red, beard: .none, glasses: .roundUnderHeros))
    }

    @Test("Given the tone's own hair colour, when the tone changes, then the hair follows; a chosen colour stays")
    func hairFollowsToneUntilChosen() {
        let standard = DadAppearance.standard(for: .light)
        #expect(standard.changingSkinTone(from: .light, to: .dark).hairColor == .black)

        let red = DadAppearance(hairColor: .red)
        #expect(red.changingSkinTone(from: .light, to: .dark) == red)
    }

    @Test("Given an option a part doesn't have, when choosing it, then there is no look")
    func unknownOption() {
        #expect(DadAppearance().choosing("braided", for: .beard) == nil)
        #expect(DadAppearance().choosing("curly", for: .beard) == nil)
    }

    /// What 1.0 stored for each glasses option is what it still means: no saga is rewritten (ADR-0131 §1).
    @Test("Given the glasses, when stored, then 1.0's two strings are the hero's own and the round pair under them")
    func storedGlasses() {
        #expect(DadAppearance.Glasses.allCases.map(\.rawValue) == ["none", "round", "off", "roundFrames", "square"])
        #expect(DadAppearance.Glasses(rawValue: "none") == .heros)
        #expect(DadAppearance.Glasses(rawValue: "round") == .roundUnderHeros)
        #expect(DadAppearance().glasses == .heros)
    }

    @Test("Given each part, when listing its options, then every choice the app can draw is one")
    func options() {
        #expect(DadAppearance.optionIDs(for: .hair) == [
            "short", "curly", "long", "shaved", "thinning", "afro", "braids", "bun", "ponytail", "sidePart", "turban"
        ])
        #expect(DadAppearance.optionIDs(for: .hairColor)
            == ["black", "brown", "darkBlond", "blond", "red", "grey", "saltAndPepper", "white"])
        #expect(DadAppearance.optionIDs(for: .beard)
            == ["none", "short", "full", "moustache", "goatee", "stubble", "long"])
        #expect(DadAppearance.optionIDs(for: .glasses) == ["hero", "none", "round", "square"])
    }

    /// The menu's `none` and `round` are the dad's choice, not 1.0's stored `none` and `round` (ADR-0131 §1).
    @Test("Given each glasses option, when choosing it, then the hero's own is 1.0's value and the rest are new ones",
          arguments: [
              ("hero", DadAppearance.Glasses.heros), ("none", .off), ("round", .round), ("square", .square)
          ])
    func choosingGlasses(id: String, glasses: DadAppearance.Glasses) {
        for old in DadAppearance.Glasses.allCases {
            let look = DadAppearance(glasses: old).choosing(id, for: .glasses)
            #expect(look == DadAppearance(glasses: glasses))
            #expect(look?.optionID(for: .glasses) == id)
        }
    }

    @Test("Given a stored value that isn't an option, when choosing glasses by it, then there is no look")
    func storedValuesAreNotOptions() {
        for id in ["off", "roundFrames", "heros", "roundUnderHeros"] {
            #expect(DadAppearance().choosing(id, for: .glasses) == nil, "\(id)")
        }
        #expect(DadAppearance(glasses: .roundUnderHeros).optionID(for: .glasses) == "round")
    }

    @Test("Given each option of each part, when choosing it, then it is the one chosen")
    func everyOptionCanBeChosen() {
        for part in DadAppearance.Part.allCases {
            for id in DadAppearance.optionIDs(for: part) {
                #expect(DadAppearance().choosing(id, for: part)?.optionID(for: part) == id, "\(part) \(id)")
            }
        }
    }

    @Test("Given a profile made with only a dark skin tone, when reading its look, then it is the standard one for dark")
    func profileDefaultsToStandard() {
        let profile = PlayerProfile(children: [], heroClassID: "h1", dadSkinTone: .dark)
        #expect(profile.dadAppearance == .standard(for: .dark))
    }
}
