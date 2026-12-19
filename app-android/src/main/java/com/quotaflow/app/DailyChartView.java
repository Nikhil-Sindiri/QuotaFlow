package com.quotaflow.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import com.google.android.material.color.MaterialColors;
import com.quotaflow.core.MonthStats.DaySpend;
import java.math.BigDecimal;
import java.util.List;

/** One bar per day; bars above the daily-quota line are drawn in the error colour. */
class DailyChartView extends View {
    private final List<DaySpend> days;
    private final BigDecimal quota;
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int normal;
    private final int over;

    DailyChartView(Context context, List<DaySpend> days, BigDecimal quota) {
        super(context);
        this.days = days;
        this.quota = quota;
        normal = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary);
        over = MaterialColors.getColor(this, com.google.android.material.R.attr.colorError);
        int muted = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant);
        line.setColor(muted);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(UiUtil.dp(context, 2));
        line.setPathEffect(new DashPathEffect(new float[] {UiUtil.dp(context, 6), UiUtil.dp(context, 4)}, 0));
        text.setColor(muted);
        text.setTextSize(UiUtil.dp(context, 10));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), UiUtil.dp(getContext(), 150));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (days.isEmpty()) {
            return;
        }
        float labelH = UiUtil.dp(getContext(), 16);
        float top = UiUtil.dp(getContext(), 14);
        float chartH = getHeight() - labelH - top;
        float w = getWidth();
        double max = quota.doubleValue();
        for (DaySpend d : days) {
            max = Math.max(max, d.spentInr().doubleValue());
        }
        if (max <= 0) {
            max = 1;
        }
        float slot = w / days.size();
        float gap = Math.min(slot * 0.25f, UiUtil.dp(getContext(), 3));
        for (int i = 0; i < days.size(); i++) {
            double v = days.get(i).spentInr().doubleValue();
            bar.setColor(days.get(i).spentInr().compareTo(quota) > 0 ? over : normal);
            float h = (float) (v / max * chartH);
            RectF r = new RectF(i * slot + gap, top + chartH - h, (i + 1) * slot - gap, top + chartH);
            canvas.drawRoundRect(r, 3, 3, bar);
        }
        float y = top + chartH - (float) (quota.doubleValue() / max * chartH);
        canvas.drawLine(0, y, w, y, line);
        text.setTextAlign(Paint.Align.LEFT);
        canvas.drawText("1", 0, getHeight() - 2, text);
        text.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(String.valueOf(days.size()), w, getHeight() - 2, text);
    }
}
