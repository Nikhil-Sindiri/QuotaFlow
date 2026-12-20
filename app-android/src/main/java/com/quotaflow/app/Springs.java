package com.quotaflow.app;

import android.annotation.SuppressLint;
import android.view.MotionEvent;
import android.view.View;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** Spring-based motion shared by the whole UI so every surface moves with the same physics. */
final class Springs {
    private Springs() {
    }

    static SpringAnimation spring(View v, DynamicAnimation.ViewProperty prop, float target,
            float damping, float stiffness) {
        SpringAnimation a = new SpringAnimation(v, prop, target);
        a.getSpring().setDampingRatio(damping).setStiffness(stiffness);
        return a;
    }

    /** Scales a surface in from slightly smaller with a little overshoot, then settles. */
    static void popIn(View v) {
        v.setScaleX(0.86f);
        v.setScaleY(0.86f);
        v.setAlpha(0f);
        v.animate().alpha(1f).setDuration(120).start();
        spring(v, DynamicAnimation.SCALE_X, 1f, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY,
                SpringForce.STIFFNESS_LOW).start();
        spring(v, DynamicAnimation.SCALE_Y, 1f, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY,
                SpringForce.STIFFNESS_LOW).start();
    }

    /** Slides a surface up from below with a soft landing. */
    static void riseIn(View v, float fromDp) {
        v.setTranslationY(UiUtil.dp(v.getContext(), (int) fromDp));
        spring(v, DynamicAnimation.TRANSLATION_Y, 0f, 0.72f, SpringForce.STIFFNESS_LOW).start();
    }

    /** Presses squish the view; release springs it back with a bounce. Clicks still pass through. */
    @SuppressLint("ClickableViewAccessibility")
    static void squish(View v) {
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    spring(view, DynamicAnimation.SCALE_X, 0.96f, SpringForce.DAMPING_RATIO_NO_BOUNCY,
                            SpringForce.STIFFNESS_MEDIUM).start();
                    spring(view, DynamicAnimation.SCALE_Y, 0.96f, SpringForce.DAMPING_RATIO_NO_BOUNCY,
                            SpringForce.STIFFNESS_MEDIUM).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    spring(view, DynamicAnimation.SCALE_X, 1f, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY,
                            SpringForce.STIFFNESS_LOW).start();
                    spring(view, DynamicAnimation.SCALE_Y, 1f, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY,
                            SpringForce.STIFFNESS_LOW).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }
}
