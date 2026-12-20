package com.quotaflow.app;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.FloatPropertyCompat;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import com.google.android.material.color.MaterialColors;
import java.util.ArrayList;
import java.util.List;

/** A dropdown that unfolds in place as part of its own card: the list springs open and its rows stagger in. */
class DropdownField extends LinearLayout {
    private static final int ROW_DP = 48;
    private static final int MAX_ROWS = 5;

    private final List<String> options;
    private final List<TextView> rows = new ArrayList<>();
    private final TextView value;
    private final TextView chevron;
    private final ScrollView listWrap;
    private final float openHeight;
    private final int accent;
    private final int onSurface;
    private float open;
    private boolean expanded;
    private int selected;
    private SpringAnimation spring;

    private final FloatPropertyCompat<DropdownField> openProp = new FloatPropertyCompat<>("open") {
        @Override
        public float getValue(DropdownField f) {
            return f.open;
        }

        @Override
        public void setValue(DropdownField f, float v) {
            f.applyOpen(v);
        }
    };

    DropdownField(Context context, String label, List<String> options) {
        super(context);
        this.options = options;
        setOrientation(VERTICAL);
        accent = MaterialColors.getColor(context, com.google.android.material.R.attr.colorPrimary, 0);
        onSurface = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurface, 0);
        int outline = MaterialColors.getColor(context, com.google.android.material.R.attr.colorOutline, 0);

        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(UiUtil.dp(context, 14));
        bg.setStroke(UiUtil.dp(context, 1), outline);
        setBackground(bg);

        LinearLayout head = new LinearLayout(context);
        head.setOrientation(HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(UiUtil.dp(context, 16), UiUtil.dp(context, 8), UiUtil.dp(context, 16), UiUtil.dp(context, 8));
        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(VERTICAL);
        TextView caption = new TextView(context);
        caption.setText(label);
        caption.setTextSize(12);
        caption.setTextColor(MaterialColors.getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant, 0));
        value = new TextView(context);
        value.setTextSize(16);
        value.setTextColor(onSurface);
        texts.addView(caption);
        texts.addView(value);
        head.addView(texts, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        chevron = new TextView(context);
        chevron.setText("▾");
        chevron.setTextSize(18);
        chevron.setTextColor(accent);
        head.addView(chevron);
        head.setOnClickListener(v -> toggle());
        addView(head, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout list = new LinearLayout(context);
        list.setOrientation(VERTICAL);
        for (int i = 0; i < options.size(); i++) {
            int index = i;
            TextView row = new TextView(context);
            row.setText(options.get(i));
            row.setTextSize(15);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(UiUtil.dp(context, 16), 0, UiUtil.dp(context, 16), 0);
            row.setOnClickListener(v -> select(index));
            rows.add(row);
            list.addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiUtil.dp(context, ROW_DP)));
        }
        listWrap = new ScrollView(context);
        listWrap.addView(list);
        listWrap.setVisibility(GONE);
        addView(listWrap, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        openHeight = UiUtil.dp(context, ROW_DP) * Math.min(options.size(), MAX_ROWS);
        select(0);
        applyOpen(0f);
    }

    int selectedIndex() {
        return selected;
    }

    boolean isExpanded() {
        return expanded;
    }

    void collapse() {
        if (expanded) {
            toggle();
        }
    }

    private void select(int index) {
        selected = index;
        value.setText(options.get(index));
        for (int i = 0; i < rows.size(); i++) {
            boolean on = i == index;
            rows.get(i).setTextColor(on ? accent : onSurface);
            rows.get(i).setBackgroundColor(on ? (accent & 0x00FFFFFF) | 0x1F000000 : 0);
        }
        if (expanded) {
            toggle();
        }
    }

    private void toggle() {
        expanded = !expanded;
        if (spring != null) {
            spring.cancel();
        }
        spring = new SpringAnimation(this, openProp, expanded ? 1f : 0f);
        spring.getSpring()
                .setDampingRatio(expanded ? 0.7f : SpringForce.DAMPING_RATIO_NO_BOUNCY)
                .setStiffness(expanded ? 380f : 700f);
        spring.setMinimumVisibleChange(1f / 400f);
        spring.start();
        Springs.spring(chevron, DynamicAnimation.ROTATION, expanded ? 180f : 0f, 0.6f,
                SpringForce.STIFFNESS_LOW).start();
    }

    private void applyOpen(float v) {
        open = v;
        ViewGroup.LayoutParams lp = listWrap.getLayoutParams();
        lp.height = Math.max(0, Math.round(openHeight * v));
        listWrap.setLayoutParams(lp);
        listWrap.setVisibility(lp.height == 0 ? GONE : VISIBLE);
        int n = rows.size();
        for (int i = 0; i < n; i++) {
            float t = Math.max(0f, Math.min(1f, v * (1 + 0.25f * (n - 1)) - 0.25f * i));
            rows.get(i).setAlpha(t);
            rows.get(i).setTranslationY((t - 1f) * UiUtil.dp(getContext(), 10));
        }
    }
}
