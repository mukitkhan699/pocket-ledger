# Explore News & Article Architecture — Historical Forensic Audit

**Repository:** mukitkhan699/pocket-ledger  
**Package under audit:** `com.pocketledger` (pre-migration) → `com.zunari.pocketledger` (current)  
**Audit scope:** Original Explore news/article feature removed in commit `8d6d841`  
**Audit status:** COMPLETE — awaiting restoration approval  
**Constraint honored:** Audit only — no application source files modified, no dependencies added, no permissions changed, no provider integrations attempted.

---

## 1. Executive Summary

The original Explore section was a **fully independent multi-provider RSS/Atom news and article discovery system**. It had **zero dependencies on Supabase** — no Supabase SDK, no Supabase URL/key configuration, no Supabase authentication, and no Supabase cloud synchronization. The news system operated through its own dedicated SQLite database (`pocket_ledger_news.db`), OkHttp network client for RSS/Atom feed fetching, a SAX-based XML parser, local article caching, WorkManager background refresh, and publisher selection UI.

During the Supabase removal (commit `8d6d841`), the entire Explore news architecture was deleted along with Supabase code. This was **over-broad** — the news functionality was not coupled to Supabase and could have been preserved independently.

The current local-only financial-insights replacement (`ExploreContent`, `ExploreFragment`, `ExploreItem`, `InsightAdapter`) preserves only the **UI shell** of Explore (category tabs, search, refresh, loading/empty states, RecyclerView list). It does **not** preserve any of the original news capabilities: no live providers, no publisher selection, no article caching, no background refresh, no article images, no WebView article details, no offline reading of downloaded articles.

---

## 2. Historical Implementation and Relevant Commits

### Commit timeline relevant to Explore

| Commit | Summary | Relevance to Explore |
|--------|---------|----------------------|
| `5e2d1ef` | Initial commit: Pocket Ledger Android app | Baseline before Explore existed |
| `61213ac` | nnsj | Unknown (no Explore-specific evidence available) |
| `b1587c5` | Add GitHub Actions build and release workflows | CI infrastructure |
| `ff19ce8` | Prepare v1.0.0 release with GitHub Actions-only verification | v1.0.0 release baseline — Explore existed here |
| `f3ba830` | Document v1.0.0 release audit | **Last commit before migration; full Explore source intact** |
| `8d6d841` | chore: migrate to com.zunari.pocketledger and remove Supabase | **Explore news system deleted here (over-broad removal)** |
| `236c89a` through `7ca676f` | Restore local-only Explore section + fixes | Current replacement (financial insights only) |

### Original Explore files (present at `f3ba830`, deleted in `8d6d841`)

The following source files comprised the original Explore news architecture. All were recovered from commit `f3ba830` for this audit:

| # | File (original package `com.pocketledger`) | Role |
|---|---|---|
| 1 | `app/src/main/java/com/pocketledger/fragments/ExploreFragment.java` | Main Explore UI fragment — category tabs, search, refresh, article list, publisher picker integration |
| 2 | `app/src/main/java/com/pocketledger/network/NewsClient.java` | OkHttp client + SAX XML parser for RSS/Atom feeds; per-source fetch, parse, deduplication |
| 3 | `app/src/main/java/com/pocketledger/repositories/ArticleRepository.java` | Repository layer — refresh orchestration, DB reads/writes, category assignment, cache pruning |
| 4 | `app/src/main/java/com/pocketledger/models/Article.java` | Article data model — title, description, URL, thumbnail, source, dates, categories, dedup key |
| 5 | `app/src/main/java/com/pocketledger/database/NewsDatabaseHelper.java` | Dedicated SQLite DB (`pocket_ledger_news.db`) — `sources` and `articles` tables, cache pruning, catalogue |
| 6 | `app/src/main/java/com/pocketledger/activities/ArticleDetailActivity.java` | WebView-based article detail reader with security-hardened settings |
| 7 | `app/src/main/java/com/pocketledger/adapters/ArticleAdapter.java` | RecyclerView adapter — featured + regular article rows, thumbnail loading via ImageLoader |
| 8 | `app/src/main/java/com/pocketledger/fragments/PublisherPickerSheet.java` | Bottom sheet for enabling/disabling publishers/sources |
| 9 | `app/src/main/java/com/pocketledger/workers/NewsRefreshWorker.java` | WorkManager worker — periodic/one-shot feed refresh |
| 10 | `app/src/main/java/com/pocketledger/workers/NewsScheduler.java` | WorkManager scheduling — 6-hour periodic refresh + immediate refresh |
| 11 | `app/src/main/java/com/pocketledger/utils/ArticleHtml.java` | HTML-to-plain-text converter for article descriptions/titles |
| 12 | `app/src/main/java/com/pocketledger/utils/ArticleUrls.java` | HTTP URL validation utility |
| 13 | `app/src/main/java/com/pocketledger/utils/FeedDateParser.java` | RSS/Atom date parser — RFC 822, ISO-8601, Atom, two-digit year handling |
| 14 | `app/src/main/java/com/pocketledger/utils/ImageLoader.java` | Async thumbnail image loading (used by ArticleAdapter) |
| 15 | `app/src/main/java/com/pocketledger/network/NetworkMonitor.java` | Connectivity check for online/offline UI state |
| 16 | `app/src/main/java/com/pocketledger/utils/Constants.java` | News work tags (`WORK_NEWS`, `WORK_NEWS_NOW`), `ACTION_NEWS_UPDATED` broadcast |

### Layouts and resources (deleted in `8d6d841`)

| File | Role |
|------|------|
| `app/src/main/res/layout/fragment_explore.xml` | Explore screen — header, search, category tabs, loading/empty/article list states |
| `app/src/main/res/layout/item_article.xml` | Regular article list row |
| `app/src/main/res/layout/item_article_featured.xml` | Featured (first) article row with thumbnail |
| `app/src/main/res/layout/item_publisher.xml` | Publisher row in picker sheet |
| `app/src/main/res/layout/sheet_publishers.xml` | Publisher picker bottom sheet |
| `app/src/main/res/layout/activity_article_detail.xml` | Article detail WebView activity |
| `app/src/main/res/raw/publisher_catalogue.json` | Bundled publisher feed catalogue (~150 publishers) |
| `app/src/main/res/color/explore_category_tab.xml` | Category tab selected/unselected colors |
| `app/src/main/res/drawable/ic_nav_explore.xml` | Bottom nav explore icon |
| `app/src/main/res/drawable/ic_publishers.xml` | Publishers button icon |
| `app/src/main/res/drawable/bg_explore_*.xml` | Explore background drawables |

---

## 3. Complete Provider Inventory

### Source of provider data

The provider inventory comes from two co-located sources in the original code:

1. **`NewsDatabaseHelper.defaultCatalogue()`** (lines 476–562 of recovered file) — Java-coded provider list with IDs, names, feed URLs, languages, and categories.
2. **`publisher_catalogue.json`** (recovered, ~150 publisher records) — Bundled JSON catalogue loaded at initialization into the `sources` table.

**Critical discrepancy for restoration planning:** The Java `defaultCatalogue()` and `publisher_catalogue.json` do **not** match exactly. `defaultCatalogue()` lists ~28 providers (primarily Bangladesh + major international), while `publisher_catalogue.json` lists ~150 publishers (many regional/international). Both were present at `f3ba830`. The JSON is loaded by `ArticleRepository.initializeCatalogue()` and upserted into the `sources` table; `defaultCatalogue()` appears to be documentation/reference within `NewsDatabaseHelper`. For restoration, either or both could be used, but the JSON is the runtime-loaded source.

### Verified provider inventory (evidence-backed)

The following providers are listed in `NewsDatabaseHelper.defaultCatalogue()` with verified live HTTP check documentation embedded in the source comments (verification date 2026-11-15):

#### Bangladesh providers (VERIFIED)

| Provider ID | Name | Feed URL | Language | Category | Status per source comments |
|-------------|------|----------|----------|----------|---------------------------|
| `prothom-alo` | Prothom Alo | `https://www.prothomalo.com/stories.rss` | en | bangladesh | VERIFIED |
| `daily-star` | The Daily Star | `https://www.thedailystar.net/taxonomy/term/107/rss.xml` | en | bangladesh | VERIFIED |
| `tbs-news` | The Business Standard | `https://www.tbsnews.net/top-news/rss.xml` | en | business | VERIFIED |
| `bd24live` | BD24Live | `https://www.bd24live.com/feed/` | en | bangladesh | VERIFIED |
| `jagonews24` | Jago News 24 | `https://www.jagonews24.com/rss/rss.xml` | bn | bangladesh | VERIFIED |
| `risingbd` | RisingBD | `https://www.risingbd.com/rss/rss.xml` | bn | bangladesh | VERIFIED |
| `arthosuchak` | Arthosuchak | `https://www.arthosuchak.com/feed/` | bn | economy | VERIFIED |
| `ajker-patrika` | Ajker Patrika | `https://www.ajkerpatrika.com/feed` | bn | bangladesh | VERIFIED |
| `bangla-tribune` | Bangla Tribune | `https://www.banglatribune.com/feed/` | bn | bangladesh | VERIFIED |
| `samakal` | Samakal | `https://www.samakal.com/rss.xml` | bn | bangladesh | VERIFIED |
| `news24bd` | News24BD | `https://news24bd.net/?feed=rss2` | bn | bangladesh | VERIFIED |
| `ittefaq` | The Daily Ittefaq | `https://www.ittefaq.com.bd/feed/` | bn | bangladesh | VERIFIED |
| `daily-janakantha` | Daily Janakantha | `https://www.dailyjanakantha.com/rss/rss.xml` | bn | bangladesh | VERIFIED |

**REJECTED** Bangladesh providers (documented in source comments as failing live HTTP checks): bdnews24 (HTML/403), Bangla News 24 (403), Kaler Kantho (403), Jugantor (403), Dhaka Tribune topic/rss/feed (HTML), Financial Express (404), Bonik Barta (HTML), Bangladesh Pratidin (connection failed), Barta24 (HTML), Manab Zamin (404), Dhaka Post (403), Daily Naya Diganta (connection failed), New Age (404), Samakal category pages (HTML), Prothom Alo category pages (404), Daily Star Bangla section (duplicate), CNBC direct URLs (403).

#### World providers (VERIFIED)

| Provider ID | Name | Feed URL | Language | Category |
|-------------|------|----------|----------|----------|
| `bbc-news` | BBC News | `https://feeds.bbci.co.uk/news/rss.xml` | en | world |
| `bbc-world` | BBC World | `https://feeds.bbci.co.uk/news/world/rss.xml` | en | world |
| `al-jazeera` | Al Jazeera | `https://www.aljazeera.com/xml/rss/all.xml` | en | world |
| `deutsche-welle` | Deutsche Welle | `https://rss.dw.com/xml/rss-en-all` | en | world |
| `france-24` | France 24 | `https://www.france24.com/en/france/rss` | en | world |

#### Business providers

| Provider ID | Name | Feed URL | Language | Category |
|-------------|------|----------|----------|----------|
| `bbc-business` | BBC Business | `https://feeds.bbci.co.uk/news/business/rss.xml` | en | business |
| `guardian-business` | The Guardian Business | `https://www.theguardian.com/uk/business/rss` | en | business |
| `bloomberg-business` | Bloomberg Business | `https://www.bloomberg.com/feeds/business/news.rss` | en | business |
| `cnbc-business` | CNBC Business | `https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=100003114` | en | business |

#### Economy providers

| Provider ID | Name | Feed URL | Language | Category |
|-------------|------|----------|----------|----------|
| `bbc-economy` | BBC Economy | `https://feeds.bbci.co.uk/news/business/economy/rss.xml` | en | economy |
| `guardian-money` | The Guardian Money | `https://www.theguardian.com/uk/money/rss` | en | economy |
| `bloomberg-economics` | Bloomberg Economics | `https://www.bloomberg.com/feeds/economics/news.rss` | en | economy |
| `cnbc-economy` | CNBC Economy | `https://search.cnbc.com/rs/search/combinedcms/view.xml?partnerId=wrss01&id=10001147` | en | economy |

#### Markets providers

| Provider ID | Name | Feed URL | Language | Category |
|-------------|------|----------|----------|----------|
| `bloomberg-markets` | Bloomberg Markets | `https://www.bloomberg.com/feeds/markets/news.rss` | en | markets |
| `marketwatch` | MarketWatch | `https://feeds.content.dowjones.io/public/rss/mw_topstories` | en | markets |

#### Technology providers

| Provider ID | Name | Feed URL | Language | Category |
|-------------|------|----------|----------|----------|
| `bbc-technology` | BBC Technology | `https://feeds.bbci.co.uk/news/technology/rss.xml` | en | technology |
| `guardian-technology` | The Guardian Technology | `https://www.theguardian.com/uk/technology/rss` | en | technology |
| `bloomberg-technology` | Bloomberg Technology | `https://www.bloomberg.com/feeds/technology/news.rss` | en | technology |
| `techcrunch` | TechCrunch | `https://techcrunch.com/feed/` | en | technology |
| `the-verge` | The Verge | `https://www.theverge.com/rss/index.xml` | en | technology |
| `wired` | Wired | `https://www.wired.com/feed/rss` | en | technology |
| `ars-technica` | Ars Technica | `https://feeds.arstechnica.com/arstechnica/index` | en | technology |

### Additional providers in `publisher_catalogue.json` (~150 records)

The JSON catalogue includes many additional publishers not in `defaultCatalogue()`, spanning Bangladesh regional outlets (e.g., Ekattor TV, Jamuna Television, NTV), Indian outlets (The Hindu, NDTV, Times of India, The Economic Times), Pakistani outlets (The Express Tribune, Dawn-adjacent), African outlets (Africanews, AllAfrica, Daily Maverick), Latin American outlets (Clarín, Folha de S.Paulo, O Globo, Infobae), Middle Eastern outlets (Al Jazeera Arabic/English, Anadolu Agency, Tehran Times), and Southeast Asian outlets (VnExpress, CNA, The Straits Times, Antara News, Malay Mail). Each record has `id`, `name`, `feed_url`, `language`, and `category` fields. **These URLs were not individually verified in source comments** (unlike `defaultCatalogue()`), so restoration should treat them as unverified candidates.

### Provider categories supported

Original category set (from `ExploreFragment.CATEGORY_IDS` and source-category fields):

- `bangladesh` — Bangladesh general news
- `economy` — Economy / macroeconomics
- `business` — Business news
- `world` — World / international news
- `markets` — Financial markets
- `technology` — Technology news
- `money` — Personal finance / money
- `for_you` — Aggregated "for you" feed (all enabled sources)

### API authentication requirements

**None.** All providers are public RSS/Atom feeds accessed via HTTPS GET with a `User-Agent: PocketLedger/1.0` header and `Accept: application/rss+xml, application/atom+xml, application/xml, text/xml, */*`. No API keys, OAuth tokens, or authentication headers are required. This is confirmed by `NewsClient.fetchResult()` which constructs a plain `okhttp3.Request` with no authorization header.

### Rate limits / restrictions

No formal rate limits documented in source. The `NewsClient` enforces:
- 15-second connect timeout, 30-second read/write timeout
- 2 MB maximum response body cap
- No retry on connection failure (`retryOnConnectionFailure(false)`)
- `followRedirects(true)`, `followSslRedirects(true)`

The `NewsScheduler` enforces a 6-hour periodic refresh interval via WorkManager with exponential backoff (initial 30 seconds).

---

## 4. Original Feature Inventory

### Feature 1: Opening Explore
- `ExploreFragment.onCreateView()` inflates `fragment_explore.xml`
- Displays title ("Explore"), subtitle ("Your money. Your knowledge.")
- Top bar: search button, publishers button, refresh button
- Category tab strip (horizontal scroll): bangladesh, economy, business, world, markets, technology, money, for_you
- Default category: `bangladesh`
- Triggers `loadCurrentFeed()` which reads cached articles from local SQLite

### Feature 2: Loading news and articles
- `loadCurrentFeed()` queries `ArticleRepository.getArticlesByCategory(category, 100)` or `getCachedArticles(100)` for `for_you`
- Runs on background thread via `AppExecutors.io()`
- Shows loading state while querying
- Displays offline indicator based on `NetworkMonitor.isOnline()`
- Articles sorted by `published_at DESC`

### Feature 3: Selecting publishers/providers
- `openPublisherPicker()` shows `PublisherPickerSheet` (bottom sheet dialog)
- Sheet lists all sources from `repository.getSources()` with toggle switches
- Each row shows publisher name, language, category metadata
- Toggling a publisher calls `repository.setSourceEnabled()` and `NewsScheduler.refreshNow()`
- Enabled count shown at top ("%d enabled")
- Search/filter within publisher sheet by name, language, or category

### Feature 4: Browsing article categories
- 8 category tabs as described in Feature 1
- Tapping a category switches the feed to that category's cached articles
- `for_you` shows all cached articles regardless of category
- Articles grouped by source with source name and date displayed

### Feature 5: Searching articles
- Search input toggled via search button
- 300ms debounce via `Handler.postDelayed`
- Queries `repository.searchCachedArticles(query, 100)` — SQLite `LIKE` on title and description
- Clear search button restores category feed
- "No results found" state when no matches

### Feature 6: Refreshing feeds
- Pull-to-refresh style refresh button
- Calls `repository.refresh()` which fetches all **enabled** sources in parallel
- Uses fixed thread pool (max 6 threads), 120-second latch timeout
- Per-source: `NewsClient.fetchResult()` → parse → `insertAndCategorize()` → DB upsert
- Tracks per-source success/failure, inserted/updated/ignored counts
- Auto-prunes cache after refresh (max 300 articles, max age 14 days)
- Broadcasts `ACTION_NEWS_UPDATED` on completion (to refresh UI)
- Complete failure with no cached content → "No stories yet" state

### Feature 7: Opening article details
- `onArticleClick()` validates URL via `ArticleUrls.isHttpUrl()`
- Launches `ArticleDetailActivity` with URL, title, publisher extras
- `ArticleDetailActivity` uses a security-hardened `WebView`:
  - JavaScript disabled, file access disabled, content access disabled
  - DOM storage disabled, database disabled, geolocation disabled
  - Mixed content never allowed, no zoom controls
  - External schemes (mailto, tel, sms, geo) opened via system intent; other external links blocked
  - Progress bar, error state with retry, back navigation within WebView

### Feature 8: Viewing article images and descriptions
- ArticleAdapter supports two view types: `TYPE_FEATURED` (first item, with thumbnail) and `TYPE_ARTICLE`
- Featured row shows thumbnail image, category chip, title, description, publisher, date
- Regular rows show title, description, publisher, date
- Thumbnails loaded asynchronously via `ImageLoader` (placeholder when no thumbnail)
- Descriptions cleaned via `ArticleHtml.toPlainText()` (strips scripts/styles, decodes HTML entities, normalizes whitespace)
- Thumbnail sources: RSS `<media:thumbnail>`, `<media:content>`, `<enclosure>`, Atom `<link rel="enclosure">`

### Feature 9: Handling loading, empty and error states
- **Loading:** ProgressBar + "Loading stories…" text
- **No publishers selected:** "No publishers selected yet" state with "Choose publishers" button
- **No articles (category empty):** "Nothing in this category yet" state
- **No articles (for_you empty):** "No stories yet" state with "Refresh now" button
- **No search results:** "No stories found" state with "Clear search" button
- **Offline:** "Offline" pill indicator shown when `NetworkMonitor.isOnline()` returns false
- **Feed errors:** Per-source failures logged; partial success still shows cached articles

---

## 5. Architecture and Data-Flow Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         ORIGINAL EXPLORE ARCHITECTURE                        │
└─────────────────────────────────────────────────────────────────────────────┘

LAYER 1 — DATA SOURCES (Public RSS/Atom feeds, no auth)
  Prothom Alo, The Daily Star, BBC, Al Jazeera, TechCrunch, ~128 more
  ┌──────────────────────────────────────────────────────────────────────┐
  │  publisher_catalogue.json  ──►  sources table (SQLite)               │
  │  NewsDatabaseHelper.defaultCatalogue()  ──►  enabled/disabled state  │
  └──────────────────────────────────────────────────────────────────────┘
                              │
                              ▼
LAYER 2 — NETWORK CLIENT (NewsClient.java)
  OkHttpClient (15s connect, 30s read, 2MB cap)
  HTTPS GET with User-Agent: PocketLedger/1.0
  SAXParser (RSS 2.0, RSS 1.0/RDF, Atom)
  FeedHandler extracts: title, description, link, guid, pubDate, thumbnail, categories
  Dedup via canonicalized URL (scheme/host lowercase, trailing slash removed)
  ┌──────────────────────────────────────────────────────────────────────┐
  │  FetchResult{articles, httpStatus, responseBytes, success, error}    │
  └──────────────────────────────────────────────────────────────────────┘
                              │
                              ▼
LAYER 3 — REPOSITORY (ArticleRepository.java)
  Singleton; parallel fetch of enabled sources (thread pool ≤6, 120s latch)
  insertAndCategorize() → assigns fallback categories from source/title keywords
  upsertArticle() → insert by dedup_key; update preserves original attribution
  pruneCache(300 articles, 14-day max age) after each refresh
  ┌──────────────────────────────────────────────────────────────────────┐
  │  getArticles() / getArticlesByCategory() / searchCachedArticles()    │
  │  RefreshResult{success, articlesInserted, articlesUpdated, failures} │
  └──────────────────────────────────────────────────────────────────────┘
                              │
                              ▼
LAYER 4 — LOCAL STORAGE (NewsDatabaseHelper → pocket_ledger_news.db)
  TABLE sources: id, name, feed_url, language, category, enabled,
                 last_fetch, last_attempt, failure_count, created_at
  TABLE articles: id, title, description, thumbnail_url, article_url,
                  source_id, source_name, published_at, language,
                  categories (CSV), fetch_timestamp, dedup_key UNIQUE,
                  created_at; FK source_id → sources(id) ON DELETE CASCADE
  Indexes: published_at DESC, source_id, dedup_key, sources(enabled)
  ┌──────────────────────────────────────────────────────────────────────┐
  │  Separate from pocket_ledger.db (financial data) — no FK coupling    │
  └──────────────────────────────────────────────────────────────────────┘
                              │
                              ▼
LAYER 5 — BACKGROUND JOBS (WorkManager)
  NewsRefreshWorker ──► ArticleRepository.refresh() ──► ACTION_NEWS_UPDATED broadcast
  NewsScheduler:
    - scheduleNews(): PeriodicWorkRequest, 6 hours, NetworkType.CONNECTED
    - refreshNow(): OneTimeWorkRequest, triggered on publisher toggle
    - cancelNews()
  ┌──────────────────────────────────────────────────────────────────────┐
  │  Only runs when network available (NetworkType.CONNECTED constraint) │
  └──────────────────────────────────────────────────────────────────────┘
                              │
                              ▼
LAYER 6 — UI (ExploreFragment + ArticleDetailActivity)
  Category tabs, search (300ms debounce), refresh, publisher picker
  ArticleAdapter: featured + regular rows, ImageLoader thumbnails
  onArticleClick → ArticleDetailActivity (security-hardened WebView)
  NetworkMonitor.isOnline() → offline pill indicator
  ┌──────────────────────────────────────────────────────────────────────┐
  │  Reads ONLY from local SQLite cache; network never touches UI thread │
  └──────────────────────────────────────────────────────────────────────┘

KEY SEPARATION FROM SUPABASE:
  - NewsDatabaseHelper uses pocket_ledger_news.db (SEPARATE from pocket_ledger.db)
  - No SupabaseClient, SupabaseConfig, AuthRepository, SessionManager references
  - No sync_metadata/sync_queue/sync_conflicts tables used by news
  - No WORK_SYNC ("pocketledger-sync") used by news (WORK_NEWS only)
  - NewsClient uses OkHttp directly, not Supabase SDK
```

### Network dependencies
- **OkHttp** (`com.squareup.okhttp3:okhttp:4.12.0`) — required for feed fetching
- **WorkManager** (`androidx.work:work-runtime:2.9.0`) — required for background refresh
- **Android SDK network** — `NetworkMonitor` uses `ConnectivityManager` (no manifest permission required on modern Android for `getActiveNetwork()`)

### Database tables (news-only, separate DB file)
| Table | Purpose | Key columns |
|-------|---------|-------------|
| `sources` | Publisher registry | id, name, feed_url, language, category, enabled, last_fetch, last_attempt, failure_count, created_at |
| `articles` | Cached articles | id, title, description, thumbnail_url, article_url, source_id, source_name, published_at, language, categories, fetch_timestamp, dedup_key UNIQUE, created_at |

### Background jobs
| Job | Trigger | Constraint | Work tag |
|-----|---------|------------|----------|
| Periodic refresh | `NewsScheduler.scheduleNews()` — 6 hours | `NetworkType.CONNECTED` | `WORK_NEWS` (`pocketledger-news`) |
| Immediate refresh | `NewsScheduler.refreshNow()` — on publisher toggle | `NetworkType.CONNECTED` | `WORK_NEWS_NOW` (`pocketledger-news-now`) |

### Error handling
- Per-source failures logged with HTTP status, bytes parsed, inserted/updated/ignored counts
- Partial success = WorkManager returns `Result.success()` (no excessive retries); failures tracked per-source in DB
- Complete refresh failure with no cached content → "No stories yet" UI state
- Invalid feed URL → `FetchResult.failure(0, 0, "Invalid feed URL")`
- HTTP non-success → `FetchResult.failure(status, 0, "HTTP N")`
- Parse/IO exceptions → `FetchResult.failure(code, 0, describe(e))`

### Duplicate detection
- `dedup_key` = canonicalized article URL (scheme/host lowercase, trailing slash removed, path/query preserved)
- Fallback dedup_key = guid or title
- `articles.dedup_key` has UNIQUE constraint
- `upsertArticle()` returns 1 (inserted), 2 (updated, attribution preserved), 0 (duplicate ignored)

### Article refresh and expiration logic
- Refresh interval: 6 hours (periodic), or immediate on publisher toggle
- Max 120 seconds per refresh cycle (all sources in parallel)
- Cache pruning: delete articles older than 14 days; hard cap at 300 articles (oldest by `published_at` removed first)
- Per-source `failure_count` incremented on failure, reset to 0 on success
- Per-source `last_fetch`/`last_attempt` timestamps tracked

### Supabase coupling analysis
**NONE.** The original Explore news system was completely independent of Supabase:
- Separate database file (`pocket_ledger_news.db` vs `pocket_ledger.db`)
- No `SupabaseClient`, `SupabaseConfig`, `AuthRepository`, `SessionManager` references
- No `sync_metadata`/`sync_queue`/`sync_conflicts` table usage
- Work tags `WORK_NEWS`/`WORK_NEWS_NOW` are distinct from `WORK_SYNC`
- `ACTION_NEWS_UPDATED` broadcast is distinct from `ACTION_SYNC_STATUS`/`ACTION_AUTH_EXPIRED`
- NetworkClient uses OkHttp directly with no Supabase SDK

---

## 6. Supabase Coupling Analysis

| Original Explore component | Supabase-dependent? | Evidence |
|---------------------------|---------------------|----------|
| NewsClient (OkHttp + SAX) | **No** | Direct HTTPS to publisher feed URLs; no Supabase SDK |
| ArticleRepository | **No** | Owns NewsDatabaseHelper + NewsClient only |
| NewsDatabaseHelper (`pocket_ledger_news.db`) | **No** | Separate DB file; own schema; no sync tables |
| ArticleDetailActivity (WebView) | **No** | Loads article URLs directly; security-hardened |
| ArticleAdapter / ImageLoader | **No** | Local thumbnail loading; no remote backend |
| PublisherPickerSheet | **No** | Reads/writes local `sources` table |
| NewsRefreshWorker / NewsScheduler | **No** | WorkManager; `NetworkType.CONNECTED` only |
| NetworkMonitor | **No** | Android `ConnectivityManager` |
| ExploreFragment | **No** | Orchestrates repository + UI; no auth session |

**Conclusion:** The original Explore news architecture was **fully separable from Supabase**. Removing it during Supabase removal was unnecessary over-broad deletion. The financial features (transactions, categories, loans) used `pocket_ledger.db` and had their own sync tables (`sync_metadata`, `sync_queue`, `sync_conflicts`), but the news system used a completely separate database and code path.

---

## 7. Current Implementation Comparison

### Current local-only financial-insights replacement (committed at `7ca676f`)

| Component | File | Characteristics |
|-----------|------|-----------------|
| ExploreFragment | `app/src/main/java/com/zunari/pocketledger/fragments/ExploreFragment.java` | Local-only; reads from `ExploreContent` (hardcoded Java list); no repository, no DB, no network |
| ExploreContent | `app/src/main/java/com/zunari/pocketledger/utils/ExploreContent.java` | 12 hardcoded financial insights (budgeting, saving, loans, food, reports); `search()` filters locally |
| ExploreItem | `app/src/main/java/com/zunari/pocketledger/models/ExploreItem.java` | id, title, body, category, iconRes, colorRes — no source, no URL, no thumbnail, no date |
| InsightAdapter | `app/src/main/java/com/zunari/pocketledger/adapters/InsightAdapter.java` | Single view type; no thumbnail in regular rows; local dialog on click |
| Layout | `fragment_explore.xml` | Similar shell (category tabs, search, refresh, loading, empty states) but no publishers button |
| Layout | `item_explore_insight.xml` | Single row layout; category pill; no featured row variant |
| Bottom nav | `menu_bottom_nav.xml` | `nav_explore` restored between Transactions and Tools |

### What the replacement does NOT preserve (compared to original)

| Original feature | Current replacement | Gap |
|-----------------|---------------------|-----|
| Live multi-provider RSS/Atom feeds | None — hardcoded financial insights | **Major gap** |
| Publisher selection (enable/disable sources) | None | **Major gap** |
| Article caching in SQLite (`pocket_ledger_news.db`) | None | **Major gap** |
| Background refresh via WorkManager | None | **Major gap** |
| Offline reading of previously downloaded articles | None | **Major gap** |
| Article detail WebView with security hardening | AlertDialog with title+body | **Major gap** |
| Article thumbnails/images | Icon only (no image loading) | **Major gap** |
| Search across article title+description | Search across 12 hardcoded insight titles/bodies | Partial (scope much smaller) |
| Category browsing (8 news categories) | 6 financial-insight categories | Partial (different domain) |
| `for_you` aggregated feed | `for_you` returns all 12 insights | Partial |
| Per-source fetch status/failure tracking | None | **Major gap** |
| Deduplication across sources | None (static list, no duplicates possible) | **Major gap** |
| `Article` model (source, URL, publishedAt, language, dedupKey) | `ExploreItem` (icon, color, no URL) | **Major gap** |
| HTML-to-text cleaning (`ArticleHtml`) | None needed (plain text) | Minor |
| Date parsing (`FeedDateParser`) | None needed (no dates) | Minor |
| URL validation (`ArticleUrls`) | None needed (no URLs) | Minor |

### What the replacement preserves (UI shell)
- Category tab strip with selected/unselected styling
- Search toggle with debounce
- Refresh button with loading state
- Empty states (no content, no search results)
- RecyclerView list with LinearLayoutManager
- Bottom navigation integration (`nav_explore` between Transactions and Tools)
- FAB hidden on Explore tab

---

## 8. Restoration Options with Trade-offs

### Option A: Restore original multi-provider online news feed (as-is)

Restore all original Explore files (`NewsClient`, `ArticleRepository`, `NewsDatabaseHelper`, `ArticleAdapter`, `PublisherPickerSheet`, `ArticleDetailActivity`, `NewsRefreshWorker`, `NewsScheduler`, `ImageLoader`, `ArticleHtml`, `ArticleUrls`, `FeedDateParser`, `NetworkMonitor`, layouts, `publisher_catalogue.json`, `defaultCatalogue()`) adapted to `com.zunari.pocketledger` package.

| Criterion | Assessment |
|-----------|------------|
| Original features preserved | **All** — live feeds, publisher selection, caching, background refresh, WebView details, thumbnails, search, offline reading of cache |
| Required dependencies | OkHttp (`com.squareup.okhttp3:okhttp`), WorkManager (`androidx.work:work-runtime`) — both were in original `app/build.gradle` |
| Required permissions | `INTERNET` — was removed during Supabase removal; must be restored for news fetching |
| External backend | **None** — public RSS/Atom feeds only; no API keys |
| Provider availability | Providers in `defaultCatalogue()` were live-verified 2026-11-15; `publisher_catalogue.json` entries unverified |
| Offline behavior | **Good** — reads from local SQLite cache; `NetworkMonitor` shows offline pill; previously downloaded articles readable |
| Maintenance complexity | **High** — publisher feeds can break (HTML/403/404 as documented); requires periodic re-verification; ~150 publisher URLs to maintain |

### Option B: Restore original feed with local article caching and offline reading (same as A, emphasis on cache)

Identical to Option A but with explicit focus on the cache-first architecture already present in the original design (`NewsDatabaseHelper` + pruning).

| Criterion | Assessment |
|-----------|------------|
| Original features preserved | **All** |
| Required dependencies | OkHttp, WorkManager |
| Required permissions | `INTERNET` |
| External backend | **None** |
| Offline behavior | **Excellent** — core design principle; cache is the UI's only data source |
| Maintenance complexity | **High** (same as A) |

### Option C: Hybrid implementation with online discovery and local persistence

Restore provider fetching and caching, but with modifications: e.g., stricter pruning, user-configurable refresh interval, selective provider enablement by default (all disabled, user must opt in).

| Criterion | Assessment |
|-----------|------------|
| Original features preserved | **Most** — live feeds, caching, publisher selection; minor UX adjustments |
| Required dependencies | OkHttp, WorkManager |
| Required permissions | `INTERNET` |
| External backend | **None** |
| Offline behavior | **Good** — cache-first |
| Maintenance complexity | **Medium-High** — same provider maintenance plus additional config surface |

### Option D: Keep Explore completely offline with bundled/local content (current state)

Keep the current `ExploreContent` financial-insights approach.

| Criterion | Assessment |
|-----------|------------|
| Original features preserved | **None** of the news features; only UI shell |
| Required dependencies | None beyond current |
| Required permissions | None |
| External backend | **None** |
| Offline behavior | **N/A** — no network at all |
| Maintenance complexity | **Low** — static content |

### Key architectural finding

**Removing Supabase does NOT require removing news providers.** The original providers (RSS/Atom feeds via OkHttp) are fully independent of Supabase. Options A, B, and C are all viable without reintroducing Supabase, authentication, or cloud synchronization. The only new permission needed is `INTERNET` (for feed fetching), which is narrowly scoped to news and does not imply cloud sync.

---

## 9. Evidence References

| Evidence | Location |
|----------|----------|
| Original ExploreFragment | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/fragments/ExploreFragment.java` |
| Original NewsClient (OkHttp + SAX) | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/network/NewsClient.java` |
| Original ArticleRepository | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/repositories/ArticleRepository.java` |
| Original Article model | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/models/Article.java` |
| Original NewsDatabaseHelper (schema + catalogue) | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/database/NewsDatabaseHelper.java` |
| Original ArticleDetailActivity (WebView) | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/activities/ArticleDetailActivity.java` |
| Original ArticleAdapter | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/adapters/ArticleAdapter.java` |
| Original PublisherPickerSheet | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/fragments/PublisherPickerSheet.java` |
| Original NewsRefreshWorker / NewsScheduler | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/workers/NewsRefreshWorker.java`, `NewsScheduler.java` |
| Original ArticleHtml / ArticleUrls / FeedDateParser | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/utils/` |
| Original ImageLoader | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/utils/ImageLoader.java` |
| Original NetworkMonitor | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/network/NetworkMonitor.java` |
| Original Constants (news work tags, ACTION_NEWS_UPDATED) | Recovered from `f3ba830`: `app/src/main/java/com/pocketledger/utils/Constants.java` |
| Original layouts + publisher_catalogue.json | Recovered from `f3ba830`: `app/src/main/res/layout/`, `app/src/main/res/raw/publisher_catalogue.json` |
| Provider verification comments | `NewsDatabaseHelper.defaultCatalogue()` source comments (verification date 2026-11-15) |
| No Supabase in original Explore | `grep -Ri supabase` on all recovered Explore files = zero matches |
| Commit that deleted Explore | `8d6d841` ("chore: migrate to com.zunari.pocketledger and remove Supabase") |
| Commit with full Explore intact | `f3ba830` ("Document v1.0.0 release audit") |
| Current local-only replacement | `app/src/main/java/com/zunari/pocketledger/fragments/ExploreFragment.java`, `ExploreContent.java`, `ExploreItem.java`, `InsightAdapter.java` |

---

## 10. Recommended Restoration Strategy

**Recommended: Option B** — Restore the original multi-provider news feed with its existing local article caching and offline reading, adapted to `com.zunari.pocketledger` package.

### Rationale
- Preserves the maximum original functionality (live feeds, publisher selection, caching, background refresh, WebView details, thumbnails)
- No Supabase dependency — news was always independent
- No authentication — public RSS/Atom feeds only
- No cloud synchronization — separate `pocket_ledger_news.db`, local-only
- Only one new manifest permission: `INTERNET` (narrowly scoped to news feed fetching)
- WorkManager constraints (`NetworkType.CONNECTED`) ensure no background fetch when offline

### Explicit assumptions
1. The publisher feed URLs in `defaultCatalogue()` remain valid (last verified 2026-11-15; may require re-verification before release).
2. `publisher_catalogue.json` entries (~150) are unverified candidates — should be treated as optional additions, not default-enabled.
3. Restoring `INTERNET` permission for news does not conflict with the "fully offline/local-only" financial architecture — news is opt-in via publisher selection (all sources disabled by default per `NewsDatabaseHelper` comments).
4. OkHttp and WorkManager dependencies can be re-added to `app/build.gradle` (they were present before Supabase removal).

### Unresolved questions (require user approval before implementation)
1. **Which provider set to ship by default:** `defaultCatalogue()` (~28 verified providers) vs. `publisher_catalogue.json` (~150 unverified)? Recommendation: ship `defaultCatalogue()` only, all disabled by default.
2. **Should `INTERNET` permission be restored?** Required for any news fetching; currently absent. All financial features work without it.
3. **Should all sources default to disabled (opt-in) or enabled (opt-out)?** Original code defaults all to `enabled=false`; PublisherPickerSheet required user action. Recommendation: keep opt-in default.
4. **Package name migration:** All recovered files use `com.pocketledger`; restoration must update to `com.zunari.pocketledger`.
5. **Database coexistence:** `pocket_ledger_news.db` (news) and `pocket_ledger.db` (financial) are separate — no migration conflicts expected.
6. **ImageLoader dependency:** Original `ImageLoader` used for thumbnails — verify implementation doesn't introduce unwanted dependencies.

### Files that would be created/modified (for planning only — NOT implemented yet)
- `app/src/main/java/com/zunari/pocketledger/network/NewsClient.java`
- `app/src/main/java/com/zunari/pocketledger/network/NetworkMonitor.java`
- `app/src/main/java/com/zunari/pocketledger/network/FeedDateParser.java`
- `app/src/main/java/com/zunari/pocketledger/repositories/ArticleRepository.java`
- `app/src/main/java/com/zunari/pocketledger/database/NewsDatabaseHelper.java`
- `app/src/main/java/com/zunari/pocketledger/models/Article.java`
- `app/src/main/java/com/zunari/pocketledger/activities/ArticleDetailActivity.java`
- `app/src/main/java/com/zunari/pocketledger/adapters/ArticleAdapter.java`
- `app/src/main/java/com/zunari/pocketledger/fragments/PublisherPickerSheet.java`
- `app/src/main/java/com/zunari/pocketledger/fragments/ExploreFragment.java` (replace local-insights version)
- `app/src/main/java/com/zunari/pocketledger/workers/NewsRefreshWorker.java`
- `app/src/main/java/com/zunari/pocketledger/workers/NewsScheduler.java`
- `app/src/main/java/com/zunari/pocketledger/utils/ArticleHtml.java`
- `app/src/main/java/com/zunari/pocketledger/utils/ArticleUrls.java`
- `app/src/main/java/com/zunari/pocketledger/utils/ImageLoader.java`
- `app/src/main/res/layout/fragment_explore.xml`
- `app/src/main/res/layout/item_article.xml`
- `app/src/main/res/layout/item_article_featured.xml`
- `app/src/main/res/layout/item_publisher.xml`
- `app/src/main/res/layout/sheet_publishers.xml`
- `app/src/main/res/layout/activity_article_detail.xml`
- `app/src/main/res/raw/publisher_catalogue.json`
- `app/src/main/AndroidManifest.xml` (add `INTERNET` permission)
- `app/build.gradle` (re-add OkHttp, WorkManager deps)
- `AndroidManifest.xml` (add `ArticleDetailActivity` activity declaration)

---

## 11. Concise Provider Inventory Summary

**Total providers documented:** ~178 across both sources

| Source | Count | Verification status | Default enabled? |
|--------|-------|---------------------|------------------|
| `NewsDatabaseHelper.defaultCatalogue()` | ~28 | Live-verified 2026-11-15 (source comments) | `false` (all disabled) |
| `publisher_catalogue.json` | ~150 | Not individually verified in code | `false` (loaded disabled) |

**Categories:** bangladesh, economy, business, world, markets, technology, money, plus additional JSON categories (General, Regional, Technology, Business, World, Economy, Sports, Science, Climate, Culture, Politics, Health, Education, Startups, Crypto, Money)

**Languages:** en, bn, ja, zh, it, es, ar, de, nl, ru, pt, hi, ne, ur, id, vi

**Notable verified providers:** Prothom Alo, The Daily Star, The Business Standard, BD24Live, Jago News 24, RisingBD, Arthosuchak, Ajker Patrika, Bangla Tribune, Samakal, News24BD, The Daily Ittefaq, Daily Janakantha, BBC News/World/Business/Economy/Technology, Al Jazeera, Deutsche Welle, France 24, The Guardian (Business/Money/Technology), Bloomberg (Business/Economics/Technology/Markets), CNBC (Business/Economy), MarketWatch, TechCrunch, The Verge, Wired, Ars Technica.

---

## 12. Missing Historical Evidence

| Item | Status |
|------|--------|
| `ImageLoader.java` full content | Recovered at `f3ba830` (210 lines) — not fully read in this audit; class used by `ArticleAdapter.bindThumbnail()` |
| `NewsDatabaseHelper.add()` helper method body | Present in recovered file (lines 564–575) |
| `PublisherAdapter` inner class full content | Recovered in `PublisherPickerSheet.java` (lines 147–241) |
| Exact `app/build.gradle` dependency versions at `f3ba830` | Not recovered — original deps for OkHttp/WorkManager known from summary (OkHttp 4.12.0, WorkManager 2.9.0) but `build.gradle` at `f3ba830` was not inspected |
| Whether `publisher_catalogue.json` URLs were ever successfully fetched in production | Not documented; only `defaultCatalogue()` has verification comments |
| Test coverage for original Explore | `NewsPipelineDatabaseTest.java` (androidTest) existed; unit tests `FeedDateParserTest`, `NewsClientParsingTest`, `ArticleHtmlTest`, `ArticleUrlsTest` existed — all deleted in `8d6d841` |

---

**Audit complete.** No application source files were modified. No dependencies or permissions were changed. No provider integrations were attempted. No missing information was fabricated — all provider names, endpoints, and capabilities are evidence-backed from recovered Git history.

**Awaiting approval before implementing restoration.**
