package com.quotaflow.app;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.quotaflow.app.data.BudgetRepository;
import com.quotaflow.core.MonthStats;
import com.quotaflow.core.MonthStats.DaySpend;
import com.quotaflow.core.MonthStats.ItemSpend;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StatsActivity extends AppCompatActivity {
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stats);
        UiUtil.applySystemBarInsets(findViewById(R.id.root));
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        YearMonth now = YearMonth.now();
        String extra = getIntent().getStringExtra("month");
        YearMonth month = extra == null ? now : YearMonth.parse(extra);
        toolbar.setTitle("Stats · " + UiUtil.monthName(month));
        toolbar.setNavigationOnClickListener(v -> finish());
        content = findViewById(R.id.content);

        BudgetRepository repo = new BudgetRepository(getApplicationContext());
        io.execute(() -> {
            LocalDate today = month.isBefore(now) ? month.atEndOfMonth() : LocalDate.now();
            MonthStats stats = repo.loadStats(today);
            List<MonthStats.ItemOverspend> overspend = repo.loadOverspendReport(month);
            runOnUiThread(() -> render(stats, overspend, month));
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    private void render(MonthStats s, List<MonthStats.ItemOverspend> overspend, YearMonth month) {
        content.removeAllViews();

        LinearLayout total = card(true);
        total.addView(label("SPENT THIS MONTH", true));
        total.addView(value(UiUtil.money(s.totalSpentInr()), 34));
        total.addView(label(s.expenseCount() + " expense" + (s.expenseCount() == 1 ? "" : "s"), false));

        LinearLayout pace = card(false);
        pace.addView(label("PACE", true));
        pace.addView(line("Average per day", UiUtil.money(s.avgDailySpendInr())));
        if (s.busiestDay() != null) {
            pace.addView(line("Biggest day", UiUtil.money(s.busiestDay().spentInr())
                    + " · " + shortDate(s.busiestDay().date())));
        }

        LinearLayout dynamic = card(false);
        dynamic.addView(label("DYNAMIC BUDGET", true));
        dynamic.addView(line("Spent / budget", UiUtil.money(s.dynamicSpentInr())
                + " / " + UiUtil.money(s.dynamicBudgetInr())));

        LinearLayout byItem = card(false);
        byItem.addView(label("BY ITEM", true));
        if (s.byItem().isEmpty()) {
            byItem.addView(label("No spending yet", false));
        }
        for (ItemSpend is : s.byItem()) {
            byItem.addView(bar(is.item().name(), UiUtil.money(is.spentInr()) + " · " + is.sharePercent() + "%",
                    is.sharePercent()));
            if (is.previousSpentInr().signum() > 0) {
                BigDecimal diff = is.spentInr().subtract(is.previousSpentInr());
                TextView cmp = label(diff.signum() == 0 ? "Same as " + UiUtil.monthName(month.minusMonths(1))
                        : (diff.signum() > 0 ? "▲ " : "▼ ") + UiUtil.money(diff.abs())
                                + (diff.signum() > 0 ? " more" : " less") + " than " + UiUtil.monthName(month.minusMonths(1)), false);
                cmp.setTextSize(11);
                cmp.setTextColor(MaterialColors.getColor(cmp, diff.signum() > 0
                        ? com.google.android.material.R.attr.colorError
                        : com.google.android.material.R.attr.colorOnSurfaceVariant));
                byItem.addView(cmp);
            }
        }

        LinearLayout daily = card(false);
        daily.addView(label("WEEKLY DYNAMIC SPENDING", true));
        List<WeeklyChartView.Week> weeks = WeeklyChartView.weeks(s.dailyDynamic(), s.dailyQuotaInr(), month.lengthOfMonth());
        int overWeeks = 0;
        for (WeeklyChartView.Week w : weeks) {
            if (w.isOver()) {
                overWeeks++;
            }
        }
        daily.addView(label(overWeeks == 0 ? "Within your weekly allowance so far."
                : "Over your weekly allowance in " + overWeeks + " of " + weeks.size()
                        + (weeks.size() == 1 ? " week." : " weeks."), false));
        java.util.Set<String> used = new java.util.HashSet<>();
        for (WeeklyChartView.Week w : weeks) {
            used.addAll(w.byItem.keySet());
        }
        java.util.Map<String, Integer> colors = WeeklyChartView.assignColors(used);
        daily.addView(new WeeklyChartView(this, weeks, colors));
        android.text.SpannableStringBuilder legend = new android.text.SpannableStringBuilder();
        for (ItemSpend is : s.byItem()) {
            if (!used.contains(is.item().id())) {
                continue;
            }
            int start = legend.length();
            legend.append("● ");
            legend.setSpan(new android.text.style.ForegroundColorSpan(colors.get(is.item().id())),
                    start, legend.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            legend.append(is.item().name()).append("   ");
        }
        TextView key = label("", false);
        key.setText(legend);
        key.setTextSize(12);
        key.setPadding(0, UiUtil.dp(this, 6), 0, 0);
        daily.addView(key);
        TextView note = label("Dashed mark = allowance for that week (" + UiUtil.money(s.dailyQuotaInr()) + "/day)", false);
        note.setTextSize(11);
        daily.addView(note);

        LinearLayout over = card(false);
        over.addView(label("OVERSPEND REPORT", true));
        if (overspend.isEmpty()) {
            over.addView(label("No item has gone over its monthly budget.", false));
        }
        for (MonthStats.ItemOverspend o : overspend) {
            over.addView(line(o.item().name(), "over in " + o.monthsOverspent()
                    + (o.monthsOverspent() == 1 ? " month" : " months")));
            TextView sub = label("Total " + UiUtil.money(o.totalOverspentInr()) + " over"
                    + (o.monthsPenalised() > 0 ? " · penalised " + o.monthsPenalised()
                            + (o.monthsPenalised() == 1 ? " time" : " times") : ""), false);
            sub.setTextSize(11);
            over.addView(sub);
        }
    }

    private static String shortDate(LocalDate d) {
        return d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + d.getDayOfMonth();
    }

    private LinearLayout card(boolean highlighted) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiUtil.dp(this, 12);
        card.setLayoutParams(lp);
        card.setRadius(UiUtil.dp(this, 24));
        card.setCardElevation(0);
        if (highlighted) {
            card.setCardBackgroundColor(MaterialColors.getColor(card,
                    com.google.android.material.R.attr.colorPrimaryContainer));
        } else {
            card.setCardBackgroundColor(MaterialColors.getColor(card,
                    com.google.android.material.R.attr.colorSurfaceContainerLow));
        }
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtil.dp(this, 16);
        inner.setPadding(pad, pad, pad, pad);
        card.addView(inner);
        card.setAlpha(0f);
        card.animate().alpha(1f).setStartDelay(content.getChildCount() * 70L).setDuration(220).start();
        content.addView(card);
        card.post(() -> {
            card.setTranslationY(UiUtil.dp(this, 24));
            Springs.spring(card, androidx.dynamicanimation.animation.DynamicAnimation.TRANSLATION_Y, 0f, 0.75f,
                    androidx.dynamicanimation.animation.SpringForce.STIFFNESS_LOW).start();
        });
        return inner;
    }

    private TextView label(String text, boolean heading) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(heading ? 12 : 13);
        if (heading) {
            tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        }
        return tv;
    }

    private TextView value(String text, int sp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        return tv;
    }

    private View line(String left, String right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, UiUtil.dp(this, 6), 0, 0);
        TextView l = new TextView(this);
        l.setText(left);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView r = new TextView(this);
        r.setText(right);
        r.setGravity(Gravity.END);
        r.setTypeface(r.getTypeface(), android.graphics.Typeface.BOLD);
        row.addView(l);
        row.addView(r);
        return row;
    }

    private View bar(String left, String right, int percent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, UiUtil.dp(this, 8), 0, 0);
        box.addView(line(left, right));
        LinearProgressIndicator bar = new LinearProgressIndicator(this);
        bar.setMax(100);
        BarAnimator.fill(bar, 0, Math.max(0, Math.min(100, percent)), true, null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiUtil.dp(this, 4);
        bar.setLayoutParams(lp);
        box.addView(bar);
        return box;
    }
}
