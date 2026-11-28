package com.news360.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** A publisher / feed. Catalogue sources are seeded once; user edits are never overwritten. */
@Entity(tableName = "sources")
data class SourceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val groupName: String,
    val country: String,
    val language: String,
    /** Empty means the publisher has no public feed (user can add one). */
    val feedUrl: String,
    val homepage: String,
    val defaultCategory: String,
    val enabled: Boolean,
    val custom: Boolean = false,
    /** Whether images may be copied into app-private storage for offline reading. */
    val cacheImages: Boolean = true,
    val note: String? = null,
    val lastAttemptAt: Long? = null,
    val lastSuccessAt: Long? = null,
    val lastError: String? = null,
)

/** [enabled] = category is part of the user's preferred set. */
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val enabled: Boolean,
    val sortOrder: Int,
)

/** Metadata + the publisher's own short excerpt. Full articles are never stored. */
@Entity(
    tableName = "articles",
    indices = [Index("publishedAt"), Index("sourceId"), Index("eventId"), Index("category")],
)
data class ArticleEntity(
    @PrimaryKey val id: String,
    val sourceId: String,
    val title: String,
    val url: String,
    val imageUrl: String?,
    val snippet: String,
    val publishedAt: Long,
    val fetchedAt: Long,
    val language: String,
    val country: String,
    val category: String,
    val eventId: String?,
    val breakingHint: Boolean,
    /** Space-separated title tokens used for duplicate detection. */
    val tokens: String,
)

/** A group of articles from different publishers covering the same story. */
@Entity(tableName = "events", indices = [Index("lastUpdatedAt")])
data class EventEntity(
    @PrimaryKey val id: String,
    val title: String,
    val firstSeenAt: Long,
    val lastUpdatedAt: Long,
    val articleCount: Int,
    val sourceCount: Int,
    val tokens: String,
)

/** Generated summaries live apart from publisher content. */
@Entity(tableName = "summaries")
data class SummaryEntity(
    @PrimaryKey val articleId: String,
    val shortText: String,
    val longText: String,
    /** Newline-separated facts. */
    val keyFacts: String,
    val background: String?,
    val isAi: Boolean,
    val model: String?,
    /** Disclosure shown to the reader when the source material was thin or AI failed. */
    val limitation: String?,
    val aiAttempted: Boolean,
    val createdAt: Long,
    val translatedLang: String? = null,
    val translatedTitle: String? = null,
    val translatedShort: String? = null,
)

@Entity(tableName = "saved")
data class SavedEntity(@PrimaryKey val articleId: String, val savedAt: Long)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val articleId: String,
    val downloadedAt: Long,
    val imagePath: String?,
    val sizeBytes: Long,
)

@Entity(tableName = "refresh_history", indices = [Index("sourceId"), Index("startedAt")])
data class RefreshHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceId: String,
    val startedAt: Long,
    val durationMs: Long,
    val success: Boolean,
    val fetched: Int,
    val inserted: Int,
    val error: String?,
)

/** Article with everything the UI needs, loaded in one transaction. */
data class ArticleItem(
    @Embedded val article: ArticleEntity,
    @Relation(parentColumn = "id", entityColumn = "articleId") val summary: SummaryEntity?,
    @Relation(parentColumn = "id", entityColumn = "articleId") val saved: SavedEntity?,
    @Relation(parentColumn = "id", entityColumn = "articleId") val download: DownloadEntity?,
    @Relation(parentColumn = "sourceId", entityColumn = "id") val source: SourceEntity?,
    @Relation(parentColumn = "eventId", entityColumn = "id") val event: EventEntity?,
)
