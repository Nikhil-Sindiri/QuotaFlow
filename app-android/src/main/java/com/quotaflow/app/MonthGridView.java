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
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.function.Consumer;

/** Twelve month cells for one year; a selection bubble glides between them on a spring. */
class MonthGridView extends View {
    private static final int COLS = 4;

    private final Paint bubble = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final YearMonth earliest;
    private final YearMonth latest;
    private final Consumer<YearMonth> onPick;
    private final int onSurface;
    private final int onBubble;
    private int year;
    private YearMonth selected;
    private float bx;
    private float by;
    private boolean placed;

    private final FloatPropertyCompat<MonthGridView> xProp = new FloatPropertyCompat<>("bx") {
        @Override
        public float getValue(MonthGridView v) {
            return v.bx;
        }

        @Override
        public void setValue(MonthGridView v, float value) {
            v.bx = value;
            v.invalidate();
        }
    };
    private final FloatPropertyCompat<MonthGridView> yProp = new FloatPropertyCompat<>("by") {
        @Override
        public float getValue(MonthGridView v) {
            return v.by;
        }

        @Override
        public void setValue(MonthGridView v, float value) {
            v.by = value;
            v.invalidate();
        }
    };

    MonthGridView(Context context, YearMonth earliest, YearMonth latest, YearMonth selected,
            Consumer<YearMonth> onPick) {
        super(context);
        this.earliest = earliest;
        this.latest = latest;
        this.selected = selected;
        this.year = selected.getYear();
        this.onPick = onPick;
        bubble.setColor(MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer));
        onBubble = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimaryContainer);
        onSurface = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTextSize(UiUtil.dp(context, 15));
    }

    void setYear(int year) {
        this.year = year;
        placed = false;
        requestLayout();
        invalidate();
    }

    private boolean enabled(YearMonth m) {
        return !m.isBefore(earliest) && !m.isAfter(latest);
    }

    /** Months of the shown year that fall inside the history, in order. */
    private java.util.List<YearMonth> visible() {
        java.util.List<YearMonth> list = new java.util.ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            YearMonth m = YearMonth.of(year, i);
            if (enabled(m)) {
                list.add(m);
            }
        }
        return list;
    }

    private int rowCount() {
        return Math.max(1, (visible().size() + COLS - 1) / COLS);
    }

    private float cellW() {
        return getWidth() / (float) COLS;
    }

    private float cellH() {
        return UiUtil.dp(getContext(), 52);
    }

    private void moveBubble(YearMonth m, boolean animate) {
        int i = visible().indexOf(m);
        float tx = (i % COLS) * cellW();
        float ty = (i / COLS) * cellH();
        if (!animate || !placed) {
            bx = tx;
            by = ty;
            placed = true;
        } else {
            for (int k = 0; k < 2; k++) {
                SpringAnimation a = new SpringAnimation(this, k == 0 ? xProp : yProp, k == 0 ? tx : ty);
                a.getSpring().setDampingRatio(0.55f).setStiffness(SpringForce.STIFFNESS_LOW);
                a.start();
            }
        }
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), rowCount() * UiUtil.dp(getContext(), 52));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        boolean showBubble = selected != null && selected.getYear() == year;
        if (showBubble && !placed) {
            moveBubble(selected, false);
        }
        float w = cellW();
        float h = cellH();
        float pad = UiUtil.dp(getContext(), 4);
        if (showBubble) {
            rect.set(bx + pad, by + pad, bx + w - pad, by + h - pad);
            canvas.drawRoundRect(rect, h / 2.6f, h / 2.6f, bubble);
        }
        java.util.List<YearMonth> shown = visible();
        for (int i = 0; i < shown.size(); i++) {
            YearMonth m = shown.get(i);
            float cx = (i % COLS) * w + w / 2;
            float cy = (i / COLS) * h + h / 2;
            boolean isSel = showBubble && m.equals(selected);
            text.setColor(isSel ? onBubble : onSurface);
            text.setFakeBoldText(isSel);
            canvas.drawText(m.getMonth().getDisplayName(TextStyle.SHORT, Locale.getDefault()), cx,
                    cy + text.getTextSize() / 3, text);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            return true;
        }
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            int col = Math.min(COLS - 1, Math.max(0, (int) (e.getX() / cellW())));
            int row = (int) (e.getY() / cellH());
            int idx = row * COLS + col;
            java.util.List<YearMonth> shown = visible();
            YearMonth m = idx >= 0 && idx < shown.size() ? shown.get(idx) : null;
            if (m != null) {
                selected = m;
                moveBubble(m, true);
                performClick();
                onPick.accept(m);
            }
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
