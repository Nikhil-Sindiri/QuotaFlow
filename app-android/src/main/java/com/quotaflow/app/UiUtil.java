package com.quotaflow.app;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;
import java.math.BigDecimal;
import java.util.function.BooleanSupplier;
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

    /** Trimmed text, or null (with an inline error on the field) when empty. */
    static String requiredText(EditText field) {
        String text = field.getText().toString().trim();
        if (text.isEmpty()) {
            field.setError("Required");
            return null;
        }
        field.setError(null);
        return text;
    }

    /** Parsed amount, or null (with an inline error on the field) when empty, invalid, or zero if not allowed. */
    static BigDecimal requiredAmount(EditText field, boolean allowZero) {
        if (field.getText().toString().trim().isEmpty()) {
            field.setError("Required");
            return null;
        }
        BigDecimal value = parseAmount(field.getText());
        if (value == null) {
            field.setError("Enter a valid amount");
            return null;
        }
        if (!allowZero && value.signum() == 0) {
            field.setError("Must be greater than 0");
            return null;
        }
        field.setError(null);
        return value;
    }

    /**
     * Shows the dialog; the positive button only dismisses it when {@code onConfirm} returns true,
     * so invalid input stays on screen with its inline errors. The builder needs a positive button label.
     */
    static AlertDialog showValidated(AlertDialog.Builder builder, BooleanSupplier onConfirm) {
        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (onConfirm.getAsBoolean()) {
                dialog.dismiss();
            }
        });
        return dialog;
    }
}
