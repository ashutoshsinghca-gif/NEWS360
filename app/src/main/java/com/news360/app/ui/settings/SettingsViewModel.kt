package com.news360.app.ui.settings

import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.news360.app.data.local.CategoryDao
import com.news360.app.data.local.CategoryEntity
import com.news360.app.data.local.SourceDao
import com.news360.app.data.local.SourceEntity
import com.news360.app.data.prefs.Keys
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.SecretStore
import com.news360.app.data.prefs.UserPreference
import com.news360.app.data.repo.DownloadRepository
import com.news360.app.data.repo.NewsRepository
import com.news360.app.data.repo.RefreshController
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefsRepo: PreferencesRepository,
    private val secrets: SecretStore,
    private val downloads: DownloadRepository,
    private val refresher: RefreshController,
    private val news: NewsRepository,
    private val sourceDao: SourceDao,
    private val categoryDao: CategoryDao,
) : ViewModel() {

    val prefs: StateFlow<UserPreference> =
        prefsRepo.flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreference())

    val sources: StateFlow<List<SourceEntity>> =
        sourceDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> =
        categoryDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Transient result text for the "Test connection" button and AI save. */
    val toast = MutableStateFlow<String?>(null)
    val testing = MutableStateFlow<String?>(null)

    val aiKeyStored: Boolean get() = secrets.aiKey.isNotBlank()
    val secureStorageAvailable: Boolean get() = secrets.available

    fun <T> set(key: Preferences.Key<T>, value: T) {
        viewModelScope.launch { prefsRepo.edit { it[key] = value } }
    }

    fun toggleInSet(key: Preferences.Key<Set<String>>, value: String) {
        viewModelScope.launch {
            prefsRepo.edit { p ->
                val cur = p[key] ?: emptySet()
                p[key] = if (value in cur) cur - value else cur + value
            }
        }
    }

    fun addExcluded(topic: String) {
        val t = topic.trim()
        if (t.isNotEmpty()) viewModelScope.launch { prefsRepo.edit { p -> p[Keys.EXCLUDED] = (p[Keys.EXCLUDED] ?: emptySet()) + t } }
    }

    fun saveAi(baseUrl: String, model: String, apiKey: String?) {
        viewModelScope.launch {
            prefsRepo.edit {
                it[Keys.AI_URL] = baseUrl.trim()
                it[Keys.AI_MODEL] = model.trim()
            }
            if (apiKey != null) secrets.aiKey = apiKey.trim()
            toast.value = if (baseUrl.isBlank() || model.isBlank()) "AI summaries disabled (endpoint and model are required)" else "AI endpoint saved"
        }
    }

    fun refreshNow() = refresher.refresh(manual = true)

    fun deleteAllDownloads() {
        viewModelScope.launch {
            downloads.deleteAll()
            toast.value = "All downloads deleted"
        }
    }

    // ---- sources ----
    fun setSourceEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch { sourceDao.setEnabled(id, enabled) }
    }

    fun saveSource(s: SourceEntity) {
        viewModelScope.launch { sourceDao.upsert(s) }
    }

    fun addCustomSource(name: String, url: String, language: String) {
        viewModelScope.launch {
            val host = runCatching { java.net.URI(url).host }.getOrNull().orEmpty()
            sourceDao.upsert(
                SourceEntity(
                    id = "custom_" + UUID.randomUUID().toString().take(8), name = name.trim(),
                    groupName = "Custom", country = "INT", language = language, feedUrl = url.trim(),
                    homepage = host, defaultCategory = "top", enabled = true, custom = true,
                )
            )
        }
    }

    fun deleteCustomSource(id: String) {
        viewModelScope.launch { sourceDao.deleteCustom(id) }
    }

    fun saveAndTest(s: SourceEntity) {
        viewModelScope.launch {
            sourceDao.upsert(s)
            testing.value = s.id
            toast.value = try {
                news.refreshOne(s.id)
            } catch (e: Exception) {
                "Failed: ${e.message}"
            }
            testing.value = null
        }
    }

    fun testSource(id: String) {
        viewModelScope.launch {
            testing.value = id
            toast.value = try {
                news.refreshOne(id)
            } catch (e: Exception) {
                "Failed: ${e.message}"
            }
            testing.value = null
        }
    }

    fun setCategoryEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch { categoryDao.setEnabled(id, enabled) }
    }

    fun setAllCategories(enabled: Boolean) {
        viewModelScope.launch { categories.value.forEach { categoryDao.setEnabled(it.id, enabled) } }
    }

    fun consumeToast() {
        toast.value = null
    }
}
