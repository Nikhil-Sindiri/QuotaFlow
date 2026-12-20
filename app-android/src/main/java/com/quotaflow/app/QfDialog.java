package com.quotaflow.app;

import android.app.Activity;
import android.content.DialogInterface;
import android.view.View;
import java.util.function.BooleanSupplier;

/** Dialog builder whose card morphs out of the tapped control (see {@link MorphSheet}). */
class QfDialog {
    final Activity activity;
    CharSequence title;
    CharSequence message;
    View body;
    boolean cancelable = true;
    CharSequence positive;
    CharSequence negative;
    CharSequence neutral;
    DialogInterface.OnClickListener positiveListener;
    DialogInterface.OnClickListener negativeListener;
    DialogInterface.OnClickListener neutralListener;
    DialogInterface.OnDismissListener dismissListener;
    BooleanSupplier validator;
    private View origin;

    QfDialog(Activity activity) {
        this.activity = activity;
    }

    QfDialog setTitle(CharSequence t) {
        title = t;
        return this;
    }

    QfDialog setMessage(CharSequence m) {
        message = m;
        return this;
    }

    QfDialog setView(View v) {
        body = v;
        return this;
    }

    QfDialog setCancelable(boolean c) {
        cancelable = c;
        return this;
    }

    QfDialog setPositiveButton(CharSequence text, DialogInterface.OnClickListener l) {
        positive = text;
        positiveListener = l;
        return this;
    }

    QfDialog setNegativeButton(CharSequence text, DialogInterface.OnClickListener l) {
        negative = text;
        negativeListener = l;
        return this;
    }

    QfDialog setNeutralButton(CharSequence text, DialogInterface.OnClickListener l) {
        neutral = text;
        neutralListener = l;
        return this;
    }

    QfDialog setOnDismissListener(DialogInterface.OnDismissListener l) {
        dismissListener = l;
        return this;
    }

    /** The control the card grows out of; defaults to wherever the user last touched. */
    QfDialog setOrigin(View v) {
        origin = v;
        return this;
    }

    /** The positive button only closes the dialog when this returns true. */
    QfDialog validate(BooleanSupplier check) {
        validator = check;
        return this;
    }

    MorphSheet show() {
        return MorphSheet.show(this, origin);
    }
}
