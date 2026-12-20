package com.quotaflow.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import android.graphics.RectF;
import android.view.View;
import com.google.android.material.color.MaterialColors;
import com.quotaflow.core.MonthStats.DaySpend;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** One bar per calendar week (days 1-7, 8-14, ...) against that week's share of the daily allowance. */
class WeeklyChartView extends View {
    static final class Week {
        final int firstDay;
        final int lastDay;
        final BigDecimal spent;
        final BigDecimal allowance;
        final java.util.Map<String, BigDecimal> byItem;

        Week(int firstDay, int lastDay, BigDecimal spent, BigDecimal allowance,
                java.util.Map<String, BigDecimal> byItem) {
            this.byItem = byItem;
            this.firstDay = firstDay;
            this.lastDay = lastDay;
            this.spent = spent;
            this.allowance = allowance;
        }

        boolean isOver() {
            return spent.compareTo(allowance) > 0;
        }
    }

    /** Allowance covers every day of the week, even those still ahead in the current month. */
    static List<Week> weeks(List<DaySpend> days, BigDecimal dailyQuota, int daysInMonth) {
        List<Week> weeks = new ArrayList<>();
        for (int first = 1; first <= days.size(); first += 7) {
            int last = Math.min(first + 6, daysInMonth);
            BigDecimal spent = BigDecimal.ZERO;
            java.util.Map<String, BigDecimal> byItem = new java.util.LinkedHashMap<>();
            for (int d = first; d <= Math.min(last, days.size()); d++) {
                spent = spent.add(days.get(d - 1).spentInr());
                days.get(d - 1).byItem().forEach((k, v) -> byItem.merge(k, v, BigDecimal::add));
            }
            weeks.add(new Week(first, last, spent, dailyQuota.multiply(BigDecimal.valueOf(last - first + 1)), byItem));
        }
        return weeks;
    }

    private static final int[] PALETTE = {
            0xFFE5604F, 0xFF5E9B73, 0xFFE0A03A, 0xFF7C8FD6, 0xFFB67CC9, 0xFF4FA8A8,
            0xFFD9778F, 0xFF9A8F4E, 0xFF6BA3D6, 0xFFC98A5E, 0xFF84B26A, 0xFF9B8579};

    /** Distinct colours by sorted item id, so no two items in the chart share one (up to 12 items). */
    static java.util.Map<String, Integer> assignColors(java.util.Collection<String> itemIds) {
        java.util.Map<String, Integer> colors = new java.util.HashMap<>();
        int i = 0;
        for (String id : new java.util.TreeSet<>(itemIds)) {
            colors.put(id, PALETTE[i++ % PALETTE.length]);
        }
        return colors;
    }

    private final List<Week> weeks;
    private final java.util.Map<String, Integer> colors;
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float grow;
    private SpringAnimation spring;
    private Runnable cancelWait;
    private static final FloatPropertyCompat<WeeklyChartView> GROW = new FloatPropertyCompat<>("grow") {
        @Override
        public float getValue(WeeklyChartView v) {
            return v.grow;
        }

        @Override
        public void setValue(WeeklyChartView v, float value) {
            v.grow = value;
            v.invalidate();
        }
    };
    private final int over;
    private final int muted;
    private final int onSurface;

    WeeklyChartView(Context context, List<Week> weeks, java.util.Map<String, Integer> colors) {
        super(context);
        this.colors = colors;
        this.weeks = weeks;
        over = MaterialColors.getColor(this, com.google.android.material.R.attr.colorError);
        muted = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);
        onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface);
        mark.setColor(muted);
        mark.setStyle(Paint.Style.STROKE);
        mark.setStrokeWidth(UiUtil.dp(context, 2));
        mark.setPathEffect(new DashPathEffect(new float[] {UiUtil.dp(context, 5), UiUtil.dp(context, 3)}, 0));
        text.setTextAlign(Paint.Align.CENTER);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        grow = 0f;
        if (spring != null) {
            spring.cancel();
        }
        if (cancelWait != null) {
            cancelWait.run();
        }
        cancelWait = BarAnimator.onceVisible(this, () -> {
            cancelWait = null;
            spring = new SpringAnimation(this, GROW, 1f);
            spring.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_LOW_BOUNCY).setStiffness(SpringForce.STIFFNESS_VERY_LOW);
            spring.setMinimumVisibleChange(1f / 400f);
            spring.start();
        });
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (spring != null) {
            spring.cancel();
        }
        if (cancelWait != null) {
            cancelWait.run();
            cancelWait = null;
        }
    }

    private static String compact(BigDecimal v) {
        double d = v.doubleValue();
        return d >= 1000 ? String.format(java.util.Locale.US, "₹%.1fk", d / 1000) : "₹" + Math.round(d);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), UiUtil.dp(getContext(), 190));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (weeks.isEmpty()) {
            return;
        }
        Context c = getContext();
        float top = UiUtil.dp(c, 22);
        float bottom = UiUtil.dp(c, 36);
        float chartH = getHeight() - top - bottom;
        double max = 1;
        for (Week w : weeks) {
            max = Math.max(max, Math.max(w.spent.doubleValue(), w.allowance.doubleValue()));
        }
        float slot = getWidth() / (float) weeks.size();
        float barW = Math.min(slot * 0.5f, UiUtil.dp(c, 44));
        for (int i = 0; i < weeks.size(); i++) {
            Week w = weeks.get(i);
            float cx = i * slot + slot / 2;
            float t = Math.max(0f, Math.min(1.08f, grow * (1 + 0.3f * (weeks.size() - 1)) - 0.3f * i));
            float h = (float) (w.spent.doubleValue() / max * chartH) * t;
            float baseY = top + chartH;
            float y = baseY;
            for (java.util.Map.Entry<String, BigDecimal> seg : w.byItem.entrySet()) {
                float segH = (float) (seg.getValue().doubleValue() / max * chartH) * t;
                bar.setColor(colors.get(seg.getKey()));
                canvas.drawRect(cx - barW / 2, y - segH, cx + barW / 2, y, bar);
                y -= segH;
            }

            float markY = baseY - (float) (w.allowance.doubleValue() / max * chartH);
            canvas.drawLine(cx - barW * 0.75f, markY, cx + barW * 0.75f, markY, mark);

            text.setColor(w.isOver() ? over : onSurface);
            text.setAlpha((int) (255 * Math.min(1f, t)));
            text.setTextSize(UiUtil.dp(c, 11));
            canvas.drawText(compact(w.spent), cx, Math.min(baseY - h, markY) - UiUtil.dp(c, 5), text);
            text.setColor(onSurface);
            text.setTextSize(UiUtil.dp(c, 12));
            canvas.drawText("Week " + (i + 1), cx, baseY + UiUtil.dp(c, 16), text);
            text.setColor(muted);
            text.setTextSize(UiUtil.dp(c, 10));
            canvas.drawText(w.firstDay == w.lastDay ? String.valueOf(w.firstDay) : w.firstDay + "–" + w.lastDay,
                    cx, baseY + UiUtil.dp(c, 30), text);
        }
    }
}
