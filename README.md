# NEWS360 — native Android news reader

Kotlin · Jetpack Compose (Material 3) · MVVM · Hilt · Room · WorkManager · Retrofit/OkHttp · DataStore · Coil
minSdk 29 (Android 10) · compile/target SDK 36 · phones and tablets, portrait and landscape.

> **Status — please read.** This source tree was written in a sandbox with no access to Google Maven / Maven Central /
> Gradle servers, so it has **never been compiled or run**. Treat the first CI build as the real test: expect a handful of
> compile errors to fix (typical for ~5,000 lines written without a compiler). No APK is included for the same reason.
> Feed URLs in the source catalogue were also not tested against the live internet (see *News sources* below).

> **Repo note.** The Gradle wrapper (`gradlew`, `gradle/wrapper/*`) and `.github/workflows/build-apk.yml` could not be
> uploaded through the connector used to create this repo. Add the workflow file in the GitHub web UI (it uses
> `gradle/actions/setup-gradle` with Gradle 8.14.3, so no wrapper is needed in CI). For local builds either use Android
> Studio (it generates a wrapper) or run `gradle wrapper --gradle-version 8.14.3` once.

## 1. Get the APKs (recommended: GitHub Actions)

1. Create a GitHub repository and push **the contents of this folder as the repository root**.
2. Open *Actions → Build NEWS360 APKs → Run workflow* (it also runs on every push).
3. When it finishes, download the **NEWS360-apks** artifact: `app-debug.apk` and `app-release.apk`.
4. On the phone/tablet: allow "Install unknown apps" for your browser/file manager and open the APK.

Release signing (needed for Google Play): add repository secrets `KEYSTORE_BASE64` (`base64 -w0 release.jks`),
`KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them the release APK is signed with the debug key —
installable, but not accepted by Play. For Play upload build an AAB (`gradle bundleRelease`) with the same secrets.

### Or build locally
* Android Studio (Ladybug or newer) → *Open* this folder → *Run*. JDK 17, Android SDK 36.
* CLI: `gradle assembleDebug assembleRelease` → `app/build/outputs/apk/{debug,release}/`.
* Unit tests: `gradle testDebugUnitTest`.

Pinned versions (bump freely): AGP 8.9.2 · Gradle 8.14.3 · Kotlin 2.1.20 · KSP 2.1.20-2.0.1 · Compose BOM 2025.04.01 ·
Hilt 2.56 · Room 2.7.1 · WorkManager 2.10.1 · Retrofit 2.11 · OkHttp 4.12 · Coil 2.7.

## 2. What is implemented (mapped to the brief)

| Area | Where |
|---|---|
| Swipe reader (right→left = next, left→right = previous, progress bar, tap to open, last-position restore, swipe-sensitivity setting, landscape layout) | `ui/home/*` — `HorizontalPager` |
| Tablet: centred card (max 640 dp), side panel with source/category info, other publishers' coverage, prev/next buttons (≥ 840 dp wide) | `ui/home/HomeScreen.kt` |
| Expanded article: headline, publisher/time, image, ~150-word summary, facts & figures, background, related coverage, chronology, original link, offline save, share, previous/next | `ui/article/*` |
| Summaries labelled **AI-generated** vs **Publisher excerpt · not AI**; limitation notice when material is thin; never invents facts | `data/repo/SummaryRepository.kt` |
| 60 catalogue sources, 50 with feeds (India EN/HI, international, tech/science), per-source enable, URL editing, live status, last success, last error, test button, custom feeds | `data/catalog/Catalog.kt`, `ui/settings/ManageScreens.kt` |
| 25 categories, multi-select, management screen, keyword classifier | `Catalog.kt`, `CategoriesScreen` |
| Personalisation: countries, publications, languages, excluded topics, breaking-news mode (indicator / notification / off), sort order, refresh frequency | `PersonaliseScreen` |
| Offline: save / bookmark (auto-download), download selected, by category, by publication, storage usage, delete one / many / all, auto-delete 7/15/30 days; Room + app-private files | `DownloadRepository`, `ui/library/*` |
| Background refresh (WorkManager, 15 min–3 h, battery-not-low, Wi-Fi-only, mobile-data "lite" mode), refresh on open, manual refresh, last refresh time, de-duplication by URL hash | `work/*`, `NewsRepository`, `RefreshController` |
| Duplicate detection / event grouping by headline similarity, publisher count badge, breaking indicator, chronology | `NewsRepository.groupNew`, `core/Text.kt` |
| English + Hindi content, translation of headline/summary via the AI endpoint (original + attribution kept); more Indian languages = add feeds + flip `supported` in `Languages` | `Catalog.kt`, `SummaryRepository.translate` |
| Search by keyword / headline / publisher / country / category / language / date range | `ui/search/*` |
| Settings: theme (system/light/dark), font size, card images, swipe sensitivity, refresh interval, Wi-Fi-only, mobile data usage, offline storage, default language, categories, sources, AI endpoint | `ui/settings/*` |
| Room entities: NewsArticle (`ArticleEntity`), NewsSource, NewsCategory, NewsEvent, SavedArticle, DownloadedArticle, RefreshHistory, plus `SummaryEntity`; `UserPreference` lives in DataStore (`UserPreference` class); migration scaffold, no destructive fallback | `data/local/*`, `data/prefs/Prefs.kt` |
| Security: HTTPS only (cleartext allowed solely for localhost / 10.0.2.2), API key entered at runtime and stored in EncryptedSharedPreferences, no keys in the APK, backups disabled, retry with back-off, per-source error reporting | `network_security_config.xml`, `SecretStore`, `NewsRepository` |
| Launcher icon (adaptive + themed), splash screen | `res/drawable`, `res/mipmap-anydpi` |

## 3. Configuration

### AI summaries and translation (optional)
Settings → *AI summaries*: base URL of any **OpenAI-compatible** `/chat/completions` API, model name, API key.
Examples: `https://api.openai.com/v1` + `gpt-4o-mini`; a hosted gateway; a self-hosted Ollama/vLLM/LM Studio behind HTTPS.
For a model on your own machine use `http://localhost:11434/v1` after `adb reverse tcp:11434 tcp:11434`, or `http://10.0.2.2:…` in the emulator.
Without it the app still works: cards show the publisher's own excerpt (trimmed to 60 / 150 words) and say so.
AI summaries are generated lazily for the cards around the one you are viewing and cached in the database. Bulk downloads (> 5 stories) use excerpts only, to avoid surprise API costs.

### News sources
* Feed URLs were written from memory/publisher docs and **not verified**. Open Settings → News sources: each row shows *Connected*, *Error: …* or *No feed configured*. Tap a row to correct the URL and press *Save & test connection*.
* **ANI, PTI, Reuters, Associated Press, Dainik Jagran, Hindustan, Rajasthan Patrika, Prabhat Khabar, Telegraph India, Tribune** have no public RSS feed that I could name with confidence; they are listed but disabled. Paste a licensed/authorised feed URL to enable them. No fake feeds or sample articles are created.
* Some publishers (e.g. FT, WSJ) supply headlines only; the app shows exactly that and says the excerpt is thin.
* Paid APIs (NewsAPI, GNews, publisher partner feeds) can be added as RSS-compatible URLs; a JSON-API adapter would live next to `RssParser`.

## 4. Copyright approach
The app stores metadata, the publisher's own short feed excerpt (≤ 1,500 characters), generated summaries (kept in a separate table) and, for offline use, the lead image in app-private storage (can be disabled per source). It never scrapes or stores full article bodies; "Read the full article" opens the publisher's site. Publisher logos are fetched as site favicons.

## 5. Testing checklist (to run once it builds)
Phone + tablet · portrait/landscape · dark/light · airplane mode (Home still shows stored stories; Downloads open offline) · slow network · swipe both directions and fast flings · large feed (first refresh ≈ 60 feeds) · bookmark → airplane mode → open from Saved · change refresh interval and confirm in `adb shell dumpsys jobscheduler | grep news360` · kill app and confirm the reader returns to the same story · image failures (block host) show a neutral placeholder.
Unit tests (`app/src/test`) cover summarising, word limits, event grouping, breaking detection, categorisation and catalogue integrity.

## 6. Known limitations / honest notes
* Never compiled or run (see top). Compose API details (e.g. pager fling threshold) may need small adjustments.
* Event grouping is title-similarity based and works within one language; Hindi↔English stories are not merged.
* "Breaking" = publisher wording ("Breaking", "Just in", …) or 4+ publishers within the last hours; there is no push service, notifications are generated after each refresh.
* UI strings are English only (content is English/Hindi). Localised UI strings would go in `res/values-hi`.
* Android schedules periodic work opportunistically; 15–30 min is a target, not a guarantee.
* Date-range search uses the Material range picker; times are device-local.
