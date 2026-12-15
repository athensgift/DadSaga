import SwiftData

/// Every stored version, oldest first, and how to move between them (ADR-0026). Version 2 adds four optional columns
/// to a child (ADR-0131 §4).
enum DadSagaMigrationPlan: SchemaMigrationPlan {
    static var schemas: [any VersionedSchema.Type] { [SchemaV1.self, SchemaV2.self] }

    static var stages: [MigrationStage] { [.lightweight(fromVersion: SchemaV1.self, toVersion: SchemaV2.self)] }
}

/// The version the app reads and writes. The rest of Data names records through these.
typealias CurrentSchema = SchemaV2
typealias ProfileRecord = CurrentSchema.ProfileRecord
typealias ChildRecord = CurrentSchema.ChildRecord
typealias ProgressEventRecord = CurrentSchema.ProgressEventRecord
typealias OutfitRecord = CurrentSchema.OutfitRecord
