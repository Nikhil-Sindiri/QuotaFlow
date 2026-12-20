package com.quotaflow.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import com.google.android.material.color.MaterialColors;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Month grid of days tinted by how much was spent; the selection ring springs between days. */
class DayHeatView extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int primary;
    private final int onPrimary;
    private final int onSurface;
    private final int muted;
    private final Consumer<LocalDate> onDay;
    private YearMonth month = YearMonth.now();
    private Map<LocalDate, BigDecimal> spend = Collections.emptyMap();
    private double max = 1;
    private LocalDate selected;
    private LocalDate firstDay;
    private float rx;
    private float ry;
    private boolean ringPlaced;

    private final FloatPropertyCompat<DayHeatView> xProp = new FloatPropertyCompat<>("rx") {
        @Override
        public float getValue(DayHeatView v) {
            return v.rx;
        }

        @Override
        public void setValue(DayHeatView v, float value) {
            v.rx = value;
            v.invalidate();
        }
    };
    private final FloatPropertyCompat<DayHeatView> yProp = new FloatPropertyCompat<>("ry") {
        @Override
        public float getValue(DayHeatView v) {
            return v.ry;
        }

        @Override
        public void setValue(DayHeatView v, float value) {
            v.ry = value;
            v.invalidate();
        }
    };

    DayHeatView(Context context, Consumer<LocalDate> onDay) {
        super(context);
        this.onDay = onDay;
        primary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary);
        onPrimary = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimary);
        onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface);
        muted = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(UiUtil.dp(context, 2));
        ring.setColor(onSurface);
        text.setTextAlign(Paint.Align.CENTER);
    }

    void setMonth(YearMonth month, Map<LocalDate, BigDecimal> spend, LocalDate firstDay) {
        this.month = month;
        this.firstDay = firstDay;
        this.spend = spend;
        max = 1;
        for (BigDecimal v : spend.values()) {
            max = Math.max(max, v.doubleValue());
        }
        selected = null;
        ringPlaced = false;
        requestLayout();
        invalidate();
        Springs.popIn(this);
    }

    /** Days before the first recorded payment or after today are not part of the history. */
    private boolean usable(LocalDate d) {
        return !d.isAfter(LocalDate.now()) && (firstDay == null || !d.isBefore(firstDay));
    }

    private int rows() {
        int lead = month.atDay(1).getDayOfWeek().getValue() - 1;
        return (lead + month.lengthOfMonth() + 6) / 7;
    }

    private float headH() {
        return UiUtil.dp(getContext(), 22);
    }

    private float cellH() {
        return UiUtil.dp(getContext(), 44);
    }

    private float cellW() {
        return getWidth() / 7f;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), (int) (headH() + rows() * cellH()));
    }

    private float[] origin(LocalDate d) {
        int idx = month.atDay(1).getDayOfWeek().getValue() - 1 + d.getDayOfMonth() - 1;
        return new float[] {(idx % 7) * cellW(), headH() + (idx / 7) * cellH()};
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = cellW();
        float h = cellH();
        float pad = UiUtil.dp(getContext(), 3);
        text.setTextSize(UiUtil.dp(getContext(), 11));
        text.setColor(muted);
        for (int i = 0; i < 7; i++) {
            canvas.drawText(DayOfWeek.of(i + 1).getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    i * w + w / 2, headH() * 0.7f, text);
        }
        LocalDate today = LocalDate.now();
        text.setTextSize(UiUtil.dp(getContext(), 13));
        for (int day = 1; day <= month.lengthOfMonth(); day++) {
            LocalDate d = month.atDay(day);
            float[] o = origin(d);
            rect.set(o[0] + pad, o[1] + pad, o[0] + w - pad, o[1] + h - pad);
            BigDecimal amount = spend.get(d);
            double t = amount == null ? 0 : Math.min(1, amount.doubleValue() / max);
            boolean future = !usable(d);
            int alpha = amount == null ? 0 : (int) (40 + 190 * t);
            if (amount == null && !future) {
                // A day inside the history with nothing spent: a quiet neutral cell, tappable.
                fill.setColor(onSurface);
                fill.setAlpha(22);
            } else {
                fill.setColor(primary);
                fill.setAlpha(alpha);
            }
            float r = UiUtil.dp(getContext(), 12);
            canvas.drawRoundRect(rect, r, r, fill);
            text.setColor(alpha > 150 ? onPrimary : onSurface);
            text.setAlpha(future ? 70 : 255);
            text.setFakeBoldText(d.equals(today));
            canvas.drawText(String.valueOf(day), rect.centerX(), rect.centerY() + text.getTextSize() / 3, text);
            if (d.equals(today)) {
                ring.setAlpha(90);
                canvas.drawRoundRect(rect, r, r, ring);
            }
        }
        if (selected != null) {
            if (!ringPlaced) {
                float[] o = origin(selected);
                rx = o[0];
                ry = o[1];
                ringPlaced = true;
            }
            rect.set(rx + pad, ry + pad, rx + w - pad, ry + h - pad);
            ring.setAlpha(255);
            ring.setStrokeWidth(UiUtil.dp(getContext(), 3));
            float r = UiUtil.dp(getContext(), 12);
            canvas.drawRoundRect(rect, r, r, ring);
            ring.setStrokeWidth(UiUtil.dp(getContext(), 2));
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (e.getActionMasked() == MotionEvent.ACTION_UP && e.getY() > headH()) {
            int col = Math.min(6, Math.max(0, (int) (e.getX() / cellW())));
            int row = (int) ((e.getY() - headH()) / cellH());
            int lead = month.atDay(1).getDayOfWeek().getValue() - 1;
            int day = row * 7 + col - lead + 1;
            if (day >= 1 && day <= month.lengthOfMonth() && usable(month.atDay(day))) {
                select(month.atDay(day));
                performClick();
            }
            return true;
        }
        return super.onTouchEvent(e);
    }

    private void select(LocalDate d) {
        boolean animate = selected != null && ringPlaced;
        selected = d;
        float[] o = origin(d);
        if (!animate) {
            rx = o[0];
            ry = o[1];
            ringPlaced = true;
            invalidate();
        } else {
            for (int k = 0; k < 2; k++) {
                SpringAnimation a = new SpringAnimation(this, k == 0 ? xProp : yProp, o[k]);
                a.getSpring().setDampingRatio(0.55f).setStiffness(SpringForce.STIFFNESS_LOW);
                a.start();
            }
        }
        onDay.accept(d);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
