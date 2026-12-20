package com.quotaflow.app;

import android.animation.ArgbEvaluator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;

/**
 * A card that grows out of the button that opened it (shape, size, corner radius and colour all follow one
 * spring), and can be flicked away to shrink back into it.
 */
class MorphSheet extends FrameLayout {
    interface Submit {
        boolean onSubmit();
    }

    private static final ArgbEvaluator COLORS = new ArgbEvaluator();
    private static final FloatPropertyCompat<MorphSheet> PROGRESS = new FloatPropertyCompat<>("morph") {
        @Override
        public float getValue(MorphSheet s) {
            return s.progress;
        }

        @Override
        public void setValue(MorphSheet s, float v) {
            s.progress = v;
            s.card.setAlpha(Math.max(0f, Math.min(1f, (v - 0.45f) / 0.4f)));
            s.invalidate();
        }
    };

    private final LinearLayout card;
    private final View origin;
    private final RectF from = new RectF();
    private final RectF rect = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int fromColor;
    private final int toColor;
    private final float fromRadius;
    private final float toRadius;
    private final OnBackPressedCallback back;
    private float progress;
    private boolean closing;
    private SpringAnimation morph;

    static MorphSheet show(Activity activity, View origin, String title, View body, String positive, Submit submit) {
        MorphSheet sheet = new MorphSheet(activity, origin, title, body, positive, submit);
        ViewGroup content = activity.findViewById(android.R.id.content);
        content.addView(sheet, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        sheet.post(sheet::open);
        return sheet;
    }

    private MorphSheet(Activity activity, View origin, String title, View body, String positive, Submit submit) {
        super(activity);
        this.origin = origin;
        setWillNotDraw(false);
        setClickable(true);
        setOnClickListener(v -> close());
        fromColor = MaterialColors.getColor(activity, com.google.android.material.R.attr.colorPrimary, Color.RED);
        toColor = MaterialColors.getColor(activity, com.google.android.material.R.attr.colorSurface, Color.WHITE);
        fromRadius = origin.getHeight() / 2f;
        toRadius = UiUtil.dp(activity, 28);

        card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setAlpha(0f);
        card.addView(header(activity, title));
        card.addView(body);
        card.addView(buttons(activity, positive, submit));
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        int margin = UiUtil.dp(activity, 20);
        lp.setMargins(margin, margin, margin, margin);
        addView(card, lp);

        back = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                close();
            }
        };
        if (activity instanceof ComponentActivity) {
            ((ComponentActivity) activity).getOnBackPressedDispatcher().addCallback(back);
        }
    }

    private View header(Context c, String title) {
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setGravity(Gravity.CENTER_HORIZONTAL);
        head.setPadding(UiUtil.dp(c, 24), UiUtil.dp(c, 10), UiUtil.dp(c, 24), UiUtil.dp(c, 4));
        View grip = new View(c);
        grip.setBackground(UiUtil.rounded(MaterialColors.getColor(c,
                com.google.android.material.R.attr.colorOutlineVariant, Color.GRAY), UiUtil.dp(c, 2)));
        head.addView(grip, new LinearLayout.LayoutParams(UiUtil.dp(c, 36), UiUtil.dp(c, 4)));
        TextView t = new TextView(c);
        t.setText(title);
        t.setTextSize(22);
        t.setTextColor(MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnSurface, Color.BLACK));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        tl.topMargin = UiUtil.dp(c, 12);
        head.addView(t, tl);
        attachDrag(head);
        return head;
    }

    private View buttons(Context c, String positive, Submit submit) {
        LinearLayout row = new LinearLayout(c);
        row.setGravity(Gravity.END);
        row.setPadding(UiUtil.dp(c, 16), UiUtil.dp(c, 16), UiUtil.dp(c, 20), UiUtil.dp(c, 16));
        MaterialButton cancel = new MaterialButton(c, null, com.google.android.material.R.attr.borderlessButtonStyle);
        cancel.setText("Cancel");
        cancel.setOnClickListener(v -> close());
        MaterialButton ok = new MaterialButton(c);
        ok.setText(positive);
        ok.setOnClickListener(v -> {
            if (submit.onSubmit()) {
                close();
            }
        });
        Springs.squish(ok);
        row.addView(cancel);
        row.addView(ok);
        return row;
    }

    private void attachDrag(View handle) {
        float[] downY = {0};
        VelocityTracker[] tracker = {null};
        handle.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downY[0] = e.getRawY();
                    tracker[0] = VelocityTracker.obtain();
                    tracker[0].addMovement(e);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    tracker[0].addMovement(e);
                    float dy = e.getRawY() - downY[0];
                    card.setTranslationY(dy > 0 ? dy : dy * 0.2f);
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    tracker[0].addMovement(e);
                    tracker[0].computeCurrentVelocity(1000);
                    float vy = tracker[0].getYVelocity();
                    tracker[0].recycle();
                    if (e.getActionMasked() == MotionEvent.ACTION_UP
                            && (card.getTranslationY() > UiUtil.dp(getContext(), 110) || vy > 1600)) {
                        close();
                    } else {
                        SpringAnimation s = Springs.spring(card, DynamicAnimation.TRANSLATION_Y, 0f,
                                SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY, SpringForce.STIFFNESS_LOW);
                        s.addUpdateListener((a, value, velocity) -> invalidate());
                        s.start();
                    }
                    return true;
                default:
                    return false;
            }
        });
    }

    private void open() {
        int[] o = new int[2];
        int[] h = new int[2];
        origin.getLocationInWindow(o);
        getLocationInWindow(h);
        from.set(o[0] - h[0], o[1] - h[1], o[0] - h[0] + origin.getWidth(), o[1] - h[1] + origin.getHeight());
        origin.setAlpha(0f);
        animateTo(1f, 0.7f, 320f, null);
    }

    void close() {
        if (closing) {
            return;
        }
        closing = true;
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(getWindowToken(), 0);
        Springs.spring(card, DynamicAnimation.TRANSLATION_Y, 0f, SpringForce.DAMPING_RATIO_NO_BOUNCY,
                SpringForce.STIFFNESS_MEDIUM).start();
        animateTo(0f, SpringForce.DAMPING_RATIO_NO_BOUNCY, 600f, () -> {
            origin.setAlpha(1f);
            back.remove();
            ((ViewGroup) getParent()).removeView(this);
        });
    }

    private void animateTo(float target, float damping, float stiffness, Runnable end) {
        if (morph != null) {
            morph.cancel();
        }
        morph = new SpringAnimation(this, PROGRESS, target);
        morph.getSpring().setDampingRatio(damping).setStiffness(stiffness);
        morph.setMinimumVisibleChange(1f / 400f);
        if (end != null) {
            morph.addEndListener((a, canceled, v, vel) -> {
                if (!canceled) {
                    end.run();
                }
            });
        }
        morph.start();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        float p = progress;
        float clamped = Math.max(0f, Math.min(1f, p));
        float drag = Math.max(0f, card.getTranslationY()) / Math.max(1, getHeight());
        canvas.drawColor(Color.argb((int) (120 * clamped * (1f - Math.min(1f, drag * 1.5f))), 0, 0, 0));
        rect.set(card.getLeft(), card.getTop() + card.getTranslationY(), card.getRight(),
                card.getBottom() + card.getTranslationY());
        float l = from.left + (rect.left - from.left) * p;
        float t = from.top + (rect.top - from.top) * p;
        float r = from.right + (rect.right - from.right) * p;
        float b = from.bottom + (rect.bottom - from.bottom) * p;
        paint.setColor((Integer) COLORS.evaluate(Math.min(1f, clamped * 1.6f), fromColor, toColor));
        float radius = Math.max(0f, fromRadius + (toRadius - fromRadius) * p);
        canvas.drawRoundRect(l, t, r, b, radius, radius, paint);
        super.dispatchDraw(canvas);
    }
}
