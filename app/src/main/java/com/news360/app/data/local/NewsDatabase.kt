package com.news360.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

@Database(
    entities = [
        SourceEntity::class, CategoryEntity::class, ArticleEntity::class, EventEntity::class,
        SummaryEntity::class, SavedEntity::class, DownloadEntity::class, RefreshHistoryEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class NewsDatabase : RoomDatabase() {
    abstract fun sourceDao(): SourceDao
    abstract fun categoryDao(): CategoryDao
    abstract fun articleDao(): ArticleDao
    abstract fun eventDao(): EventDao
    abstract fun summaryDao(): SummaryDao
    abstract fun savedDao(): SavedDao
    abstract fun downloadDao(): DownloadDao
    abstract fun refreshDao(): RefreshDao

    companion object {
        const val NAME = "news360.db"
    }
}

/**
 * Add a [Migration] here whenever [NewsDatabase.version] is bumped. Destructive fallback is NOT enabled,
 * so user bookmarks and downloads survive upgrades. Example for a future v2:
 *
 *   val MIGRATION_1_2 = object : Migration(1, 2) {
 *       override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE articles ADD COLUMN foo TEXT") }
 *   }
 */
val ALL_MIGRATIONS: Array<Migration> = emptyArray()
