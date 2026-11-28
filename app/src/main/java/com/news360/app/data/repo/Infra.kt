package com.news360.app.data.repo

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.news360.app.MainActivity
import com.news360.app.data.local.ArticleEntity
import com.news360.app.data.local.CategoryDao
import com.news360.app.data.local.SourceDao
import com.news360.app.data.catalog.CategoryCatalog
import com.news360.app.data.catalog.SourceCatalog
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class NetState { NONE, UNMETERED, METERED }

@Singleton
class NetworkChecker @Inject constructor(@ApplicationContext private val ctx: Context) {
    fun state(): NetState {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return NetState.NONE
        val net = cm.activeNetwork ?: return NetState.NONE
        val caps = cm.getNetworkCapabilities(net) ?: return NetState.NONE
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return NetState.NONE
        return if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) NetState.UNMETERED else NetState.METERED
    }
}

@Singleton
class Notifier @Inject constructor(@ApplicationContext private val ctx: Context) {
    companion object {
        const val CHANNEL = "breaking"
    }

    fun createChannel() {
        val ch = NotificationChannel(CHANNEL, "Breaking news", NotificationManager.IMPORTANCE_DEFAULT)
        ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
    }

    fun notifyBreaking(articles: List<ArticleEntity>) {
        if (articles.isEmpty()) return
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        for (a in articles.take(3)) {
            val intent = Intent(ctx, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_ARTICLE_ID, a.id)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                ctx, a.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Breaking")
                .setContentText(a.title)
                .setStyle(NotificationCompat.BigTextStyle().bigText(a.title))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(ctx).notify(a.id.hashCode(), n)
        }
    }
}

@Singleton
class SourceRepository @Inject constructor(
    private val sourceDao: SourceDao,
    private val categoryDao: CategoryDao,
) {
    /** Seeds catalogue sources/categories that are not in the DB yet; never overwrites user edits. */
    suspend fun syncCatalog() {
        sourceDao.insertIgnore(SourceCatalog.sources)
        categoryDao.insertIgnore(CategoryCatalog.seed())
    }
}
