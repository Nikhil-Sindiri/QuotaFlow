package com.quotaflow.app;

import android.content.Context;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Material dialog whose window springs in instead of the stock fade. */
class QfDialog extends MaterialAlertDialogBuilder {
    QfDialog(Context context) {
        super(context);
    }

    @Override
    public AlertDialog create() {
        AlertDialog dialog = super.create();
        dialog.setOnShowListener(d -> {
            if (dialog.getWindow() != null) {
                Springs.popIn(dialog.getWindow().getDecorView());
            }
        });
        return dialog;
    }
}
