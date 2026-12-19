# Budgetly (QuotaFlow)

A personal monthly budget and **dynamic daily-quota** tracker for Android, written in Java. All data stays on the phone.

## What the app can do

**Daily quota**
- Divides each DYNAMIC item's remaining budget (`monthlyQuota - spentInMonth`) by the days left in the month, including today (minimum 1). Handles 28/29/30/31-day months and leap years.
- Overspending lowers future daily quotas (can go negative and is flagged); underspending raises them.
- Shows the total daily quota and "left today".
- "Today" follows the phone's local timezone (not UTC), and the home screen refreshes itself at local midnight, even if the app stays open.
- Overspend is not clamped: remaining and daily quota go negative and show in red. The total daily quota nets all dynamic items together.
- FIXED items (rent, subscriptions) are excluded from the daily division and have no spend tracking.

**Budget items**
- First launch shows a setup dialog: enter your monthly income, then choose generic starter categories (Rent, Groceries, Transport, ... all at ₹0 for you to fill in), start empty, or restore a backup. No personal data is pre-filled.
- Add new items (name, monthly quota, Fixed or Dynamic) with the **+ Add budget item** button at the bottom of the home screen.
- Tap an item to edit its monthly quota or switch it between Fixed and Dynamic. The quota recalculates immediately.
- Delete an item from its edit dialog (also deletes its payments, after confirmation).
- Editing an item never touches its recorded payments.

**Expenses**
- Add an expense to any DYNAMIC item, with an optional note. FIXED items have no amount field.
- An UNDO snackbar appears right after adding.
- Each dynamic item card has a small **▾** dropdown showing its last 5 payments. Tap a payment to edit its amount, note or date, or to delete it. There is no separate history page.

**Income**
- Set a global default monthly income and override it for a single month.
- The home screen shows income and the unallocated remainder.

**Assets & commitments** (menu: Assets & commitments)
- The unallocated amount (income minus all budget quotas) is treated as money for assets, kept separate from the daily quota.
- Add recurring commitments (RD, SIP, ...) with a planned monthly amount. Shows committed total, remaining buffer (red label if over-committed), paid so far and still pending.
- Tap a commitment to mark it paid (with the actual amount), unmark it, edit or delete it. Paid status is tracked per month.
- Included in JSON backup; older backups without commitments still import. Stores only names and amounts, never account or folio numbers.

**Holdings & net worth** (menu: Holdings & net worth)
- Track assets manually (RD, FD, mutual funds, gold...) with an asset class (Equity, Debt, Gold, Other), the invested amount and the current value.
- Shows net worth, total gain or loss (amount and %), and the asset mix by class. Tap a holding to update its value quickly, or edit/delete it.
- Included in JSON backup. Values are entered by hand; there is no live market data and no account numbers are stored.

**Stats**
- Spent so far, number of expenses, average per day, projected month-end spend, biggest spending day.
- Dynamic budget verdict (on track or overshoot), per-item spend share, and a last-7-days chart.

**Backup**
- Export all data to JSON and import it back through Android's file picker (Storage Access Framework). Import replaces all current data and validates the file first.

**App identity:** the app is named Budgetly and has a gold rupee coin on teal launcher icon (adaptive, with a monochrome variant for themed icons).

**Not built yet:** reminders, browsing previous months, renaming items, moving a payment to another category, CSV export.

## Project layout

| Module | Contents |
|---|---|
| `core-quota` | Pure Java: quota math, stats, JSON backup codec, JUnit 5 tests (54). Needs no Android SDK. |
| `app-android` | Android app: Room database, Material 3 XML UI. |

The `pom.xml` and `src/` in the root are a leftover IntelliJ Maven skeleton and are not used.

## Building

Requirements: JDK 17+. The Gradle wrapper is pinned to 9.1.0 (AGP 9.0.1). Room uses `annotationProcessor`, so no Kotlin/KSP is needed.

```
./gradlew :core-quota:test          # core logic and tests; no Android SDK needed
./gradlew :app-android:assembleDebug  # needs the Android SDK (ANDROID_HOME or local.properties)
```

The app module is only included when an Android SDK is detected (see `settings.gradle`).

**CI:** `.github/workflows/build.yml` runs the core tests and `assembleDebug` on every push, then uploads the APK as the `quotaflow-debug-apk` artifact. Download it from the Actions run and sideload it on your phone.

## Tech notes

- `minSdk` 26, `compileSdk`/`targetSdk` 36.
- Money uses `BigDecimal` (2 decimals, half-even rounding).
- The package/application ID is `com.quotaflow.app`.
