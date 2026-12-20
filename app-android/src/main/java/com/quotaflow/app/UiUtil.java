package com.quotaflow.app;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.widget.LinearLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import androidx.appcompat.app.AlertDialog;
import java.math.BigDecimal;
import java.util.function.BooleanSupplier;
import java.text.NumberFormat;
import java.util.Locale;

final class UiUtil {
    private static final Locale INDIA = new Locale("en", "IN");

    private UiUtil() {
    }

    static String monthName(java.time.YearMonth m) {
        return m.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.getDefault()));
    }

    /** Green below 75% of a budget used, amber up to 100%, rose once it is exceeded. */
    static int statusColor(Context context, float fractionUsed) {
        int res = fractionUsed >= 1f ? R.color.status_bad : fractionUsed >= 0.75f ? R.color.status_warn
                : R.color.status_good;
        return androidx.core.content.ContextCompat.getColor(context, res);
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

    /** An outlined Material text field; the returned EditText lives inside a TextInputLayout. */
    static EditText textField(Context context, String hint, String initial, int inputType) {
        TextInputLayout layout = new TextInputLayout(context, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        layout.setHint(hint.replace(" (₹)", ""));
        if (hint.contains("₹")) {
            layout.setPrefixText("₹ ");
        }
        TextInputEditText field = new TextInputEditText(layout.getContext());
        field.setInputType(inputType);
        field.setSingleLine(true);
        if (initial != null) {
            field.setText(initial);
        }
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                layout.setError(null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        layout.addView(field, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return field;
    }

    static android.graphics.drawable.GradientDrawable rounded(int color, int radiusPx) {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    static EditText decimalField(Context context, String hint, String initial) {
        return textField(context, hint, initial,
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }

    static EditText nameField(Context context, String hint, String initial) {
        return textField(context, hint, initial,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
    }

    static EditText noteField(Context context, String hint, String initial) {
        return textField(context, hint, initial,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    }

    private static void setError(EditText field, String message) {
        if (field.getParent() != null && field.getParent().getParent() instanceof TextInputLayout) {
            ((TextInputLayout) field.getParent().getParent()).setError(message);
        } else {
            field.setError(message);
        }
    }

    /** A vertical dialog form with spacing between fields. */
    static LinearLayout form(Context context, View... children) {
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 24);
        box.setPadding(pad, dp(context, 8), pad, 0);
        for (View child : children) {
            View target = child;
            if (child instanceof EditText && child.getParent() != null
                    && child.getParent().getParent() instanceof TextInputLayout) {
                target = (View) child.getParent().getParent();
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(context, 12);
            box.addView(target, lp);
        }
        return box;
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
            setError(field, "Required");
            return null;
        }
        setError(field, null);
        return text;
    }

    /** Parsed amount, or null (with an inline error on the field) when empty, invalid, or zero if not allowed. */
    static BigDecimal requiredAmount(EditText field, boolean allowZero) {
        if (field.getText().toString().trim().isEmpty()) {
            setError(field, "Required");
            return null;
        }
        BigDecimal value = parseAmount(field.getText());
        if (value == null) {
            setError(field, "Enter a valid amount");
            return null;
        }
        if (!allowZero && value.signum() == 0) {
            setError(field, "Must be greater than 0");
            return null;
        }
        setError(field, null);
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
