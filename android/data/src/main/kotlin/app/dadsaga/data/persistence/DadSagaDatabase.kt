package app.dadsaga.data.persistence

import androidx.room3.Database
import androidx.room3.RoomDatabase

/**
 * The saga's database, version 1 (ADR-0088 §5). It changes in place until Android's first Play production release
 * (ADR-0083 §4), and the schema the build exports into `android/data/schemas` is committed with every change (§6).
 */
@Database(
    entities = [
        ProfileRecord::class,
        ChildRecord::class,
        ProgressEventRecord::class,
        EventPhotoRecord::class,
        OutfitRecord::class,
    ],
    version = 1,
    exportSchema = true,
)
internal abstract class DadSagaDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao

    abstract fun progressDao(): ProgressDao

    abstract fun eventPhotoDao(): EventPhotoDao

    abstract fun outfitDao(): OutfitDao
}
