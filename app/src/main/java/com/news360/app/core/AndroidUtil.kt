package com.news360.app.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.text.HtmlCompat
import com.news360.app.data.local.ArticleItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val IMG_TAG = Regex("<img[^>]+src=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
private val WS = Regex("\\s+")
private val dateFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM, HH:mm")

fun stripHtml(html: String): String =
    HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
        .replace('￼', ' ').replace(' ', ' ').replace(WS, " ").trim()

fun firstImage(html: String?): String? =
    html?.let { IMG_TAG.find(it)?.groupValues?.get(1) }?.takeIf { it.startsWith("http") }

fun formatTime(ts: Long, now: Long = System.currentTimeMillis()): String {
    val diff = now - ts
    return when {
        diff < 0 -> "Just now"
        diff < 60_000 -> "Just now"
        diff < 3_600_000 -> "${diff / 60_000} min ago"
        diff < 86_400_000 -> "${diff / 3_600_000} h ago"
        else -> dateFmt.format(Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()))
    }
}

fun formatDateTime(ts: Long): String =
    DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm").format(Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()))

fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

fun shareArticle(ctx: Context, item: ArticleItem) {
    val a = item.article
    val text = "${a.title}\n${a.url}\n— ${item.source?.name ?: "News"} via NEWS360"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, a.title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(send, "Share news").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun Throwable.userMessage(): String = when (this) {
    is java.net.UnknownHostException -> "Cannot reach server (no internet or bad host)"
    is java.net.SocketTimeoutException -> "Connection timed out"
    is javax.net.ssl.SSLException -> "Secure connection failed"
    is java.io.IOException -> message?.take(120) ?: "Network error"
    else -> message?.take(120) ?: javaClass.simpleName
}
