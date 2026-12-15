package app.dadsaga.data.persistence

import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.RoomDatabase

/**
 * The saga's database, version 2 (ADR-0088 §5, ADR-0131 §4). Version 1 is Android 1.0's and never changes; version 2
 * adds a child's look, four columns that are `NULL` on every row 1.0 wrote. It changes in place
 * until a 1.1 build is sent to Play; a change after that is version 3, with a migration of its own. The schema the
 * build exports into `android/data/schemas` is committed with every change (ADR-0088 §6), and Room makes the
 * migration from the two committed there.
 */
@Database(
    entities = [
        ProfileRecord::class,
        ChildRecord::class,
        ProgressEventRecord::class,
        EventPhotoRecord::class,
        OutfitRecord::class,
    ],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
internal abstract class DadSagaDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun progressDao(): ProgressDao

    abstract fun eventPhotoDao(): EventPhotoDao

    abstract fun outfitDao(): OutfitDao
}
