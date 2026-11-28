package com.news360.app

import com.news360.app.core.Breaking
import com.news360.app.core.ExtractiveSummarizer
import com.news360.app.core.Grouping
import com.news360.app.core.limitWords
import com.news360.app.core.wordCount
import com.news360.app.data.catalog.CategoryCatalog
import com.news360.app.data.catalog.SourceCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreTest {

    @Test fun limitWords_cuts_and_marks() {
        val text = (1..100).joinToString(" ") { "w$it" }
        val out = limitWords(text, 60)
        assertEquals(60, wordCount(out.removeSuffix("…")))
        assertTrue(out.endsWith("…"))
        assertEquals("short text", limitWords("short text", 60))
    }

    @Test fun extractive_summary_respects_limit_and_sentences() {
        val text = "First sentence has five words. Second sentence is here too. " + "Filler word ".repeat(80) + "."
        val s = ExtractiveSummarizer.summarize(text, 20)
        assertTrue(wordCount(s) <= 20)
        assertTrue(s.startsWith("First sentence"))
        assertEquals("", ExtractiveSummarizer.summarize("   ", 60))
    }

    @Test fun facts_only_include_sentences_with_figures() {
        val facts = ExtractiveSummarizer.facts("Markets rose. The index gained 2.5 percent to 74,000. Analysts were upbeat.")
        assertEquals(1, facts.size)
        assertTrue(facts[0].contains("74,000"))
    }

    @Test fun same_story_from_two_publishers_is_grouped() {
        val a = Grouping.tokens("RBI keeps repo rate unchanged at 6.5 percent in policy review").toSet()
        val b = Grouping.tokens("RBI policy: repo rate unchanged at 6.5 percent, governor says").toSet()
        val shared = a.intersect(b).size
        val jac = shared.toDouble() / (a.size + b.size - shared)
        assertTrue(Grouping.isSameStory(shared, jac))
    }

    @Test fun different_stories_are_not_grouped() {
        val a = Grouping.tokens("RBI keeps repo rate unchanged at 6.5 percent").toSet()
        val b = Grouping.tokens("India beat Australia in thrilling Test match at Perth").toSet()
        val shared = a.intersect(b).size
        val jac = shared.toDouble() / (a.size + b.size - shared)
        assertFalse(Grouping.isSameStory(shared, jac))
    }

    @Test fun breaking_hint_detects_wording() {
        assertTrue(Breaking.hint("BREAKING: Earthquake hits coast"))
        assertFalse(Breaking.hint("Breakingfast recipes for busy mornings"))
    }

    @Test fun classifier_uses_keywords_then_default() {
        assertEquals("cricket", CategoryCatalog.classify("India win T20 as Kohli hits fifty", "The wicket fell late", "india"))
        assertEquals("world", CategoryCatalog.classify("Quiet day in the capital", "", "world"))
    }

    @Test fun catalogue_has_unique_ids_and_https_feeds() {
        val ids = SourceCatalog.sources.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        SourceCatalog.sources.filter { it.feedUrl.isNotEmpty() }.forEach {
            assertTrue("${it.id} must use https", it.feedUrl.startsWith("https://"))
        }
        assertEquals(25, CategoryCatalog.all.size)
    }
}
