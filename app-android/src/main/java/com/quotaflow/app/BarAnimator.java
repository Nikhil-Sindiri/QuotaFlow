package com.quotaflow.app;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewTreeObserver;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import com.google.android.material.progressindicator.LinearProgressIndicator;

/** Fills a progress bar with a spring, starting only once the bar is actually on screen. */
final class BarAnimator {
    private static final int SCALE = 1000;

    private BarAnimator() {
    }

    private static final class State {
        SpringAnimation spring;
        Runnable cancelWait;
    }

    private static final FloatPropertyCompat<LinearProgressIndicator> PROGRESS =
            new FloatPropertyCompat<>("barProgress") {
                @Override
                public float getValue(LinearProgressIndicator bar) {
                    return bar.getProgress();
                }

                @Override
                public void setValue(LinearProgressIndicator bar, float value) {
                    bar.setProgressCompat(Math.max(0, Math.min(SCALE, Math.round(value))), false);
                }
            };

    /** Shows {@code from} straight away, then springs to {@code to} (when visible, if requested). */
    static void fill(LinearProgressIndicator bar, int from, int to, boolean whenVisible, Runnable onStart) {
        State state = (State) bar.getTag(R.id.bar_anim_state);
        if (state == null) {
            state = new State();
            bar.setTag(R.id.bar_anim_state, state);
        }
        if (state.spring != null) {
            state.spring.cancel();
        }
        if (state.cancelWait != null) {
            state.cancelWait.run();
            state.cancelWait = null;
        }
        bar.setMax(SCALE);
        bar.setProgressCompat(from * SCALE / 100, false);
        State s = state;
        Runnable start = () -> {
            s.cancelWait = null;
            if (onStart != null) {
                onStart.run();
            }
            SpringAnimation a = new SpringAnimation(bar, PROGRESS, to * SCALE / 100f);
            a.getSpring().setDampingRatio(SpringForce.DAMPING_RATIO_NO_BOUNCY).setStiffness(SpringForce.STIFFNESS_LOW);
            a.setMinimumVisibleChange(1f);
            s.spring = a;
            a.start();
        };
        if (whenVisible) {
            s.cancelWait = onceVisible(bar, start);
        } else {
            start.run();
        }
    }

    /** Runs {@code action} the first time the view is visible on screen; the returned Runnable cancels. */
    static Runnable onceVisible(View v, Runnable action) {
        boolean[] done = {false};
        Rect rect = new Rect();
        ViewTreeObserver.OnScrollChangedListener[] scroll = new ViewTreeObserver.OnScrollChangedListener[1];
        ViewTreeObserver.OnPreDrawListener[] draw = new ViewTreeObserver.OnPreDrawListener[1];
        View.OnAttachStateChangeListener[] attach = new View.OnAttachStateChangeListener[1];

        Runnable cancel = () -> {
            done[0] = true;
            ViewTreeObserver o = v.getViewTreeObserver();
            if (o.isAlive()) {
                o.removeOnScrollChangedListener(scroll[0]);
                o.removeOnPreDrawListener(draw[0]);
            }
            v.removeOnAttachStateChangeListener(attach[0]);
        };
        Runnable check = () -> {
            if (!done[0] && v.isShown() && v.getGlobalVisibleRect(rect) && rect.height() > 0) {
                cancel.run();
                action.run();
            }
        };
        scroll[0] = check::run;
        draw[0] = () -> {
            check.run();
            return true;
        };
        attach[0] = new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View view) {
                view.getViewTreeObserver().addOnScrollChangedListener(scroll[0]);
                view.getViewTreeObserver().addOnPreDrawListener(draw[0]);
            }

            @Override
            public void onViewDetachedFromWindow(View view) {
                ViewTreeObserver o = view.getViewTreeObserver();
                if (o.isAlive()) {
                    o.removeOnScrollChangedListener(scroll[0]);
                    o.removeOnPreDrawListener(draw[0]);
                }
            }
        };
        v.addOnAttachStateChangeListener(attach[0]);
        if (v.isAttachedToWindow()) {
            attach[0].onViewAttachedToWindow(v);
        }
        return cancel;
    }
}
