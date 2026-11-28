package com.news360.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "news360_prefs")

/** Everything the user can configure (the "UserPreference" entity of the data model). */
data class UserPreference(
    val theme: String = "system",              // system | light | dark
    val fontScale: Float = 1f,
    val showImages: Boolean = true,
    val swipeSensitivity: Float = 0.5f,        // 0 = needs a long drag, 1 = flicks easily
    val refreshIntervalMin: Int = 30,          // 15 | 30 | 60 | 180
    val wifiOnly: Boolean = false,
    val mobileDataMode: String = "full",       // full | lite (no image downloads on mobile data)
    val defaultLanguage: String = "en",
    val preferredCountries: Set<String> = emptySet(),
    val preferredSources: Set<String> = emptySet(),
    val preferredLanguages: Set<String> = emptySet(),
    val excludedTopics: Set<String> = emptySet(),
    val breakingMode: String = "indicator",    // indicator | notify | off
    val sort: String = "newest",               // newest | coverage | breaking
    val autoDeleteDays: Int = 0,               // 0 = never
    val autoDownloadBookmarks: Boolean = true,
    val lastRefreshAt: Long = 0L,
    val lastViewedArticleId: String? = null,
    val lastFilter: String? = null,
    val aiBaseUrl: String = "",
    val aiModel: String = "",
) {
    val aiConfigured: Boolean get() = aiBaseUrl.isNotBlank() && aiModel.isNotBlank()
}

object Keys {
    val THEME = stringPreferencesKey("theme")
    val FONT_SCALE = floatPreferencesKey("font_scale")
    val SHOW_IMAGES = booleanPreferencesKey("show_images")
    val SWIPE = floatPreferencesKey("swipe_sensitivity")
    val REFRESH_MIN = intPreferencesKey("refresh_min")
    val WIFI_ONLY = booleanPreferencesKey("wifi_only")
    val MOBILE_MODE = stringPreferencesKey("mobile_mode")
    val DEFAULT_LANG = stringPreferencesKey("default_lang")
    val COUNTRIES = stringSetPreferencesKey("pref_countries")
    val SOURCES = stringSetPreferencesKey("pref_sources")
    val LANGS = stringSetPreferencesKey("pref_langs")
    val EXCLUDED = stringSetPreferencesKey("excluded_topics")
    val BREAKING = stringPreferencesKey("breaking_mode")
    val SORT = stringPreferencesKey("sort")
    val AUTO_DELETE = intPreferencesKey("auto_delete_days")
    val AUTO_DL_BOOKMARKS = booleanPreferencesKey("auto_dl_bookmarks")
    val LAST_REFRESH = longPreferencesKey("last_refresh")
    val LAST_ARTICLE = stringPreferencesKey("last_article")
    val LAST_FILTER = stringPreferencesKey("last_filter")
    val AI_URL = stringPreferencesKey("ai_url")
    val AI_MODEL = stringPreferencesKey("ai_model")
}

private fun Preferences.toModel(): UserPreference {
    val d = UserPreference()
    return UserPreference(
        theme = this[Keys.THEME] ?: d.theme,
        fontScale = this[Keys.FONT_SCALE] ?: d.fontScale,
        showImages = this[Keys.SHOW_IMAGES] ?: d.showImages,
        swipeSensitivity = this[Keys.SWIPE] ?: d.swipeSensitivity,
        refreshIntervalMin = this[Keys.REFRESH_MIN] ?: d.refreshIntervalMin,
        wifiOnly = this[Keys.WIFI_ONLY] ?: d.wifiOnly,
        mobileDataMode = this[Keys.MOBILE_MODE] ?: d.mobileDataMode,
        defaultLanguage = this[Keys.DEFAULT_LANG] ?: d.defaultLanguage,
        preferredCountries = this[Keys.COUNTRIES] ?: emptySet(),
        preferredSources = this[Keys.SOURCES] ?: emptySet(),
        preferredLanguages = this[Keys.LANGS] ?: emptySet(),
        excludedTopics = this[Keys.EXCLUDED] ?: emptySet(),
        breakingMode = this[Keys.BREAKING] ?: d.breakingMode,
        sort = this[Keys.SORT] ?: d.sort,
        autoDeleteDays = this[Keys.AUTO_DELETE] ?: d.autoDeleteDays,
        autoDownloadBookmarks = this[Keys.AUTO_DL_BOOKMARKS] ?: d.autoDownloadBookmarks,
        lastRefreshAt = this[Keys.LAST_REFRESH] ?: d.lastRefreshAt,
        lastViewedArticleId = this[Keys.LAST_ARTICLE],
        lastFilter = this[Keys.LAST_FILTER],
        aiBaseUrl = this[Keys.AI_URL] ?: d.aiBaseUrl,
        aiModel = this[Keys.AI_MODEL] ?: d.aiModel,
    )
}

@Singleton
class PreferencesRepository @Inject constructor(@ApplicationContext private val ctx: Context) {
    val flow: Flow<UserPreference> = ctx.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toModel() }

    suspend fun current(): UserPreference = flow.first()

    suspend fun edit(block: (MutablePreferences) -> Unit) {
        ctx.dataStore.edit { block(it) }
    }
}

/**
 * Holds the AI endpoint API key in EncryptedSharedPreferences (Android Keystore-backed AES-256).
 * The key is entered by the user at runtime — nothing is hard-coded in the APK.
 */
@Singleton
class SecretStore @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val prefs: SharedPreferences? by lazy {
        try {
            val master = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
            EncryptedSharedPreferences.create(
                ctx, "news360_secrets", master,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (e: Exception) {
            null
        }
    }

    val available: Boolean get() = prefs != null

    var aiKey: String
        get() = prefs?.getString("ai_key", "").orEmpty()
        set(value) {
            prefs?.edit()?.putString("ai_key", value)?.apply()
        }
}
