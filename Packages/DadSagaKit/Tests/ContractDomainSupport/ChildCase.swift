import ContractTestSupport
import Domain
import Foundation

/// A `Child` as the rule goldens write one: its id, name, birth day (a missing key for none), gender and skin tone.
public struct ChildCase: Codable, Equatable, Sendable {
    public let id: String
    public let name: String
    public let birthDay: String?
    public let gender: String
    public let skinTone: String

    public init(_ child: Child) {
        id = child.id.uuidString
        name = child.name
        birthDay = child.birthDay?.contractText
        gender = child.gender.rawValue
        skinTone = child.skinTone.rawValue
    }

    public func child() throws -> Child {
        guard let gender = Gender(rawValue: gender), let skinTone = SkinTone(rawValue: skinTone) else {
            throw ContractValueError(text: "\(gender) \(skinTone)")
        }
        return Child(id: try ContractValues.uuid(id), name: name,
                     birthDay: try birthDay.map(CalendarDay.init(contract:)), gender: gender, skinTone: skinTone)
    }
}
