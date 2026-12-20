package com.quotaflow.app;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.core.widget.NestedScrollView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.quotaflow.app.data.BudgetRepository;
import com.quotaflow.app.data.ExpenseEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;

/** Bottom sheet calendar: pick a month, see a spend heat-map of its days, tap a day for its payments. */
final class CalendarSheet {
    private final Activity activity;
    private final BudgetRepository repo;
    private final ExecutorService io;
    private final Map<String, String> names;
    private final LocalDate earliestDate;
    private final YearMonth earliest;
    private final YearMonth latest;
    private final Consumer<YearMonth> onGo;
    private final BottomSheetDialog dialog;
    private final Map<LocalDate, List<String>> lines = new HashMap<>();
    private final Map<LocalDate, BigDecimal> totals = new HashMap<>();
    private YearMonth selected;
    private int year;
    private TextView yearLabel;
    private TextView detailTitle;
    private LinearLayout detailLines;
    private MaterialButton go;
    private MonthGridView months;
    private DayHeatView days;
    private int loadToken;

    CalendarSheet(Activity activity, BudgetRepository repo, ExecutorService io, Map<String, String> names,
            LocalDate earliestDate, YearMonth latest, YearMonth viewed, Consumer<YearMonth> onGo) {
        this.activity = activity;
        this.repo = repo;
        this.io = io;
        this.names = names;
        this.earliestDate = earliestDate;
        this.earliest = YearMonth.from(earliestDate);
        this.latest = latest;
        this.selected = viewed;
        this.year = viewed.getYear();
        this.onGo = onGo;
        this.dialog = new BottomSheetDialog(activity);
    }

    void show() {
        int pad = UiUtil.dp(activity, 20);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, UiUtil.dp(activity, 8), pad, pad);

        LinearLayout yearRow = new LinearLayout(activity);
        yearRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView prev = arrow("◀");
        TextView next = arrow("▶");
        yearLabel = new TextView(activity);
        yearLabel.setGravity(Gravity.CENTER);
        yearLabel.setTextSize(20);
        yearLabel.setTypeface(yearLabel.getTypeface(), Typeface.BOLD);
        yearRow.addView(prev);
        yearRow.addView(yearLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        yearRow.addView(next);
        box.addView(yearRow);

        months = new MonthGridView(activity, earliest, latest, selected, m -> {
            selected = m;
            loadDays();
        });
        box.addView(months, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        days = new DayHeatView(activity, this::showDay);
        LinearLayout.LayoutParams dayLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dayLp.topMargin = UiUtil.dp(activity, 12);
        box.addView(days, dayLp);

        TextView key = new TextView(activity);
        key.setText("Tinted = spent (darker = more) · grey cell = nothing spent · faint = outside your history");
        key.setTextSize(11);
        key.setTextColor(MaterialColors.getColor(key, com.google.android.material.R.attr.colorOnSurfaceVariant));
        key.setPadding(0, UiUtil.dp(activity, 6), 0, 0);
        box.addView(key);

        detailTitle = new TextView(activity);
        detailTitle.setTextSize(15);
        detailTitle.setTypeface(detailTitle.getTypeface(), Typeface.BOLD);
        detailTitle.setPadding(0, UiUtil.dp(activity, 12), 0, UiUtil.dp(activity, 4));
        box.addView(detailTitle);
        detailLines = new LinearLayout(activity);
        detailLines.setOrientation(LinearLayout.VERTICAL);
        box.addView(detailLines);

        go = new MaterialButton(activity);
        go.setOnClickListener(v -> {
            dialog.dismiss();
            onGo.accept(selected);
        });
        Springs.squish(go);
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        goLp.topMargin = UiUtil.dp(activity, 16);
        box.addView(go, goLp);

        prev.setOnClickListener(v -> changeYear(year - 1));
        next.setOnClickListener(v -> changeYear(year + 1));
        updateYearLabel(prev, next);

        NestedScrollView scroll = new NestedScrollView(activity);
        scroll.addView(box);
        dialog.setContentView(scroll);
        dialog.setOnShowListener(d -> {
            BottomSheetBehavior<?> b = dialog.getBehavior();
            b.setSkipCollapsed(true);
            b.setState(BottomSheetBehavior.STATE_EXPANDED);
            Springs.riseIn(box, 28);
        });
        dialog.show();
        loadDays();
    }

    private TextView arrow(String glyph) {
        TextView t = new TextView(activity);
        t.setText(glyph);
        t.setGravity(Gravity.CENTER);
        t.setTextSize(16);
        t.setTextColor(MaterialColors.getColor(t, com.google.android.material.R.attr.colorOnSurfaceVariant));
        t.setLayoutParams(new LinearLayout.LayoutParams(UiUtil.dp(activity, 48), UiUtil.dp(activity, 48)));
        Springs.squish(t);
        return t;
    }

    private void changeYear(int y) {
        if (y < earliest.getYear() || y > latest.getYear()) {
            return;
        }
        year = y;
        months.setYear(y);
        View row = (View) yearLabel.getParent();
        updateYearLabel((TextView) ((LinearLayout) row).getChildAt(0), (TextView) ((LinearLayout) row).getChildAt(2));
    }

    private void updateYearLabel(TextView prev, TextView next) {
        yearLabel.setText(String.valueOf(year));
        prev.setAlpha(year > earliest.getYear() ? 1f : 0.25f);
        next.setAlpha(year < latest.getYear() ? 1f : 0.25f);
    }

    private void loadDays() {
        int token = ++loadToken;
        YearMonth month = selected;
        go.setText("Open " + month.getMonth().getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + month.getYear());
        io.execute(() -> {
            Map<String, List<ExpenseEntity>> byItem = repo.loadMonthExpenses(month);
            Map<LocalDate, BigDecimal> dayTotals = new HashMap<>();
            Map<LocalDate, Map<String, BigDecimal>> dayItems = new HashMap<>();
            Map<LocalDate, Map<String, Integer>> dayCounts = new HashMap<>();
            BigDecimal sum = BigDecimal.ZERO;
            int count = 0;
            for (Map.Entry<String, List<ExpenseEntity>> en : byItem.entrySet()) {
                String name = names.getOrDefault(en.getKey(), en.getKey());
                for (ExpenseEntity e : en.getValue()) {
                    dayTotals.merge(e.date, e.amountInr, BigDecimal::add);
                    dayItems.computeIfAbsent(e.date, k -> new java.util.LinkedHashMap<>())
                            .merge(name, e.amountInr, BigDecimal::add);
                    dayCounts.computeIfAbsent(e.date, k -> new HashMap<>()).merge(name, 1, Integer::sum);
                    sum = sum.add(e.amountInr);
                    count++;
                }
            }
            Map<LocalDate, List<String>> dayLines = new HashMap<>();
            for (Map.Entry<LocalDate, Map<String, BigDecimal>> day : dayItems.entrySet()) {
                List<String> rows = new ArrayList<>();
                for (Map.Entry<String, BigDecimal> item : day.getValue().entrySet()) {
                    int n = dayCounts.get(day.getKey()).get(item.getKey());
                    rows.add(item.getKey() + "  " + UiUtil.money(item.getValue())
                            + (n > 1 ? "  · " + n + " payments" : ""));
                }
                dayLines.put(day.getKey(), rows);
            }
            BigDecimal total = sum;
            int n = count;
            activity.runOnUiThread(() -> {
                if (token != loadToken) {
                    return;
                }
                totals.clear();
                totals.putAll(dayTotals);
                lines.clear();
                lines.putAll(dayLines);
                days.setMonth(month, dayTotals, month.equals(earliest) ? earliestDate : null);
                detailLines.removeAllViews();
                detailTitle.setText(n == 0 ? "No payments in this month"
                        : UiUtil.money(total) + " across " + n + (n == 1 ? " payment" : " payments")
                                + " · tap a day");
            });
        });
    }

    private void showDay(LocalDate d) {
        detailLines.removeAllViews();
        BigDecimal total = totals.get(d);
        detailTitle.setText(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " "
                + d.getDayOfMonth() + (total == null ? " · nothing spent" : " · " + UiUtil.money(total)));
        List<String> rows = lines.get(d);
        if (rows != null) {
            for (String r : rows) {
                TextView t = new TextView(activity);
                t.setText(r);
                t.setTextSize(14);
                t.setPadding(0, UiUtil.dp(activity, 3), 0, UiUtil.dp(activity, 3));
                detailLines.addView(t);
                Springs.riseIn(t, 12);
            }
        }
    }
}
