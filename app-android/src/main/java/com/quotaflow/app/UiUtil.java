package com.quotaflow.app;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.widget.EditText;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

final class UiUtil {
    private static final Locale INDIA = new Locale("en", "IN");

    private UiUtil() {
    }

    static String money(BigDecimal value) {
        NumberFormat nf = NumberFormat.getNumberInstance(INDIA);
        nf.setMinimumFractionDigits(2);
        nf.setMaximumFractionDigits(2);
        return (value.signum() < 0 ? "-₹" : "₹") + nf.format(value.abs());
    }

    static int dp(Context context, int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    /** Pads the root view by the system bars so content doesn't draw under the status/navigation bars. */
    static void applySystemBarInsets(View root) {
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    static EditText decimalField(Context context, String hint, String initial) {
        EditText field = new EditText(context);
        field.setHint(hint);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (initial != null) {
            field.setText(initial);
        }
        return field;
    }

    /** Parses a non-negative amount; returns null for empty or invalid input. */
    static BigDecimal parseAmount(CharSequence text) {
        try {
            BigDecimal value = new BigDecimal(text.toString().trim());
            return value.signum() < 0 ? null : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
