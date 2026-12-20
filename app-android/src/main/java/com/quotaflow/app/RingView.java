package com.quotaflow.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import androidx.core.content.ContextCompat;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** Month-budget ring: fills with a spring and shifts green, amber, rose as the budget is used. */
public class RingView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float shown;
    private float target;
    private SpringAnimation running;

    private final FloatPropertyCompat<RingView> property = new FloatPropertyCompat<>("ring") {
        @Override
        public float getValue(RingView v) {
            return v.shown;
        }

        @Override
        public void setValue(RingView v, float value) {
            v.shown = value;
            v.invalidate();
        }
    };

    public RingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        track.setStyle(Paint.Style.STROKE);
        track.setColor(ContextCompat.getColor(context, R.color.hero_chip));
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.ROUND);
    }

    /** Fraction of the dynamic budget used; values above 1 keep the ring full and turn it rose. */
    void setFraction(float fraction, boolean fromZero) {
        target = Math.max(0f, fraction);
        if (fromZero) {
            shown = 0f;
        }
        if (running != null) {
            running.cancel();
        }
        running = new SpringAnimation(this, property, Math.min(target, 1f));
        running.getSpring().setDampingRatio(0.62f).setStiffness(SpringForce.STIFFNESS_VERY_LOW);
        // Values here run 0..1, so the default 1-unit "visible change" would end the spring instantly.
        running.setMinimumVisibleChange(1f / 400f);
        running.start();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float stroke = UiUtil.dp(getContext(), 12);
        track.setStrokeWidth(stroke);
        arc.setStrokeWidth(stroke);
        float inset = stroke / 2 + UiUtil.dp(getContext(), 2);
        box.set(inset, inset, getWidth() - inset, getHeight() - inset);
        canvas.drawArc(box, 0, 360, false, track);
        arc.setColor(UiUtil.statusColor(getContext(), shown));
        float sweep = Math.max(shown, 0f) * 360f;
        if (sweep > 0.5f) {
            canvas.drawArc(box, -90, sweep, false, arc);
        }
    }
}
