package com.news360.app.di

import android.content.Context
import androidx.room.Room
import com.news360.app.data.local.ALL_MIGRATIONS
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.CategoryDao
import com.news360.app.data.local.DownloadDao
import com.news360.app.data.local.EventDao
import com.news360.app.data.local.NewsDatabase
import com.news360.app.data.local.RefreshDao
import com.news360.app.data.local.SavedDao
import com.news360.app.data.local.SourceDao
import com.news360.app.data.local.SummaryDao
import com.news360.app.data.remote.FeedApi
import com.news360.app.data.remote.LlmApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides @Singleton
    fun database(@ApplicationContext ctx: Context): NewsDatabase =
        Room.databaseBuilder(ctx, NewsDatabase::class.java, NewsDatabase.NAME)
            .addMigrations(*ALL_MIGRATIONS)
            .build()

    @Provides fun sourceDao(db: NewsDatabase): SourceDao = db.sourceDao()
    @Provides fun categoryDao(db: NewsDatabase): CategoryDao = db.categoryDao()
    @Provides fun articleDao(db: NewsDatabase): ArticleDao = db.articleDao()
    @Provides fun eventDao(db: NewsDatabase): EventDao = db.eventDao()
    @Provides fun summaryDao(db: NewsDatabase): SummaryDao = db.summaryDao()
    @Provides fun savedDao(db: NewsDatabase): SavedDao = db.savedDao()
    @Provides fun downloadDao(db: NewsDatabase): DownloadDao = db.downloadDao()
    @Provides fun refreshDao(db: NewsDatabase): RefreshDao = db.refreshDao()

    @Provides @Singleton
    fun json(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Provides @Singleton
    fun okHttp(@ApplicationContext ctx: Context): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)   // LLM calls can be slow; feeds return far sooner
            .callTimeout(90, TimeUnit.SECONDS)
            .cache(Cache(File(ctx.cacheDir, "http"), 20L * 1024 * 1024))
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", "NEWS360/1.0 (Android; news reader)")
                        .build()
                )
            }
            .build()

    @Provides @Singleton
    fun retrofit(client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl("https://localhost/") // placeholder: every call uses @Url
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides @Singleton fun feedApi(r: Retrofit): FeedApi = r.create(FeedApi::class.java)
    @Provides @Singleton fun llmApi(r: Retrofit): LlmApi = r.create(LlmApi::class.java)

    @Provides @Singleton
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
