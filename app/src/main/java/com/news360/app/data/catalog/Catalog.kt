package com.news360.app.data.catalog

import com.news360.app.data.local.CategoryEntity
import com.news360.app.data.local.SourceEntity

object CategoryCatalog {
    data class Def(val id: String, val name: String, val keywords: List<String>)

    val all: List<Def> = listOf(
        Def("top", "Top Stories", emptyList()),
        Def("india", "India", emptyList()),
        Def("world", "World", emptyList()),
        Def("politics", "Politics", listOf("election", "elections", "parliament", "lok sabha", "rajya sabha", "minister", "bjp", "congress", "senate", "prime minister", "mla", "voters", "campaign", "cabinet", "opposition", "चुनाव", "संसद", "मंत्री", "सरकार")),
        Def("business", "Business", listOf("company", "companies", "earnings", "profit", "revenue", "merger", "acquisition", "ipo", "shares", "ceo", "corporate", "व्यापार", "कंपनी")),
        Def("economy", "Economy", listOf("gdp", "inflation", "rbi", "economy", "economic", "fiscal", "trade deficit", "exports", "imports", "tariff", "tariffs", "budget", "unemployment", "अर्थव्यवस्था")),
        Def("stocks", "Stock Markets", listOf("sensex", "nifty", "stock market", "stocks", "bse", "nse", "equity", "dow jones", "nasdaq", "s&p 500", "bull run", "शेयर बाजार", "सेंसेक्स", "निफ्टी")),
        Def("banking", "Banking and Finance", listOf("bank", "banks", "banking", "loan", "loans", "interest rate", "interest rates", "sebi", "mutual fund", "mutual funds", "insurance", "credit", "npa", "fintech", "बैंक")),
        Def("tech", "Technology", listOf("smartphone", "software", "app", "apps", "cyber", "chip", "chips", "semiconductor", "iphone", "android", "google", "microsoft", "apple", "meta", "tech", "5g", "gadget", "टेक्नोलॉजी")),
        Def("ai", "Artificial Intelligence", listOf("ai", "artificial intelligence", "chatgpt", "openai", "llm", "machine learning", "generative", "anthropic", "gemini", "deepfake", "neural", "एआई")),
        Def("science", "Science", listOf("scientists", "research", "study", "nasa", "isro", "space", "physics", "astronomy", "quantum", "species", "vaccine", "satellite", "विज्ञान", "इसरो")),
        Def("startups", "Startups", listOf("startup", "startups", "funding round", "series a", "series b", "venture capital", "unicorn", "founder", "seed funding", "स्टार्टअप")),
        Def("defence", "Defence", listOf("army", "navy", "air force", "military", "missile", "defence", "defense", "drdo", "soldiers", "border", "fighter jet", "सेना", "रक्षा")),
        Def("geopolitics", "Geopolitics", listOf("geopolitical", "sanctions", "nato", "ukraine", "russia", "china", "taiwan", "gaza", "israel", "iran", "middle east", "war", "ceasefire", "युद्ध")),
        Def("intl", "International Relations", listOf("diplomatic", "diplomacy", "ambassador", "bilateral", "summit", "foreign minister", "united nations", "treaty", "g20", "brics", "quad", "foreign policy", "कूटनीति")),
        Def("sports", "Sports", listOf("football", "tennis", "olympic", "olympics", "hockey", "badminton", "fifa", "formula 1", "nba", "match", "tournament", "athlete", "खेल")),
        Def("cricket", "Cricket", listOf("cricket", "ipl", "bcci", "test match", "odi", "t20", "wicket", "batter", "bowler", "kohli", "rohit sharma", "क्रिकेट")),
        Def("entertainment", "Entertainment", listOf("bollywood", "film", "movie", "actor", "actress", "box office", "netflix", "trailer", "singer", "ott", "web series", "फिल्म", "अभिनेता")),
        Def("lifestyle", "Lifestyle", listOf("fashion", "travel", "recipe", "food", "wellness", "fitness", "relationship", "home decor", "festival", "लाइफस्टाइल")),
        Def("health", "Health", listOf("health", "hospital", "disease", "cancer", "doctors", "medical", "covid", "diabetes", "who", "patients", "drug", "स्वास्थ्य", "अस्पताल")),
        Def("environment", "Environment", listOf("climate", "pollution", "emissions", "wildlife", "forest", "carbon", "renewable", "global warming", "biodiversity", "flood", "monsoon", "पर्यावरण", "प्रदूषण")),
        Def("auto", "Automotive", listOf("car", "cars", "suv", "electric vehicle", "ev", "evs", "motorcycle", "tesla", "maruti", "tata motors", "mahindra", "automobile", "ऑटो")),
        Def("education", "Education", listOf("school", "schools", "university", "students", "exam", "exams", "neet", "jee", "cbse", "admission", "college", "शिक्षा", "परीक्षा")),
        Def("realestate", "Real Estate", listOf("real estate", "housing", "property", "apartment", "rera", "home loan", "realty", "construction", "रियल एस्टेट")),
        Def("personalfinance", "Personal Finance", listOf("income tax", "itr", "tax saving", "ppf", "epf", "sip", "savings", "retirement", "credit score", "investment tips", "fixed deposit")),
    )

    private val names = all.associate { it.id to it.name }
    fun nameOf(id: String): String = names[id] ?: id

    fun seed(): List<CategoryEntity> =
        all.mapIndexed { i, d -> CategoryEntity(id = d.id, name = d.name, enabled = true, sortOrder = i) }

    private val splitter = Regex("[^\\p{L}\\p{M}\\p{N}&]+")
    private val scored = all.filter { it.keywords.isNotEmpty() }
        .map { d -> d.id to d.keywords.map { " ${it.lowercase()} " } }

    /** Keyword classifier: a title hit scores 3, an excerpt hit scores 1. Falls back to the source default. */
    fun classify(title: String, text: String, defaultCategory: String): String {
        val t = " " + title.lowercase().split(splitter).joinToString(" ") + " "
        val b = " " + text.lowercase().split(splitter).joinToString(" ") + " "
        var best = defaultCategory
        var bestScore = 1 // needs score >= 2 to override the default
        for ((id, kws) in scored) {
            var s = 0
            for (k in kws) {
                if (t.contains(k)) s += 3
                if (b.contains(k)) s += 1
            }
            if (s > bestScore) {
                bestScore = s
                best = id
            }
        }
        return best
    }
}

object Countries {
    private val names = mapOf(
        "IN" to "India", "US" to "United States", "GB" to "United Kingdom", "QA" to "Qatar",
        "DE" to "Germany", "FR" to "France", "JP" to "Japan", "HK" to "Hong Kong", "INT" to "International",
    )
    fun nameOf(code: String): String = names[code] ?: code
    val all: List<Pair<String, String>> get() = names.entries.map { it.key to it.value }
}

/** Content languages. Add more by flipping [supported] and adding feeds; no other code change is required. */
object Languages {
    data class Lang(val code: String, val name: String, val supported: Boolean)

    val all = listOf(
        Lang("en", "English", true), Lang("hi", "हिन्दी (Hindi)", true),
        Lang("ta", "தமிழ் (Tamil)", false), Lang("te", "తెలుగు (Telugu)", false),
        Lang("bn", "বাংলা (Bengali)", false), Lang("mr", "मराठी (Marathi)", false),
        Lang("gu", "ગુજરાતી (Gujarati)", false), Lang("kn", "ಕನ್ನಡ (Kannada)", false),
        Lang("ml", "മലയാളം (Malayalam)", false), Lang("pa", "ਪੰਜਾਬੀ (Punjabi)", false),
    )
    val supported get() = all.filter { it.supported }
    fun nameOf(code: String): String = all.firstOrNull { it.code == code }?.name ?: code
}

/**
 * Source directory. Feed URLs were written from publisher documentation / memory WITHOUT network
 * verification — the Sources screen shows live connection status, and every URL is editable.
 * Sources with an empty feedUrl have no public RSS (wire services / paywalled): add a licensed feed URL.
 */
object SourceCatalog {
    const val G_IN_EN = "India – English"
    const val G_IN_HI = "India – Hindi"
    const val G_INTL = "International"
    const val G_TECH = "Technology & Science"

    private const val NO_FEED = "No public RSS feed. Needs a licensed/authorised feed — paste its URL here."
    private const val UNVERIFIED = "Feed URL not verified; edit it if status shows an error."

    private fun s(
        id: String, name: String, group: String, country: String, lang: String,
        feed: String, home: String, cat: String, note: String? = null,
    ) = SourceEntity(
        id = id, name = name, groupName = group, country = country, language = lang,
        feedUrl = feed, homepage = home, defaultCategory = cat,
        enabled = feed.isNotEmpty(), note = note,
    )

    val sources: List<SourceEntity> = listOf(
        // India – English
        s("the_hindu", "The Hindu", G_IN_EN, "IN", "en", "https://www.thehindu.com/news/national/feeder/default.rss", "thehindu.com", "india"),
        s("indian_express", "Indian Express", G_IN_EN, "IN", "en", "https://indianexpress.com/feed/", "indianexpress.com", "india"),
        s("hindustan_times", "Hindustan Times", G_IN_EN, "IN", "en", "https://www.hindustantimes.com/feeds/rss/india-news/rssfeed.xml", "hindustantimes.com", "india"),
        s("toi", "Times of India", G_IN_EN, "IN", "en", "https://timesofindia.indiatimes.com/rssfeedstopstories.cms", "timesofindia.indiatimes.com", "india"),
        s("economic_times", "Economic Times", G_IN_EN, "IN", "en", "https://economictimes.indiatimes.com/rssfeedstopstories.cms", "economictimes.indiatimes.com", "business"),
        s("business_standard", "Business Standard", G_IN_EN, "IN", "en", "https://www.business-standard.com/rss/home_page_top_stories.rss", "business-standard.com", "business"),
        s("mint", "Mint", G_IN_EN, "IN", "en", "https://www.livemint.com/rss/news", "livemint.com", "business"),
        s("financial_express", "Financial Express", G_IN_EN, "IN", "en", "https://www.financialexpress.com/feed/", "financialexpress.com", "business"),
        s("deccan_herald", "Deccan Herald", G_IN_EN, "IN", "en", "https://www.deccanherald.com/rss/national.rss", "deccanherald.com", "india", UNVERIFIED),
        s("telegraph_india", "Telegraph India", G_IN_EN, "IN", "en", "", "telegraphindia.com", "india", NO_FEED),
        s("tribune", "Tribune", G_IN_EN, "IN", "en", "", "tribuneindia.com", "india", NO_FEED),
        s("new_indian_express", "New Indian Express", G_IN_EN, "IN", "en", "https://www.newindianexpress.com/Nation/rssfeed/?id=170&getXmlFeed=true", "newindianexpress.com", "india", UNVERIFIED),
        s("ndtv", "NDTV", G_IN_EN, "IN", "en", "https://feeds.feedburner.com/ndtvnews-top-stories", "ndtv.com", "india"),
        s("india_today", "India Today", G_IN_EN, "IN", "en", "https://www.indiatoday.in/rss/1206578", "indiatoday.in", "india"),
        s("the_print", "The Print", G_IN_EN, "IN", "en", "https://theprint.in/feed/", "theprint.in", "politics"),
        s("the_wire", "The Wire", G_IN_EN, "IN", "en", "https://thewire.in/rss", "thewire.in", "politics"),
        s("moneycontrol", "Moneycontrol", G_IN_EN, "IN", "en", "https://www.moneycontrol.com/rss/latestnews.xml", "moneycontrol.com", "stocks"),
        s("cnbc_tv18", "CNBC-TV18", G_IN_EN, "IN", "en", "https://www.cnbctv18.com/commonfeeds/v1/cne/rss/latest.xml", "cnbctv18.com", "business", UNVERIFIED),
        s("news18", "News18", G_IN_EN, "IN", "en", "https://www.news18.com/rss/india.xml", "news18.com", "india"),
        s("ani", "ANI", G_IN_EN, "IN", "en", "", "aninews.in", "india", NO_FEED),
        s("pti", "PTI", G_IN_EN, "IN", "en", "", "ptinews.com", "india", NO_FEED),

        // India – Hindi
        s("dainik_jagran", "Dainik Jagran", G_IN_HI, "IN", "hi", "", "jagran.com", "india", NO_FEED),
        s("dainik_bhaskar", "Dainik Bhaskar", G_IN_HI, "IN", "hi", "https://www.bhaskar.com/rss-v1--category-1061.xml", "bhaskar.com", "india", UNVERIFIED),
        s("amar_ujala", "Amar Ujala", G_IN_HI, "IN", "hi", "https://www.amarujala.com/rss/breaking-news.xml", "amarujala.com", "india"),
        s("hindustan", "Hindustan", G_IN_HI, "IN", "hi", "", "livehindustan.com", "india", NO_FEED),
        s("rajasthan_patrika", "Rajasthan Patrika", G_IN_HI, "IN", "hi", "", "patrika.com", "india", NO_FEED),
        s("navbharat_times", "Navbharat Times", G_IN_HI, "IN", "hi", "https://navbharattimes.indiatimes.com/rssfeedstopstories.cms", "navbharattimes.indiatimes.com", "india"),
        s("jansatta", "Jansatta", G_IN_HI, "IN", "hi", "https://www.jansatta.com/feed/", "jansatta.com", "india"),
        s("prabhat_khabar", "Prabhat Khabar", G_IN_HI, "IN", "hi", "", "prabhatkhabar.com", "india", NO_FEED),
        s("bbc_hindi", "BBC Hindi", G_IN_HI, "GB", "hi", "https://feeds.bbci.co.uk/hindi/rss.xml", "bbc.com", "world"),
        s("ndtv_india", "NDTV India", G_IN_HI, "IN", "hi", "https://khabar.ndtv.com/rss", "khabar.ndtv.com", "india", UNVERIFIED),
        s("aaj_tak", "Aaj Tak", G_IN_HI, "IN", "hi", "https://www.aajtak.in/rssfeeds/?id=home", "aajtak.in", "india", UNVERIFIED),
        s("abp_news", "ABP News", G_IN_HI, "IN", "hi", "https://www.abplive.com/home/feed", "abplive.com", "india", UNVERIFIED),
        s("zee_news", "Zee News", G_IN_HI, "IN", "hi", "https://zeenews.india.com/hindi/india.xml", "zeenews.india.com", "india", UNVERIFIED),

        // International
        s("bbc", "BBC News", G_INTL, "GB", "en", "https://feeds.bbci.co.uk/news/rss.xml", "bbc.com", "world"),
        s("reuters", "Reuters", G_INTL, "INT", "en", "", "reuters.com", "world", NO_FEED),
        s("ap", "Associated Press", G_INTL, "US", "en", "", "apnews.com", "world", NO_FEED),
        s("al_jazeera", "Al Jazeera", G_INTL, "QA", "en", "https://www.aljazeera.com/xml/rss/all.xml", "aljazeera.com", "world"),
        s("dw", "Deutsche Welle", G_INTL, "DE", "en", "https://rss.dw.com/rdf/rss-en-all", "dw.com", "world"),
        s("cnn", "CNN", G_INTL, "US", "en", "https://rss.cnn.com/rss/edition.rss", "cnn.com", "world"),
        s("guardian", "The Guardian", G_INTL, "GB", "en", "https://www.theguardian.com/world/rss", "theguardian.com", "world"),
        s("nyt", "New York Times", G_INTL, "US", "en", "https://rss.nytimes.com/services/xml/rss/nyt/HomePage.xml", "nytimes.com", "world"),
        s("wapo", "Washington Post", G_INTL, "US", "en", "https://feeds.washingtonpost.com/rss/world", "washingtonpost.com", "world", UNVERIFIED),
        s("ft", "Financial Times", G_INTL, "GB", "en", "https://www.ft.com/rss/home", "ft.com", "business", "Headlines only; full text is paywalled."),
        s("wsj", "Wall Street Journal", G_INTL, "US", "en", "https://feeds.a.dj.com/rss/RSSWorldNews.xml", "wsj.com", "world"),
        s("bloomberg", "Bloomberg", G_INTL, "US", "en", "https://feeds.bloomberg.com/markets/news.rss", "bloomberg.com", "business"),
        s("france24", "France 24", G_INTL, "FR", "en", "https://www.france24.com/en/rss", "france24.com", "world"),
        s("sky_news", "Sky News", G_INTL, "GB", "en", "https://feeds.skynews.com/feeds/rss/world.xml", "news.sky.com", "world"),
        s("euronews", "Euronews", G_INTL, "FR", "en", "https://www.euronews.com/rss?format=mrss", "euronews.com", "world", UNVERIFIED),
        s("cnbc", "CNBC", G_INTL, "US", "en", "https://www.cnbc.com/id/100003114/device/rss/rss.html", "cnbc.com", "business"),
        s("nikkei_asia", "Nikkei Asia", G_INTL, "JP", "en", "https://asia.nikkei.com/rss/feed/nar", "asia.nikkei.com", "business", UNVERIFIED),
        s("scmp", "South China Morning Post", G_INTL, "HK", "en", "https://www.scmp.com/rss/91/feed", "scmp.com", "world"),

        // Technology & science
        s("techcrunch", "TechCrunch", G_TECH, "US", "en", "https://techcrunch.com/feed/", "techcrunch.com", "tech"),
        s("the_verge", "The Verge", G_TECH, "US", "en", "https://www.theverge.com/rss/index.xml", "theverge.com", "tech"),
        s("ars_technica", "Ars Technica", G_TECH, "US", "en", "https://feeds.arstechnica.com/arstechnica/index", "arstechnica.com", "tech"),
        s("wired", "Wired", G_TECH, "US", "en", "https://www.wired.com/feed/rss", "wired.com", "tech"),
        s("mit_tr", "MIT Technology Review", G_TECH, "US", "en", "https://www.technologyreview.com/feed/", "technologyreview.com", "tech"),
        s("nature_news", "Nature News", G_TECH, "GB", "en", "https://www.nature.com/nature.rss", "nature.com", "science"),
        s("science_daily", "ScienceDaily", G_TECH, "US", "en", "https://www.sciencedaily.com/rss/all.xml", "sciencedaily.com", "science"),
        s("ieee_spectrum", "IEEE Spectrum", G_TECH, "US", "en", "https://spectrum.ieee.org/feeds/feed.rss", "spectrum.ieee.org", "tech"),
    )
}
