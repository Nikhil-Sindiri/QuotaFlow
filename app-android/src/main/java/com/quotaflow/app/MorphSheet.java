package com.quotaflow.app;

import android.animation.ArgbEvaluator;
import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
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
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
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

    private static final FloatPropertyCompat<MorphSheet> IME_PAD = new FloatPropertyCompat<>("imePad") {
        @Override
        public float getValue(MorphSheet s) {
            return s.getPaddingBottom();
        }

        @Override
        public void setValue(MorphSheet s, float v) {
            s.setPadding(0, 0, 0, Math.round(v));
        }
    };

    private final LinearLayout card;
    private final View origin;
    private final QfDialog spec;
    private final RectF from = new RectF();
    private final RectF rect = new RectF();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int fromColor;
    private final int toColor;
    private float fromRadius;
    private boolean tileOrigin;
    private final float toRadius;
    private final OnBackPressedCallback back;
    private float progress;
    private boolean closing;
    private SpringAnimation morph;

    private static float lastX = -1;
    private static float lastY = -1;
    private static final RectF lastTarget = new RectF();
    private static boolean hasTarget;

    /** Remembers what the user last touched so dialogs can grow out of it and shrink back into it. */
    static void trackTouch(View root, MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_DOWN) {
            return;
        }
        lastX = e.getRawX();
        lastY = e.getRawY();
        View hit = clickableAt(root, lastX, lastY);
        hasTarget = hit != null && hit.getHeight() < root.getHeight() * 0.5f;
        if (hasTarget) {
            int[] at = new int[2];
            hit.getLocationOnScreen(at);
            lastTarget.set(at[0], at[1], at[0] + hit.getWidth(), at[1] + hit.getHeight());
        }
    }

    private static View clickableAt(View v, float x, float y) {
        if (v.getVisibility() != View.VISIBLE) {
            return null;
        }
        int[] at = new int[2];
        v.getLocationOnScreen(at);
        if (x < at[0] || x > at[0] + v.getWidth() || y < at[1] || y > at[1] + v.getHeight()) {
            return null;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View inner = clickableAt(g.getChildAt(i), x, y);
                if (inner != null) {
                    return inner;
                }
            }
        }
        return v.isClickable() ? v : null;
    }

    static MorphSheet show(QfDialog spec, View origin) {
        MorphSheet sheet = new MorphSheet(spec, origin);
        ViewGroup content = spec.activity.findViewById(android.R.id.content);
        content.addView(sheet, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        sheet.post(sheet::open);
        return sheet;
    }

    private MorphSheet(QfDialog spec, View origin) {
        super(spec.activity);
        Activity activity = spec.activity;
        this.spec = spec;
        this.origin = origin;
        setWillNotDraw(false);
        setClickable(true);
        setOnClickListener(v -> {
            if (spec.cancelable) {
                cancel();
            }
        });
        fromColor = MaterialColors.getColor(activity, com.google.android.material.R.attr.colorPrimary, Color.RED);
        toColor = MaterialColors.getColor(activity, com.google.android.material.R.attr.colorSurface, Color.WHITE);
        fromRadius = origin != null ? origin.getHeight() / 2f : UiUtil.dp(activity, 24);
        toRadius = UiUtil.dp(activity, 28);

        card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setAlpha(0f);
        card.addView(header(activity, String.valueOf(spec.title)));
        if (spec.message != null) {
            TextView m = new TextView(activity);
            m.setText(spec.message);
            m.setTextSize(15);
            m.setTextColor(MaterialColors.getColor(activity,
                    com.google.android.material.R.attr.colorOnSurfaceVariant, Color.DKGRAY));
            m.setPadding(UiUtil.dp(activity, 24), UiUtil.dp(activity, 4), UiUtil.dp(activity, 24), UiUtil.dp(activity, 8));
            card.addView(m);
        }
        if (spec.body != null) {
            card.addView(spec.body);
        }
        card.addView(buttons(activity));
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        int margin = UiUtil.dp(activity, 20);
        lp.setMargins(margin, margin, margin, margin);
        addView(card, lp);
        ViewCompat.setOnApplyWindowInsetsListener(this, (v, insets) -> {
            float ime = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            SpringAnimation lift = new SpringAnimation(this, IME_PAD, ime);
            lift.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_LOW_BOUNCY).setStiffness(SpringForce.STIFFNESS_LOW);
            lift.setMinimumVisibleChange(1f);
            lift.start();
            return insets;
        });

        back = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (spec.cancelable) {
                    cancel();
                }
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

    private View buttons(Context c) {
        boolean stacked = spec.neutral != null && spec.positive != null && spec.negative != null
                && spec.positive.length() + spec.negative.length() + spec.neutral.length() > 28;
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(stacked ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        row.setPadding(UiUtil.dp(c, 16), UiUtil.dp(c, 16), UiUtil.dp(c, 20), UiUtil.dp(c, 16));
        MaterialButton ok = null;
        if (spec.positive != null) {
            ok = new MaterialButton(c);
            ok.setText(spec.positive);
            ok.setOnClickListener(v -> {
                if (spec.validator != null) {
                    if (spec.validator.getAsBoolean()) {
                        close();
                    }
                    return;
                }
                if (spec.positiveListener != null) {
                    spec.positiveListener.onClick(null, DialogInterface.BUTTON_POSITIVE);
                }
                close();
            });
            Springs.squish(ok);
        }
        MaterialButton no = textButton(c, spec.negative, spec.negativeListener, DialogInterface.BUTTON_NEGATIVE);
        MaterialButton mid = textButton(c, spec.neutral, spec.neutralListener, DialogInterface.BUTTON_NEUTRAL);
        if (stacked) {
            row.setGravity(Gravity.CENTER_HORIZONTAL);
            for (View v : new View[] {ok, no, mid}) {
                row.addView(v, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        } else {
            row.setGravity(Gravity.END);
            if (mid != null) {
                row.addView(mid);
                row.addView(new View(c), new LinearLayout.LayoutParams(0, 1, 1f));
            }
            if (no != null) {
                row.addView(no);
            }
            if (ok != null) {
                row.addView(ok);
            }
        }
        return row;
    }

    private MaterialButton textButton(Context c, CharSequence text, DialogInterface.OnClickListener l, int which) {
        if (text == null) {
            return null;
        }
        MaterialButton b = new MaterialButton(c, null, com.google.android.material.R.attr.borderlessButtonStyle);
        b.setText(text);
        b.setOnClickListener(v -> {
            if (l != null) {
                l.onClick(null, which);
            }
            close();
        });
        return b;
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
        getLocationInWindow(h);
        if (origin != null) {
            origin.getLocationInWindow(o);
            from.set(o[0] - h[0], o[1] - h[1], o[0] - h[0] + origin.getWidth(), o[1] - h[1] + origin.getHeight());
            origin.setAlpha(0f);
        } else if (hasTarget) {
            from.set(lastTarget.left - h[0], lastTarget.top - h[1] - 0f, lastTarget.right - h[0],
                    lastTarget.bottom - h[1]);
            tileOrigin = true;
            fromRadius = Math.min(from.height() / 2f, UiUtil.dp(getContext(), 24));
            fromColor = toColor;
        } else {
            float r = UiUtil.dp(getContext(), 24);
            float x = (lastX < 0 ? getResources().getDisplayMetrics().widthPixels / 2f : lastX) - h[0];
            float y = (lastY < 0 ? getResources().getDisplayMetrics().heightPixels / 2f : lastY) - h[1];
            from.set(x - r, y - r, x + r, y + r);
        }
        animateTo(1f, 0.7f, 320f, null);
    }

    private void cancel() {
        close();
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
            if (origin != null) {
                origin.setAlpha(1f);
            }
            back.remove();
            if (spec.dismissListener != null) {
                spec.dismissListener.onDismiss(null);
            }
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
        int color = (Integer) COLORS.evaluate(Math.min(1f, clamped * 1.6f), fromColor, toColor);
        paint.setColor(color);
        if (tileOrigin) {
            paint.setAlpha((int) (255 * Math.min(1f, clamped * 3f)));
        }
        float radius = Math.max(0f, fromRadius + (toRadius - fromRadius) * p);
        canvas.drawRoundRect(l, t, r, b, radius, radius, paint);
        super.dispatchDraw(canvas);
    }
}
