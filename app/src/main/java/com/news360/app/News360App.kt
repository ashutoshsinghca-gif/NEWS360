package com.news360.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.repo.Notifier
import com.news360.app.data.repo.SourceRepository
import com.news360.app.work.RefreshScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltAndroidApp
class News360App : Application(), Configuration.Provider, ImageLoaderFactory {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var prefs: PreferencesRepository
    @Inject lateinit var sources: SourceRepository
    @Inject lateinit var notifier: Notifier
    @Inject lateinit var appScope: CoroutineScope

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        notifier.createChannel()
        appScope.launch {
            sources.syncCatalog()
            // Re-schedule background refresh whenever interval / Wi-Fi-only changes.
            prefs.flow.map { it.refreshIntervalMin to it.wifiOnly }.distinctUntilChanged().collect { (min, wifi) ->
                RefreshScheduler.schedule(this@News360App, min, wifi)
            }
        }
    }

    /** Small memory footprint + bounded disk cache for smooth swiping. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.15).build() }
            .diskCache { DiskCache.Builder().directory(cacheDir.resolve("images")).maxSizeBytes(100L * 1024 * 1024).build() }
            .crossfade(true)
            .build()
}
