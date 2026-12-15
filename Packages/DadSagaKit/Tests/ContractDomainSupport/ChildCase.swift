import ContractTestSupport
import Domain
import Foundation

/// A `Child` as the rule goldens write one: its id, name, birth day (a missing key for none), gender, skin tone and the
/// look the dad chose, by stored value (a missing key for a part not chosen).
public struct ChildCase: Codable, Equatable, Sendable {
    public let id: String
    public let name: String
    public let birthDay: String?
    public let gender: String
    public let skinTone: String
    public let hair: String?
    public let hairColor: String?
    public let accessory: String?
    public let glasses: String?

    public init(_ child: Child) {
        id = child.id.uuidString
        name = child.name
        birthDay = child.birthDay?.contractText
        gender = child.gender.rawValue
        skinTone = child.skinTone.rawValue
        hair = child.look.hair?.rawValue
        hairColor = child.look.hairColor?.rawValue
        accessory = child.look.accessory?.rawValue
        glasses = child.look.glasses?.rawValue
    }

    public func child() throws -> Child {
        guard let gender = Gender(rawValue: gender), let skinTone = SkinTone(rawValue: skinTone) else {
            throw ContractValueError(text: "\(gender) \(skinTone)")
        }
        return Child(id: try ContractValues.uuid(id), name: name,
                     birthDay: try birthDay.map(CalendarDay.init(contract:)), gender: gender, skinTone: skinTone,
                     look: ChildLook(hair: try part(hair), hairColor: try part(hairColor), accessory: try part(accessory),
                                     glasses: try part(glasses)))
    }

    private func part<Part: RawRepresentable<String>>(_ value: String?) throws -> Part? {
        guard let value else { return nil }
        guard let part = Part(rawValue: value) else { throw ContractValueError(text: value) }
        return part
    }
}
