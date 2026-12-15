import Domain
import Testing

@Suite("ChildLook")
struct ChildLookTests {
    @Test("Given a child, when nothing is chosen, then every part is nil; no accessory by choice is not the same")
    func noneIsNotNotChosen() {
        let look = Child(name: "Λένα", birthDay: nil).look

        #expect(look == ChildLook(hair: nil, hairColor: nil, accessory: nil, glasses: nil))
        #expect(ChildLook(accessory: .off) != look)
        #expect(ChildLook.Accessory.off.rawValue == "none")
        #expect(ChildLook.Accessory(rawValue: "none") == .off)
    }

    /// Stored as these strings from 1.1 on (ADR-0131 §2).
    @Test("Given each option, then it is stored under its own string")
    func storedValues() {
        #expect(ChildLook.Hair.allCases.map(\.rawValue)
            == ["little", "short", "curly", "afro", "long", "ponytail", "pigtails", "braids"])
        #expect(ChildLook.HairColor.allCases.map(\.rawValue) == ["black", "brown", "darkBlond", "blond", "red"])
        #expect(ChildLook.Accessory.allCases.map(\.rawValue) == ["none", "bow", "clip", "headband"])
        #expect(ChildLook.Glasses.allCases.map(\.rawValue) == ["round", "square"])
    }

    /// "Not chosen" is no option, but for the glasses: a child wears none until a pair is chosen (ADR-0131 §3).
    @Test("Given a child's parts, when listing their options, then every one is there, and the glasses have none too")
    func options() {
        #expect(LookPart.child(.hair).optionIDs
            == ["little", "short", "curly", "afro", "long", "ponytail", "pigtails", "braids"])
        #expect(LookPart.child(.hairColor).optionIDs == ["black", "brown", "darkBlond", "blond", "red"])
        #expect(LookPart.child(.accessory).optionIDs == ["none", "bow", "clip", "headband"])
        #expect(LookPart.child(.glasses).optionIDs == ["none", "round", "square"])
    }

    @Test("Given each part, when choosing each option, then only that part is it; unchosen, it is nil again")
    func choosesEveryOption() throws {
        let all = ChildLook(hair: .curly, hairColor: .red, accessory: .bow, glasses: .round)
        for part in ChildLook.Part.allCases {
            for id in ChildLook.optionIDs(for: part) {
                let look = try #require(all.choosing(id, for: part))
                #expect(look.optionID(for: part) == id)
                for other in ChildLook.Part.allCases where other != part {
                    #expect(look.optionID(for: other) == all.optionID(for: other), "\(part) \(id)")
                }
            }
            #expect(all.choosing("mohawk", for: part) == nil)
        }
        #expect(all.choosing(nil, for: .hair)?.hair == nil)
        #expect(all.choosing(nil, for: .hairColor)?.hairColor == nil)
        #expect(all.choosing(nil, for: .accessory)?.accessory == nil)
    }

    /// The accessory's "none" is a choice; the glasses' is the lack of one (ADR-0131 §2, §3).
    @Test("Given no accessory and no glasses chosen, when read as options, then the accessory has none and the glasses 'none'")
    func noneOfEach() {
        #expect(ChildLook().optionID(for: .accessory) == nil)
        #expect(ChildLook().choosing("none", for: .accessory) == ChildLook(accessory: .off))
        #expect(ChildLook().optionID(for: .glasses) == "none")
        #expect(ChildLook(glasses: .round).choosing("none", for: .glasses) == ChildLook())
    }

    @Test("Given the eight parts, when read by the name the content has for them, then a child's are apart from the dad's")
    func partNames() {
        let names = ["hair", "hairColor", "beard", "glasses",
                     "childHair", "childHairColor", "childAccessory", "childGlasses"]
        #expect(LookPart.allCases.map(\.rawValue) == names)
        #expect(names.map(LookPart.init) == LookPart.allCases)
        #expect(LookPart(rawValue: "childBeard") == nil)
    }
}
