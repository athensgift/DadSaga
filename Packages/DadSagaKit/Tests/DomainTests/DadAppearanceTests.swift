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
        #expect(look.choosing("round", for: .glasses) == look)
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
        #expect(DadAppearance().choosing("goatee", for: .beard) == nil)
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

    /// The names come with the content (ADR-0131 §9): until then the menus offer what 1.0 did, and choose the same.
    @Test("Given the new looks, when listing the options, then 1.0's alone are offered, and only those can be chosen")
    func onlyOneZerosOptionsAreOffered() {
        #expect(DadAppearance.optionIDs(for: .hair) == ["short", "curly", "long", "shaved"])
        #expect(DadAppearance.optionIDs(for: .hairColor) == ["black", "brown", "blond", "red", "grey"])
        #expect(DadAppearance.optionIDs(for: .beard) == ["none", "short", "full"])
        #expect(DadAppearance.optionIDs(for: .glasses) == ["none", "round"])
        #expect(DadAppearance(glasses: .square).choosing("none", for: .glasses)?.glasses == .heros)
        #expect(DadAppearance().choosing("round", for: .glasses)?.glasses == .roundUnderHeros)
        for (id, part) in [("turban", DadAppearance.Part.hair), ("white", .hairColor), ("off", .glasses), ("square", .glasses)] {
            #expect(DadAppearance().choosing(id, for: part) == nil, "\(id)")
        }
    }

    @Test("Given each part, when listing its options, then the chosen one is always among them")
    func optionIDsCoverChoices() {
        let look = DadAppearance(hair: .long, hairColor: .grey, beard: .short, glasses: .roundUnderHeros)
        for part in DadAppearance.Part.allCases {
            #expect(DadAppearance.optionIDs(for: part).contains(look.optionID(for: part)))
        }
    }

    @Test("Given a profile made with only a dark skin tone, when reading its look, then it is the standard one for dark")
    func profileDefaultsToStandard() {
        let profile = PlayerProfile(children: [], heroClassID: "h1", dadSkinTone: .dark)
        #expect(profile.dadAppearance == .standard(for: .dark))
    }
}
