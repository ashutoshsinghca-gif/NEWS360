package com.news360.app.data.repo

import com.news360.app.core.ExtractiveSummarizer
import com.news360.app.core.limitWords
import com.news360.app.core.userMessage
import com.news360.app.data.local.ArticleDao
import com.news360.app.data.local.ArticleEntity
import com.news360.app.data.local.SummaryDao
import com.news360.app.data.local.SummaryEntity
import com.news360.app.data.prefs.PreferencesRepository
import com.news360.app.data.prefs.SecretStore
import com.news360.app.data.prefs.UserPreference
import com.news360.app.data.remote.ChatMessage
import com.news360.app.data.remote.ChatRequest
import com.news360.app.data.remote.LlmApi
import com.news360.app.data.remote.LlmSummary
import com.news360.app.data.remote.LlmTranslation
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.Json

/**
 * Produces the 60-word card summary and ~150-word expanded summary.
 *  - With an AI endpoint configured: asks the LLM to summarise ONLY the supplied headline + publisher excerpt.
 *  - Otherwise (or on failure): falls back to the publisher's own excerpt, trimmed. That is labelled "not AI".
 * Missing information is never invented; a [SummaryEntity.limitation] note is stored when material is thin.
 */
@Singleton
class SummaryRepository @Inject constructor(
    private val articleDao: ArticleDao,
    private val summaryDao: SummaryDao,
    private val llm: LlmApi,
    private val prefs: PreferencesRepository,
    private val secrets: SecretStore,
    private val json: Json,
) {
    private val gate = Semaphore(2)
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    suspend fun ensure(articleId: String, useAi: Boolean = true, force: Boolean = false) {
        if (!inFlight.add(articleId)) return
        try {
            gate.withPermit { doEnsure(articleId, useAi, force) }
        } finally {
            inFlight.remove(articleId)
        }
    }

    private suspend fun doEnsure(articleId: String, useAi: Boolean, force: Boolean) {
        val item = articleDao.get(articleId) ?: return
        val a = item.article
        val existing = summaryDao.get(articleId)
        val p = prefs.current()
        val aiOn = useAi && p.aiConfigured
        if (existing != null && !force) {
            if (existing.isAi) return
            if (!aiOn || existing.aiAttempted) return
        }

        var ai: LlmSummary? = null
        var error: String? = null
        if (aiOn) {
            try {
                ai = callSummary(p, a, item.source?.name ?: "Unknown publisher")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.userMessage()
            }
        }

        val thin = a.snippet.length < 200
        val now = System.currentTimeMillis()
        val entity = if (ai != null && ai.short.isNotBlank()) {
            SummaryEntity(
                articleId = articleId,
                shortText = limitWords(ai.short, 60),
                longText = limitWords(ai.long.ifBlank { ai.short }, 170),
                keyFacts = ai.facts.filter { it.isNotBlank() }.take(6).joinToString("\n"),
                background = ai.background?.takeIf { it.isNotBlank() && !it.equals("null", true) },
                isAi = true,
                model = p.aiModel,
                limitation = limitation(thin, ai.limitation, null),
                aiAttempted = true,
                createdAt = now,
            )
        } else {
            SummaryEntity(
                articleId = articleId,
                shortText = ExtractiveSummarizer.summarize(a.snippet, 60),
                longText = ExtractiveSummarizer.summarize(a.snippet, 150),
                keyFacts = ExtractiveSummarizer.facts(a.snippet).joinToString("\n"),
                background = null,
                isAi = false,
                model = null,
                limitation = limitation(thin || a.snippet.isEmpty(), null, error),
                aiAttempted = aiOn,
                createdAt = now,
                translatedLang = existing?.translatedLang,
                translatedTitle = existing?.translatedTitle,
                translatedShort = existing?.translatedShort,
            )
        }
        summaryDao.upsert(entity)
    }

    private fun limitation(thin: Boolean, fromModel: String?, aiError: String?): String? {
        val parts = mutableListOf<String>()
        if (thin) {
            parts += "The publisher supplied only a headline and a brief excerpt, so this summary is limited to that. Open the original article for full details."
        }
        if (!fromModel.isNullOrBlank() && !fromModel.equals("null", true) && !thin) parts += fromModel.trim()
        if (aiError != null) parts += "AI summary unavailable ($aiError); showing the publisher's excerpt instead."
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    private fun endpoint(p: UserPreference): String = p.aiBaseUrl.trim().trimEnd('/') + "/chat/completions"
    private fun auth(): String = "Bearer " + secrets.aiKey.ifBlank { "none" }

    private suspend fun callSummary(p: UserPreference, a: ArticleEntity, publisher: String): LlmSummary {
        val system = """You summarise news for a mobile reader. Use ONLY the headline and excerpt provided.
Never add facts, numbers, names or context that are not in the supplied text. If the text is too thin, say so in "limitation".
Reply with a single JSON object and nothing else, with keys:
"short": string, at most 60 words;
"long": string, about 150 words (fewer if the material is thin);
"facts": array of up to 5 short strings, each a fact or figure stated in the text (empty if none);
"background": string with context ONLY if the text states it, otherwise null;
"limitation": string describing what is missing, otherwise null.
Write in the same language as the headline."""
        val user = "Publisher: $publisher\nHeadline: ${a.title}\nExcerpt: ${a.snippet.ifBlank { "(none provided)" }}"
        val reply = chat(p, system, user)
        return json.decodeFromString(LlmSummary.serializer(), extractJson(reply))
    }

    /** Translates headline + card summary into [lang] ("en"/"hi"…). Returns an error message or null on success. */
    suspend fun translate(articleId: String, lang: String): String? {
        val p = prefs.current()
        if (!p.aiConfigured) return "Translation needs an AI endpoint — set one up in Settings."
        ensure(articleId, useAi = false)
        val item = articleDao.get(articleId) ?: return "Article not found"
        val s = item.summary ?: return "Summary not ready"
        return try {
            val system = """Translate the news headline and summary into ${langName(lang)}. Translate faithfully; do not add or remove information.
Reply with one JSON object only: {"title": string, "short": string}."""
            val reply = chat(p, system, "Headline: ${item.article.title}\nSummary: ${s.shortText}")
            val t = json.decodeFromString(LlmTranslation.serializer(), extractJson(reply))
            summaryDao.upsert(s.copy(translatedLang = lang, translatedTitle = t.title, translatedShort = t.short))
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Translation failed: ${e.userMessage()}"
        }
    }

    private suspend fun chat(p: UserPreference, system: String, user: String): String {
        val resp = llm.chat(
            url = endpoint(p), auth = auth(),
            body = ChatRequest(p.aiModel, listOf(ChatMessage("system", system), ChatMessage("user", user))),
        )
        return resp.choices.firstOrNull()?.message?.content ?: error("Empty AI response")
    }

    private fun extractJson(text: String): String {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        require(start >= 0 && end > start) { "AI reply was not JSON" }
        return text.substring(start, end + 1)
    }

    private fun langName(code: String): String {
        val n = com.news360.app.data.catalog.Languages.nameOf(code)
        return if (n.contains("(")) n.substringAfter("(").trimEnd(')') else n
    }
}
