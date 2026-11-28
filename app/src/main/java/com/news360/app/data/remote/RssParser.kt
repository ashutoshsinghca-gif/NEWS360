package com.news360.app.data.remote

import android.util.Xml
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import org.xmlpull.v1.XmlPullParser

data class ParsedItem(
    val title: String,
    val link: String,
    val description: String?,
    val content: String?,
    val imageUrl: String?,
    val publishedAt: Long?,
)

/** Tolerant RSS 2.0 / RSS 1.0 (RDF) / Atom parser built on the platform pull parser (no extra dependency). */
object RssParser {

    private class Builder {
        var title: String? = null
        var link: String? = null
        var description: String? = null
        var content: String? = null
        var image: String? = null
        var date: Long? = null
        var updated: Long? = null

        fun build(): ParsedItem? {
            val t = title?.trim().orEmpty()
            val l = link?.trim().orEmpty()
            if (t.isEmpty() || !l.startsWith("http")) return null
            return ParsedItem(
                title = t,
                link = l.replaceFirst("http://", "https://"),
                description = description?.takeIf { it.isNotBlank() },
                content = content?.takeIf { it.isNotBlank() },
                imageUrl = image?.trim()?.takeIf { it.startsWith("http") }?.replaceFirst("http://", "https://"),
                publishedAt = date ?: updated,
            )
        }
    }

    fun parse(input: InputStream): List<ParsedItem> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        val items = ArrayList<ParsedItem>()
        var current: Builder? = null
        var failure: Exception? = null
        try {
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    val name = parser.name.lowercase(Locale.ROOT)
                    val cur = current
                    if (name == "item" || name == "entry") {
                        current = Builder()
                    } else if (cur != null) {
                        readField(parser, name, cur)
                    }
                } else if (event == XmlPullParser.END_TAG) {
                    val name = parser.name.lowercase(Locale.ROOT)
                    if ((name == "item" || name == "entry") && current != null) {
                        current.build()?.let { items.add(it) }
                        current = null
                    }
                }
                event = parser.next()
            }
        } catch (e: Exception) {
            failure = e // keep whatever was parsed before the error
        }
        if (items.isEmpty()) {
            throw FeedFormatException(
                if (failure != null) "Not a valid RSS/Atom feed (${failure.message?.take(60)})" else "Feed contains no readable items",
                failure,
            )
        }
        return items
    }

    private fun readField(p: XmlPullParser, name: String, b: Builder) {
        when (name) {
            "title" -> b.title = readText(p)
            "link" -> {
                val href = p.getAttributeValue(null, "href")
                if (href != null) {
                    val rel = p.getAttributeValue(null, "rel")
                    if (rel == null || rel == "alternate") b.link = href
                } else {
                    b.link = readText(p)
                }
            }
            "description", "summary" -> if (b.description == null) b.description = readText(p)
            "content:encoded", "content" -> b.content = readText(p)
            "pubdate", "published", "dc:date" -> b.date = parseDate(readText(p))
            "updated" -> b.updated = parseDate(readText(p))
            "enclosure" -> {
                val type = p.getAttributeValue(null, "type").orEmpty()
                val url = p.getAttributeValue(null, "url")
                if (url != null && (type.startsWith("image") || isImageUrl(url)) && b.image == null) b.image = url
            }
            "media:content", "media:thumbnail" -> {
                val url = p.getAttributeValue(null, "url")
                val medium = p.getAttributeValue(null, "medium").orEmpty()
                val type = p.getAttributeValue(null, "type").orEmpty()
                val ok = name == "media:thumbnail" || medium == "image" || type.startsWith("image") || isImageUrl(url.orEmpty())
                if (url != null && ok && b.image == null) b.image = url
            }
        }
    }

    private fun isImageUrl(url: String): Boolean {
        val path = url.substringBefore('?').lowercase(Locale.ROOT)
        return path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") || path.endsWith(".webp")
    }

    /** Reads text up to the matching end tag (flattening any child markup). */
    private fun readText(p: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (p.next()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> sb.append(p.text)
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return sb.toString().trim()
            }
        }
        return sb.toString().trim()
    }

    private val patterns = listOf(
        "EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz", "EEE, d MMM yyyy HH:mm:ss Z",
        "EEE, d MMM yyyy HH:mm:ss zzz", "dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm Z",
        "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd",
    )

    fun parseDate(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        for (p in patterns) {
            try {
                val f = SimpleDateFormat(p, Locale.ENGLISH)
                f.timeZone = TimeZone.getTimeZone("UTC")
                f.isLenient = false
                return f.parse(s)?.time ?: continue
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return null
    }
}
