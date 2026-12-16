import Foundation
import SwiftData

/// What 1.1 stores (ADR-0131 §4): version 1 with a child's look. Only `ChildRecord` is new; the other three models are
/// version 1's own types. Changed in place until a 1.1 build is on TestFlight, and never after.
enum SchemaV2: VersionedSchema {
    static var versionIdentifier: Schema.Version { Schema.Version(2, 0, 0) }

    static var models: [any PersistentModel.Type] {
        [ProfileRecord.self, ChildRecord.self, ProgressEventRecord.self, OutfitRecord.self]
    }

    typealias ProfileRecord = SchemaV1.ProfileRecord
    typealias ProgressEventRecord = SchemaV1.ProgressEventRecord
    typealias OutfitRecord = SchemaV1.OutfitRecord

    /// One child.
    @Model
    final class ChildRecord {
        #Unique<ChildRecord>([\.childID])

        @Attribute(.preserveValueOnDeletion) var childID: UUID
        var name: String
        /// The birth day the dad picked, on the Gregorian calendar (`CalendarDay`). All three nil while the child is
        /// not born yet.
        var birthYear: Int?
        var birthMonth: Int?
        var birthDay: Int?
        var gender: String
        var skinTone: String
        /// Position in the family, as the dad entered them.
        var order: Int
        /// Removed from the family (ADR-0065 §4): listed only on "My family" and in no count, their entries kept. Set
        /// by removing a child there, cleared by bringing them back.
        var isRemoved: Bool
        /// The look's raw values (`ChildLook`). Nil: not chosen. An unknown one reads as not chosen.
        var hair: String?
        var hairColor: String?
        var accessory: String?
        var glasses: String?

        init(
            childID: UUID,
            name: String,
            birthYear: Int?,
            birthMonth: Int?,
            birthDay: Int?,
            gender: String,
            skinTone: String,
            order: Int,
            isRemoved: Bool
        ) {
            self.childID = childID
            self.name = name
            self.birthYear = birthYear
            self.birthMonth = birthMonth
            self.birthDay = birthDay
            self.gender = gender
            self.skinTone = skinTone
            self.order = order
            self.isRemoved = isRemoved
        }
    }
}
