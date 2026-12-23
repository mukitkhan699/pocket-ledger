# HTML Prototype Analysis — Pocket Ledger UI Redesign

## Source
- **File:** `index.html` (project root, 622 lines)
- **Status:** Unmodified (read-only reference)
- **Screens covered:** Home (Dashboard) + Explore (News & Articles)

---

## Design System Specification

### Color Palette (dark theme)
| Token | Hex | Usage |
|-------|-----|-------|
| `--bg` | `#020b0d` | Main app background |
| `--surface` | `#0c151b` | Card surface |
| `--surface-2` | `#101a21` | Elevated surface |
| `--line` | `rgba(88,174,158,.2)` | Borders/dividers |
| `--muted` | `#9aa8b8` | Secondary text |
| `--text` | `#f5f7fb` | Primary text |
| `--green` | `#10e89d` | Primary accent (income/positive) |
| `--green-2` | `#00c986` | Primary accent darker |
| `--red` | `#ff646c` | Expense/negative |

### Typography
- **Font stack:** `"Noto Sans Bengali", "Noto Sans", "Segoe UI", Arial, sans-serif`
- **Status bar:** 600 12px/1.4 Segoe UI, letter-spacing .05px
- **Welcome:** 11px line-height 1.5 color #b6c1cc
- **Person name:** 16px font-weight 650 line-height 1.25 letter-spacing -.3px
- **Date line:** 11px color #a4afbe
- **Money label:** 13px font-weight 600 color #ccd6dc
- **Amount:** 700 32px/.99 Segoe UI letter-spacing -.9px (white/green/red)
- **Period:** 12px color #bbc5d0
- **Wide row:** 13px font-weight 650
- **Empty title:** 17px font-weight 700 line-height 1.4
- **Empty subtitle:** 13px color #9daaba
- **Savings head:** 13px font-weight 650
- **Saving values label:** 12px color #aab5c2
- **Saving values amount:** 700 22px/1.1 color #22e99f (target: #f6f7fb)
- **No income:** 12px color #a8b3c0
- **Quick Add:** 15px font-weight 700 color #fff
- **Explore title:** 700 24px/1 Segoe UI letter-spacing -.5px
- **Explore subtitle:** 12px color #aeb8c6
- **Category chip:** 10px font-weight 650 color #e0e5ec (selected: #fff font-weight 650)
- **Tag:** 10px font-weight 650 color #10efa0
- **Story title:** 700 12px/1.42 color #f4f5f8 (line-clamp 2)
- **Story summary:** 10px/1.38 color #a3adba (line-clamp 2)
- **Story meta:** 10px color #9daabc
- **Nav label:** 10px
- **Button:** 15px font-weight 700
- **Input:** 12px / 14px

### Spacing & Sizing
| Token | Value | Usage |
|-------|-------|-------|
| `--page-w` | `496px` | App container width (max) |
| Statusbar height | 31px | padding 3px 22px 0 |
| Header home height | 79px | padding 12px 17px 9px 16px |
| Avatar | 47x47px | border-radius 50% |
| Icon button | 45x45px | border-radius 50% |
| Money card height | 120px | border-radius 21px padding 15px 16px |
| Money grid gap | 11px | padding 0 14px |
| Money icon | 30x30px | border-radius 10px |
| Amount font | 32px | line-height .99 |
| Wide row height | 48px | border-radius 28px margin 15px 14px 0 padding 0 16px |
| Lead icon | 26x26px | border-radius 10px |
| Empty state height | 137px | |
| Empty graphic | 72x72px | border-radius 50% |
| Savings min-height | 137px | padding 14px 20px 11px margin 2px 14px 0 border-radius 22px |
| Progress bar | 7px | border-radius 8px |
| Quick Add | height 44px margin 15px 14px 8px border-radius 25px gap 12px |
| Explore header height | 48px | padding 3px 15px 0 gap 12px |
| Explore mark | 40x40px | border-radius 50% |
| Round action | 39x39px | border-radius 50% |
| Searchbar height | 37px | padding 0 12px border-radius 22px margin 8px 15px 0 |
| Categories height | 52px | gap 7px padding 13px 15px 7px |
| Category chip height | 27px | padding 0 11px gap 7px border-radius 18px |
| Story height | 115px | padding 9px 9px 9px 7px gap 15px border-radius 20px |
| Story image | 97px width min-height 95px | border-radius 11px |
| Story arrow | 23x23px | border-radius 50% |
| Tag height | 21px | padding 0 7px margin-bottom 5px border-radius 13px |
| Bottom nav height | 70px | padding 4px border-radius 29px | columns: 5 equal |
| Nav item icon | 23x23px | stroke-width 2.1 |
| Nav item active indicator | 3px height | border-radius 4px |
| Gesture pill | 147x4px | border-radius 5px |
| Toast border-radius | 18px | |
| Modal border-radius | 24px | width min(100%, 410px) |
| Modal close | 34x34px | border-radius 50% |
| Type switch button height | 39px | border-radius 12px |
| Field input height | 43px | padding 0 13px border-radius 12px |
| Save button height | 45px | border-radius 15px |

### Gradients & Effects
- **App bg:** `linear-gradient(160deg, #020b0c 3%, #02090c 50%, #03100e 100%)` + two radial gradients
- **Avatar:** `linear-gradient(145deg, #085c43, #087954 55%, #034c3e)` + border `rgba(22,231,154,.35)` + shadow
- **Money card (income):** `linear-gradient(135deg, rgba(8,77,57,.88), rgba(4,41,36,.86) 55%, rgba(4,25,28,.95))` border `rgba(53,200,154,.31)`
- **Money card (expense):** `linear-gradient(135deg, rgba(81,27,40,.9), rgba(37,23,35,.9) 54%, rgba(19,18,27,.98))` border `rgba(211,78,93,.3)`
- **Wide row:** `linear-gradient(110deg, rgba(17,43,43,.9), rgba(12,20,26,.95) 76%)` border `rgba(115,202,186,.2)`
- **Savings:** `linear-gradient(135deg, rgba(10,48,41,.96), rgba(8,24,25,.97) 74%)` border `rgba(45,196,146,.23)`
- **Quick Add:** `linear-gradient(105deg, #12e9a1, #00bd79 72%, #05a96f)` + shadow `0 4px 21px rgba(0,227,151,.17)`
- **Bottom nav:** `linear-gradient(115deg, rgba(15,34,36,.97), rgba(10,16,22,.98) 66%, rgba(13,24,28,.96))` border `rgba(95,169,157,.17)`
- **Nav active:** `linear-gradient(145deg, rgba(1,84,61,.56), rgba(0,45,37,.45))` + indicator `#0fea9b`
- **Category selected:** `linear-gradient(100deg, #12e99c, #00ae74)` border `rgba(23,247,164,.48)`

### Shared Components
| Component | Used in Home | Used in Explore |
|-----------|-------------|-----------------|
| Status bar | Yes | Yes |
| Bottom nav (5 items) | Yes | Yes |
| Avatar/header | Yes | No |
| Money cards | Yes | No |
| Wide row buttons | Yes | No |
| Search bar | No | Yes |
| Category filter chips | No | Yes |
| Story cards (article list) | No | Yes |
| Empty state | Yes | Yes |
| Quick add / actions | Yes | Yes |

---

## Screen Differences

| Aspect | Home | Explore |
|--------|------|---------|
| Header | Avatar + greeting + name + date + notifications | Explore mark + title/subtitle + search/feed/refresh actions |
| Scroll content | Money grid, wide rows, empty/savings, quick add | Search bar, category chips, story list |
| Primary color usage | Green (income) + Red (expense) | Green accent throughout |
| Interactive elements | Quick Add button, wide rows | Search input, filter button, category chips, story arrows, refresh |

---

## Current Android Project State

**Package:** `com.zunari.pocketledger`

**Existing fragments:**
- `DashboardFragment` — current home screen with metric cards, charts, savings, recent transactions
- `ExploreFragment` — news feed with category tabs, search, refresh, article list (dark theme)
- `TransactionsFragment`, `ReportsFragment`, `SettingsFragment`, `ToolsFragment`

**Existing activities:**
- `MainActivity` — bottom nav with 5 destinations (Dashboard, Transactions, Explore, Tools, Settings)
- `EditTransactionActivity`, `TransactionDetailActivity`, etc.

**Current resources:**
- `colors.xml` — light theme + dark explore colors already defined
- `dimens.xml` — spacing, typography, radii
- `styles.xml` — Material3-based widget styles
- `menu_bottom_nav.xml` — 5 bottom nav items

**News architecture (recently restored):**
- `NewsClient` (OkHttp + SAX RSS/Atom parser)
- `ArticleRepository` (parallel fetching, dedup, cache pruning)
- `NewsDatabaseHelper` (separate `pocket_ledger_news.db`)
- `ArticleDetailActivity` (security-hardened WebView)
- `ArticleAdapter`, `PublisherPickerSheet`, `NewsRefreshWorker`, `NewsScheduler`
- `publisher_catalogue.json` — 35 verified providers, all disabled by default

---

## Implementation Plan

### Phase 1: Analysis (this document)
### Phase 2: Design System Resources
- New dark color palette matching prototype
- New dimension tokens matching prototype
- New styles for prototype components
- Drawables for icons/illustrations

### Phase 3: Home Screen Reproduction
- Rewrite `fragment_dashboard.xml` to match prototype
- Update `DashboardFragment.java` to use new layout + real data

### Phase 4: Explore Screen Reproduction
- Rewrite `fragment_explore.xml` to match prototype
- Update `ExploreFragment.java` to use new layout + real news data

### Phase 5-7: Remaining Screens
- Transactions, Tools, Settings redesign using shared design system

### Phase 8-9: Visual verification + CI testing

---

## Evidence References
- `index.html` — full source (622 lines, project root)
- `app/src/main/res/values/colors.xml` — current colors to be extended
- `app/src/main/res/values/dimens.xml` — current dimensions to be extended
- `app/src/main/res/values/styles.xml` — current styles to be extended
- `app/src/main/java/com/zunari/pocketledger/fragments/DashboardFragment.java` — current home impl
- `app/src/main/java/com/zunari/pocketledger/fragments/ExploreFragment.java` — current news impl
