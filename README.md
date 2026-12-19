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
- When a Dynamic item is overspent, its card grows a **Penalise next month** button. Tap it to deduct this month's overspend from that item's budget next month; tap again to undo. Underspend never carries, and the card shows any amount carried in.
- Delete an item from its edit dialog (also deletes its payments, after confirmation).
- Editing an item never touches its recorded payments.

**Expenses**
- Add an expense to any DYNAMIC item, with an optional note. FIXED items have no amount field.
- An UNDO snackbar appears right after adding.
- Each dynamic item card has a small **▾** dropdown showing its last 5 payments. Tap a payment to edit its amount, note or date, or tap the red **−** beside it to delete it (with confirmation). There is no separate history page.
- All entry dialogs use outlined Material fields with a ₹ prefix, and mark required fields with inline errors.

**Income**
- Tap **Edit income** on the green card. The new value applies to the current month.
- A month you haven't edited automatically keeps the previous month's income, so you only change it when your pay changes.
- The green card shows income and the unallocated remainder (income minus all budget quotas).

**Month browsing**
- The green tile shows the month by name (e.g. December 2026) with ◀ ▶ arrows. Tap the name to jump to any month that has data.
- Past months are read-only: you see each item's spent, left and that month's payments, and Stats follows the chosen month. Editing and adding are only possible in the current month.
- The view returns to the current month on its own when a new month starts.

**Single page**
- Filter the item list with the **All / Fixed / Dynamic** chips above it. There is no three-dot menu. Everything is on the home screen: the Stats, Backup and Restore buttons sit under **+ Add budget item**.

**Stats** (button: Stats; follows the month you are viewing)
- Spent so far, number of expenses, average per day, biggest spending day, and Dynamic spent vs budget.
- **By item:** ranked spend with share bars, plus how each item compares with the previous month.
- **Weekly dynamic spending:** one labelled bar per week (days 1-7, 8-14, ...) with a dashed mark for that week's allowance (Dynamic budget / days in month, times the days in the week). Weeks over it are red.
- **Overspend report:** which Dynamic items went over their monthly budget, in how many months, by how much in total, and how many of those you penalised.

**Backup** (buttons: Backup / Restore)
- Export all data to JSON and import it back through Android's file picker (Storage Access Framework). Import replaces all current data and validates the file first.

**App identity:** the app is named Budgetly and has a gold rupee coin on teal launcher icon (adaptive, with a monochrome variant for themed icons).

**Not built yet:** reminders, a year overview, renaming items, moving a payment to another category, CSV export.

## Project layout

| Module | Contents |
|---|---|
| `core-quota` | Pure Java: quota math, stats, JSON backup codec, JUnit 5 tests. Needs no Android SDK. |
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
