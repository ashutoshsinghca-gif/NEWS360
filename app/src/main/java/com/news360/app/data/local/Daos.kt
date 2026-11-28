package com.news360.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceDao {
    @Query("SELECT * FROM sources ORDER BY groupName, name")
    fun observeAll(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources WHERE enabled = 1 AND feedUrl != ''")
    suspend fun enabledWithFeeds(): List<SourceEntity>

    @Query("SELECT * FROM sources WHERE id = :id")
    suspend fun get(id: String): SourceEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(list: List<SourceEntity>)

    @Upsert
    suspend fun upsert(source: SourceEntity)

    @Query("UPDATE sources SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("UPDATE sources SET lastAttemptAt = :at, lastSuccessAt = :at, lastError = NULL WHERE id = :id")
    suspend fun markSuccess(id: String, at: Long)

    @Query("UPDATE sources SET lastAttemptAt = :at, lastError = :error WHERE id = :id")
    suspend fun markFailure(id: String, at: Long, error: String)

    @Query("DELETE FROM sources WHERE id = :id AND custom = 1")
    suspend fun deleteCustom(id: String)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY sortOrder")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(list: List<CategoryEntity>)

    @Query("UPDATE categories SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)
}

@Dao
interface ArticleDao {
    @Transaction
    @Query("SELECT * FROM articles ORDER BY publishedAt DESC LIMIT :limit")
    fun observeLatest(limit: Int): Flow<List<ArticleItem>>

    @Transaction
    @Query("SELECT * FROM articles WHERE id = :id")
    fun observe(id: String): Flow<ArticleItem?>

    @Transaction
    @Query("SELECT * FROM articles WHERE id = :id")
    suspend fun get(id: String): ArticleItem?

    @Transaction
    @Query("SELECT * FROM articles WHERE eventId = :eventId ORDER BY publishedAt ASC")
    fun observeByEvent(eventId: String): Flow<List<ArticleItem>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(list: List<ArticleEntity>): List<Long>

    @Query("UPDATE articles SET eventId = :eventId WHERE id = :id")
    suspend fun setEvent(id: String, eventId: String)

    @Transaction
    @Query(
        """SELECT a.* FROM articles a INNER JOIN saved s ON s.articleId = a.id
           ORDER BY s.savedAt DESC"""
    )
    fun observeSaved(): Flow<List<ArticleItem>>

    @Transaction
    @Query(
        """SELECT a.* FROM articles a INNER JOIN downloads d ON d.articleId = a.id
           ORDER BY d.downloadedAt DESC"""
    )
    fun observeDownloaded(): Flow<List<ArticleItem>>

    @Transaction
    @Query(
        """SELECT * FROM articles
           WHERE (:q = '' OR title LIKE '%' || :q || '%' OR snippet LIKE '%' || :q || '%'
                  OR sourceId IN (SELECT id FROM sources WHERE name LIKE '%' || :q || '%'))
             AND (:sourceId IS NULL OR sourceId = :sourceId)
             AND (:country IS NULL OR country = :country)
             AND (:category IS NULL OR category = :category)
             AND (:language IS NULL OR language = :language)
             AND publishedAt >= :from AND publishedAt <= :to
           ORDER BY publishedAt DESC LIMIT 300"""
    )
    fun search(
        q: String, sourceId: String?, country: String?, category: String?,
        language: String?, from: Long, to: Long,
    ): Flow<List<ArticleItem>>

    @Transaction
    @Query(
        """SELECT a.* FROM articles a INNER JOIN events e ON a.eventId = e.id
           WHERE e.lastUpdatedAt >= :since AND e.sourceCount >= 2
             AND a.publishedAt = (SELECT MAX(publishedAt) FROM articles WHERE eventId = e.id)
           GROUP BY e.id
           ORDER BY e.sourceCount DESC, e.lastUpdatedAt DESC LIMIT 20"""
    )
    fun observeTrending(since: Long): Flow<List<ArticleItem>>

    @Query(
        """SELECT id FROM articles WHERE category IN (:cats)
           AND id NOT IN (SELECT articleId FROM downloads)
           ORDER BY publishedAt DESC LIMIT :limit"""
    )
    suspend fun idsForCategories(cats: List<String>, limit: Int): List<String>

    @Query(
        """SELECT id FROM articles WHERE sourceId IN (:sources)
           AND id NOT IN (SELECT articleId FROM downloads)
           ORDER BY publishedAt DESC LIMIT :limit"""
    )
    suspend fun idsForSources(sources: List<String>, limit: Int): List<String>

    /** Housekeeping: drop old articles that the user neither saved nor downloaded. */
    @Query(
        """DELETE FROM articles WHERE fetchedAt < :before
           AND id NOT IN (SELECT articleId FROM saved)
           AND id NOT IN (SELECT articleId FROM downloads)"""
    )
    suspend fun deleteStale(before: Long): Int

    @Query("DELETE FROM summaries WHERE articleId NOT IN (SELECT id FROM articles)")
    suspend fun deleteOrphanSummaries()

    @Query("DELETE FROM events WHERE id NOT IN (SELECT DISTINCT eventId FROM articles WHERE eventId IS NOT NULL)")
    suspend fun deleteOrphanEvents()
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events WHERE lastUpdatedAt >= :since")
    suspend fun since(since: Long): List<EventEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(event: EventEntity)

    @Query(
        """UPDATE events SET
             articleCount = (SELECT COUNT(*) FROM articles WHERE eventId = events.id),
             sourceCount = (SELECT COUNT(DISTINCT sourceId) FROM articles WHERE eventId = events.id),
             lastUpdatedAt = COALESCE((SELECT MAX(publishedAt) FROM articles WHERE eventId = events.id), lastUpdatedAt)
           WHERE id = :id"""
    )
    suspend fun recalc(id: String)
}

@Dao
interface SummaryDao {
    @Query("SELECT * FROM summaries WHERE articleId = :id")
    suspend fun get(id: String): SummaryEntity?

    @Upsert
    suspend fun upsert(summary: SummaryEntity)
}

@Dao
interface SavedDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(saved: SavedEntity)

    @Query("DELETE FROM saved WHERE articleId = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM saved")
    suspend fun deleteAll()
}

@Dao
interface DownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity)

    @Query("SELECT * FROM downloads WHERE articleId = :id")
    suspend fun get(id: String): DownloadEntity?

    @Query("DELETE FROM downloads WHERE articleId = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM downloads")
    suspend fun deleteAll()

    @Query("SELECT * FROM downloads")
    suspend fun all(): List<DownloadEntity>

    /** Old downloads, excluding bookmarked articles (those stay until the user removes them). */
    @Query("SELECT * FROM downloads WHERE downloadedAt < :before AND articleId NOT IN (SELECT articleId FROM saved)")
    suspend fun olderThan(before: Long): List<DownloadEntity>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM downloads")
    fun observeTotalBytes(): Flow<Long>

    @Query("SELECT COUNT(*) FROM downloads")
    fun observeCount(): Flow<Int>
}

@Dao
interface RefreshDao {
    @Insert
    suspend fun insert(row: RefreshHistoryEntity)

    @Query("SELECT * FROM refresh_history WHERE sourceId = :sourceId ORDER BY startedAt DESC LIMIT :limit")
    suspend fun recent(sourceId: String, limit: Int): List<RefreshHistoryEntity>

    @Query("DELETE FROM refresh_history WHERE startedAt < :before")
    suspend fun prune(before: Long)
}
