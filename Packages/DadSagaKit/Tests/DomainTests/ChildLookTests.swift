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
}
