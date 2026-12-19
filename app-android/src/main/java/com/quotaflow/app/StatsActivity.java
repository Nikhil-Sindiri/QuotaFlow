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
            runOnUiThread(() -> render(stats));
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
    }

    private void render(MonthStats s) {
        content.removeAllViews();

        LinearLayout total = card(true);
        total.addView(label("SPENT THIS MONTH", true));
        total.addView(value(UiUtil.money(s.totalSpentInr()), 34));
        total.addView(label(s.expenseCount() + " expense" + (s.expenseCount() == 1 ? "" : "s"), false));

        LinearLayout pace = card(false);
        pace.addView(label("PACE", true));
        pace.addView(line("Average per day", UiUtil.money(s.avgDailySpendInr())));
        pace.addView(line("Projected month-end spend", UiUtil.money(s.projectedSpendInr())));
        if (s.busiestDay() != null) {
            pace.addView(line("Biggest day", UiUtil.money(s.busiestDay().spentInr())
                    + " · " + shortDate(s.busiestDay().date())));
        }

        LinearLayout dynamic = card(false);
        dynamic.addView(label("DYNAMIC BUDGET", true));
        dynamic.addView(line("Spent / budget", UiUtil.money(s.dynamicSpentInr())
                + " / " + UiUtil.money(s.dynamicBudgetInr())));
        boolean over = s.projectedDynamicOverInr().signum() > 0;
        TextView verdict = label(over
                ? "At this pace you'll overshoot your dynamic budget by " + UiUtil.money(s.projectedDynamicOverInr())
                : "At this pace you'll finish " + UiUtil.money(s.projectedDynamicOverInr().negate())
                        + " under your dynamic budget",
                false);
        verdict.setTextColor(MaterialColors.getColor(verdict, over
                ? com.google.android.material.R.attr.colorError
                : com.google.android.material.R.attr.colorPrimary));
        dynamic.addView(verdict);

        LinearLayout byItem = card(false);
        byItem.addView(label("BY ITEM", true));
        if (s.byItem().isEmpty()) {
            byItem.addView(label("No spending yet", false));
        }
        for (ItemSpend is : s.byItem()) {
            byItem.addView(bar(is.item().name(), UiUtil.money(is.spentInr()) + " · " + is.sharePercent() + "%",
                    is.sharePercent()));
        }

        LinearLayout week = card(false);
        week.addView(label("LAST 7 DAYS", true));
        BigDecimal max = BigDecimal.ZERO;
        for (DaySpend d : s.last7Days()) {
            max = max.max(d.spentInr());
        }
        for (DaySpend d : s.last7Days()) {
            int percent = max.signum() == 0 ? 0
                    : d.spentInr().multiply(BigDecimal.valueOf(100)).divide(max, 0, RoundingMode.HALF_UP).intValue();
            week.addView(bar(shortDate(d.date()), UiUtil.money(d.spentInr()), percent));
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
        card.setRadius(UiUtil.dp(this, 20));
        card.setCardElevation(0);
        if (highlighted) {
            card.setCardBackgroundColor(MaterialColors.getColor(card,
                    com.google.android.material.R.attr.colorPrimaryContainer));
        } else {
            card.setStrokeWidth(UiUtil.dp(this, 1));
            card.setStrokeColor(MaterialColors.getColor(card,
                    com.google.android.material.R.attr.colorOutlineVariant));
            card.setCardBackgroundColor(MaterialColors.getColor(card,
                    com.google.android.material.R.attr.colorSurface));
        }
        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.VERTICAL);
        int pad = UiUtil.dp(this, 16);
        inner.setPadding(pad, pad, pad, pad);
        card.addView(inner);
        content.addView(card);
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
        bar.setProgressCompat(Math.max(0, Math.min(100, percent)), false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = UiUtil.dp(this, 4);
        bar.setLayoutParams(lp);
        box.addView(bar);
        return box;
    }
}
