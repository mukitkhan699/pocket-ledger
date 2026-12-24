# Phase 8 UI Audit — Secondary Screens

**Date:** 2026-12-24
**Scope:** All secondary screens (non-main-nav primary screens)
**Status:** Read-only audit — no implementation changes made

---

## 1. Complete Screen Inventory

| Screen | Layout File | Java/Kotlin File | Navigable From | Status |
|--------|------------|------------------|----------------|--------|
| Dashboard (Home) | `fragment_dashboard.xml` | `DashboardFragment.java` | Bottom nav (nav_dashboard) | Redesigned (dark theme) |
| Transactions | `fragment_transactions.xml` | (fragment in MainActivity) | Bottom nav (nav_transactions) | Redesigned (dark theme) |
| Explore | `fragment_explore.xml` | `ExploreFragment.java` | Bottom nav (nav_explore) | Redesigned (dark theme) |
| Tools | `fragment_tools.xml` | `ToolsFragment.java` | Bottom nav (nav_tools) | Redesigned (dark theme) |
| Settings | `fragment_settings.xml` | `SettingsFragment.java` | Bottom nav (nav_settings) | Redesigned (dark theme) |
| Categories | `activity_categories.xml` | `CategoriesActivity.java` | Tools > Categories card; Dashboard wide row | Redesigned (dark theme) |
| Category Edit | `dialog_category_edit.xml` | (in CategoriesActivity) | Categories > edit/delete | Redesigned (dark theme modal) |
| Loans | `activity_loans.xml` | `LoansActivity.java` | Tools > Loans card | Redesigned (dark theme) |
| Loan Detail | `activity_loan_detail.xml` | `LoanDetailActivity.java` | Loans list item | Redesigned (dark theme) |
| Edit Loan | `activity_edit_loan.xml` | `EditLoanActivity.java` | Loan Detail > edit | Redesigned (dark theme) |
| Repayment Dialog | `dialog_repayment.xml` | (in LoanDetailActivity) | Loan Detail > add repayment | Redesigned (dark theme modal) |
| Add/Edit Transaction | `activity_edit_transaction.xml` | `EditTransactionActivity.java` | Dashboard quick add; Transactions list | **NOT redesigned** (light theme) |
| Transaction Detail | `activity_transaction_detail.xml` | (Activity) | Transactions list item | **NOT redesigned** (light theme) |
| Backup/Restore | `activity_backup.xml` | `BackupActivity.java` | Settings > Backup & restore row | **NOT redesigned** (light theme) |
| Reports | `fragment_reports.xml` | (fragment) | Not in bottom nav | **NOT redesigned** (light theme) |

---

## 2. Existing Functionality

### Core Financial Features (All Operational)
- **Transactions:** Add, edit, view, filter by type/category/date, delete, empty state, search
- **Categories:** Create, edit (name, type, icon, color, food flag), delete with confirmation, filter by type, empty state
- **Loans:** Create (borrowed/lent), view detail (person, principal, repaid, remaining, date, notes), edit, delete, record repayments, delete repayments
- **Dashboard:** Greeting, date, user name, avatar, income/expense totals, wide rows (category, recent transactions), savings progress, quick add to transaction form
- **Backup/Restore:** JSON export, CSV export, restore from file, last backup timestamp, restore confirmation dialog
- **Settings:** Theme selection (dark/light/system), version, developer info
- **Explore:** News article feed from user-enabled publishers, category tabs, search, offline indicator, loading states, multiple empty states (no publishers, no articles, empty category, no search results)

### Architecture
- Local-only SQLite (DatabaseHelper v3) — sole source of truth
- No authentication, no Supabase, no cloud sync
- Financial DB (`pocket_ledger.db`) and news DB (`pocket_ledger_news.db`) are isolated
- Backup/restore is purely local (file picker based)
- All repositories use `LocalAccount` for user-scoped data access

---

## 3. Visual Inconsistencies

### Critical — Theme Mismatch (Light vs Dark Prototype)

The following screens use `@color/background` (`#F5F7F8` light gray) instead of `@drawable/bg_pl_app` (`#020b0c` dark prototype background):

1. **`activity_edit_transaction.xml`** (line 6): `android:background="@color/background"` — entire screen is light-themed, inconsistent with Dashboard/Transactions/Explore/Tools/Settings dark theme
2. **`activity_backup.xml`** (line 6): `android:background="@color/background"` — same issue
3. **`activity_transaction_detail.xml`** (line 6): `android:background="@color/background"` — same issue

These three screens break the visual consistency of the prototype dark theme. When a user navigates from Dashboard (dark) to Add Transaction (light), there is a jarring theme flash.

### Header Design Inconsistency

Redesigned screens (Dashboard, Transactions, Explore, Tools, Settings, Categories, Loans, Loan Detail, Edit Loan) use the prototype header pattern:
- `ImageButton` back button (45dp, `bg_pl_quick_add` background, `ic_arrow_back`, tinted `#f5f7fb`)
- `TextView` title (31sp bold, `#f5f7fb`)
- Optional action buttons (edit, delete, etc.)

Non-redesigned screens use a different header pattern:
- `activity_edit_transaction.xml`: `bg_toolbar_icon` background, `@color/text_primary` tint, 42dp buttons
- `activity_backup.xml`: same pattern
- `activity_transaction_detail.xml`: same pattern

### Empty State Inconsistency

Redesigned screens use `bg_pl_empty_graphic` (72dp) with `#f5f7fb` title and `#9aa8b8` subtitle. Non-redesigned screens vary:
- `view_empty_transactions.xml`: 54dp icon, `@color/text_tertiary` tint, standard PocketLedger text appearances
- `item_empty_state.xml`: 72dp graphic but `#f5f7fb` title with `lineHeight="24sp"`

### Color Usage

Redesigned screens use prototype design system colors (`pl_text`, `pl_muted`, `pl_green`, `pl_red`, etc.) as hardcoded hex values (`#f5f7fb`, `#9aa8b8`, `#10e89d`, `#ff646c`). Non-redesigned screens use standard theme colors (`text_primary`, `text_secondary`, `primary_green`, `expense`, etc.).

---

## 4. Broken or Incomplete Navigation

### Missing Bottom Nav Destination
- **Reports** screen exists (`fragment_reports.xml`) but is **not in the bottom navigation** (`menu_bottom_nav.xml` has 5 items: Dashboard, Transactions, Explore, Tools, Settings). There is no way to reach Reports from the main navigation.

### Tools Screen "Coming Soon"
- `fragment_tools.xml` has only 2 cards (Categories, Loans) plus a "Coming Soon" placeholder. No additional tools are accessible.

### Dashboard Navigation Gaps
- Dashboard wide row "Category" navigates to CategoriesActivity (correct)
- Dashboard "View All Transactions" opens Transactions via MainActivity (correct)
- Dashboard quick add opens EditTransactionActivity (correct)
- **No navigation to Reports, Backup, or Settings from Dashboard**

### Settings Navigation
- Settings > Theme opens a dialog (correct)
- Settings > Backup & restore opens BackupActivity (correct)
- Settings > Version/Developer are read-only (correct)

### Loan Navigation Chain
- Loans list → Loan Detail → Edit Loan / Add Repayment (all correct)
- Loan Detail has edit and delete buttons (correct)

### Transaction Navigation Chain
- Transactions list → Transaction Detail → Edit Transaction (correct)
- Dashboard quick add → Edit Transaction (correct)

---

## 5. Findings by Severity

### Critical (P0)

| ID | Finding | Location | Impact |
|----|---------|----------|--------|
| C1 | **Light theme background on transaction edit screen** | `activity_edit_transaction.xml:6` — `android:background="@color/background"` | Jarring theme flash when navigating from dark Dashboard to light add/edit form. Breaks prototype dark theme consistency. |
| C2 | **Light theme background on backup screen** | `activity_backup.xml:6` — `android:background="@color/background"` | Same theme inconsistency when navigating from Settings (dark) to Backup (light). |
| C3 | **Light theme background on transaction detail screen** | `activity_transaction_detail.xml:6` — `android:background="@color/background"` | Same theme inconsistency when viewing transaction details. |

### High (P1)

| ID | Finding | Location | Impact |
|----|---------|----------|--------|
| H1 | **Reports not accessible from bottom navigation** | `menu_bottom_nav.xml` — 5 items, no Reports | Reports screen exists but is unreachable from primary navigation. Users cannot access financial reports. |
| H2 | **Tools screen "Coming Soon" placeholder** | `fragment_tools.xml:193-209` | Only Categories and Loans cards are functional. No additional tools despite "Coming Soon" placeholder. |

### Medium (P2)

| ID | Finding | Location | Impact |
|----|---------|----------|--------|
| M1 | **Inconsistent header design across screens** | Multiple layouts | Redesigned screens use prototype header (back button + title + actions, 31sp bold title). Non-redesigned screens use a different pattern (42dp buttons, Section text appearance, light theme tints). Creates visual discontinuity. |
| M2 | **No loading states on non-Explore screens** | All screens except `fragment_explore.xml` | Only Explore has a loading state (`loadingState` ProgressBar). Other screens show content immediately or empty states without loading feedback. |
| M3 | **Inconsistent empty state designs** | `view_empty_transactions.xml`, `item_empty_state.xml`, per-screen empty states | Some use 54dp icons, others 72dp. Some use `@color/text_tertiary`, others `#9daaba` or `#9aa8b8`. No unified empty state component. |

### Low (P3)

| ID | Finding | Location | Impact |
|----|---------|----------|--------|
| L1 | **Minor spacing inconsistencies** | Multiple layouts | Redesigned screens use 14dp margins, non-redesigned use `@dimen/screen_padding` (16dp). Minor but noticeable. |
| L2 | **Missing `android:layout_width` on ImageView** | `item_wide_row_category.xml:35` — blank line between `layout_height` and `contentDescription` | The ImageView at line 32-39 appears to be missing `android:layout_width`. May compile but could cause layout issues. |
| L3 | **Hardcoded prototype colors vs theme colors** | Multiple layouts | Redesigned screens use hardcoded hex (`#f5f7fb`, `#9aa8b8`) instead of theme color references (`@color/pl_text`). Makes future theming changes harder. |
| L4 | **No content descriptions on some navigation icons** | `menu_bottom_nav.xml` | Bottom nav items lack `android:contentDescription`, reducing accessibility. |

---

## 6. Recommended Implementation Order

### Phase 8A — Critical Fixes (P0) — Do First

1. **Fix `activity_edit_transaction.xml`**: Change `android:background="@color/background"` to `android:background="@drawable/bg_pl_app"`; update header to match prototype dark theme pattern (back button + title + save button).
2. **Fix `activity_backup.xml`**: Change `android:background="@color/background"` to `android:background="@drawable/bg_pl_app"`; update header to match prototype pattern.
3. **Fix `activity_transaction_detail.xml`**: Change `android:background="@color/background"` to `android:background="@drawable/bg_pl_app"`; update header to match prototype pattern.

### Phase 8B — High Priority (P1)

4. **Add Reports to bottom navigation**: Add `nav_reports` item to `menu_bottom_nav.xml` between Transactions and Explore (or after Tools). Ensure `ExploreNavigationTest` still passes (it checks Transactions < Explore < Tools order).
5. **Implement additional Tools screen options**: Replace "Coming Soon" placeholder with functional tool cards (e.g., Reports, Data Management, About).

### Phase 8C — Medium Priority (P2)

6. **Add loading states to non-Explore screens**: Add ProgressBar loading overlays to Categories, Loans, Transactions, Edit screens.
7. **Unify empty state design**: Create a reusable empty state component and apply to all screens.
8. **Standardize header design**: Apply prototype header pattern to all remaining non-redesigned screens.

### Phase 8D — Low Priority (P3)

9. **Fix `item_wide_row_category.xml`**: Add missing `android:layout_width` attribute to ImageView.
10. **Replace hardcoded colors with theme references**: Migrate hardcoded hex colors to `@color/pl_*` references.
11. **Add content descriptions to bottom nav items**: Improve accessibility.

---

## 7. Constraints Preserved

- No SQLite schema changes
- No mock data
- No Supabase, authentication, or cloud sync
- Native Java/XML only
- All existing financial data, repositories, DAOs, and calculations preserved
- `PROJECT_PROGRESS.md` remains untracked and excluded from commits

---

## 8. Files Not Yet Redesigned (Require Phase 8 Work)

| File | Current Theme | Action |
|------|--------------|--------|
| `activity_edit_transaction.xml` | Light (`@color/background`) | Redesign to dark prototype |
| `activity_backup.xml` | Light (`@color/background`) | Redesign to dark prototype |
| `activity_transaction_detail.xml` | Light (`@color/background`) | Redesign to dark prototype |
| `fragment_reports.xml` | Light (`Widget.PocketLedger.Card`, `@color/background`) | Redesign to dark prototype + add to nav |
| `view_empty_transactions.xml` | Mixed | Unify empty state design |
| `item_empty_state.xml` | Mixed | Unify empty state design |
