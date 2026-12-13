import Application
import Domain
import Foundation
import SwiftData

/// `OutfitRepository` backed by SwiftData. Created through `LocalStore`.
actor SwiftDataOutfitRepository: OutfitRepository, SagaStoreActor {
    nonisolated let modelExecutor: any ModelExecutor
    nonisolated let modelContainer: ModelContainer

    init(queue: DefaultSerialModelExecutor, container: ModelContainer) {
        modelExecutor = queue
        modelContainer = container
    }

    func fetchOutfit() async throws -> Outfit {
        try currentOutfit()
    }

    /// Updates or deletes the skill's one row, or inserts it (ADR-0065 §5). Synchronous inside the actor between the
    /// fetch, the write and the read.
    func setChoice(_ choice: OutfitChoice, for skill: Skill) async throws -> Outfit {
        let raw = skill.rawValue
        try modelContext.saveAllOrNothing {
            var descriptor = FetchDescriptor<OutfitRecord>(predicate: #Predicate { $0.skill == raw })
            descriptor.fetchLimit = 1
            let record = try modelContext.fetch(descriptor).first
            switch (record, OutfitCoding.encode(choice)) {
            case (let record?, let encoded?): record.update(\.choice, to: encoded)
            case (nil, let encoded?): modelContext.insert(OutfitRecord(skill: raw, choice: encoded))
            case (let record?, nil): modelContext.delete(record)
            case (nil, nil): break
            }
        }
        return try currentOutfit()
    }

    private func currentOutfit() throws -> Outfit {
        Outfit(slots: try modelContext.fetch(FetchDescriptor<OutfitRecord>()).compactMap(\.slot))
    }
}

extension OutfitRecord {
    /// The row as the Domain names it. `nil` for a skill or a choice this version doesn't know: the slot then counts
    /// as automatic, and the row stays as stored (ADR-0065 §1).
    var slot: (skill: Skill, choice: OutfitChoice)? {
        guard let skill = Skill(rawValue: skill), let choice = OutfitCoding.decode(choice) else { return nil }
        return (skill, choice)
    }
}

extension Outfit {
    init(slots: [(skill: Skill, choice: OutfitChoice)]) {
        self.init(choices: Dictionary(slots.map { ($0.skill, $0.choice) }, uniquingKeysWith: { _, last in last }))
    }
}

enum OutfitCoding {
    private static let itemPrefix = "item:"

    /// `nil` for automatic, which is not stored.
    static func encode(_ choice: OutfitChoice) -> String? {
        switch choice {
        case .automatic: nil
        case .hidden: "hidden"
        case .item(let id): itemPrefix + id
        }
    }

    /// `nil` for anything this version does not understand, which then counts as automatic.
    static func decode(_ raw: String) -> OutfitChoice? {
        if raw == "hidden" { return .hidden }
        guard raw.hasPrefix(itemPrefix) else { return nil }
        return .item(String(raw.dropFirst(itemPrefix.count)))
    }
}
