package com.fimi.fix;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.TextView;
import java.util.WeakHashMap;

/** Keeps short button labels on one line: translated texts are longer than the originals. */
public class UiFix implements ViewTreeObserver.OnGlobalLayoutListener {
    private static final WeakHashMap<View, Boolean> SEEN = new WeakHashMap<View, Boolean>();
    private final View root;

    private UiFix(View root) {
        this.root = root;
    }

    public static void watch(Activity a) {
        try {
            if (Build.VERSION.SDK_INT < 26) return;
            View d = a.getWindow().getDecorView();
            if (SEEN.containsKey(d)) return;
            SEEN.put(d, Boolean.TRUE);
            d.getViewTreeObserver().addOnGlobalLayoutListener(new UiFix(d));
        } catch (Throwable t) {
        }
    }

    public void onGlobalLayout() {
        try {
            walk(root);
        } catch (Throwable t) {
        }
    }

    private static void walk(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i));
        } else if (v instanceof Button && !(v instanceof CompoundButton)) {
            fit((TextView) v);
        }
    }

    private static void fit(TextView b) {
        if (b.getVisibility() != View.VISIBLE || b.getLineCount() < 2) return;
        if (b.getAutoSizeTextType() != TextView.AUTO_SIZE_TEXT_TYPE_NONE) return;
        CharSequence t = b.getText();
        if (t == null || t.length() > 24 || t.toString().indexOf('\n') >= 0) return;
        int max = Math.round(b.getTextSize());
        int min = Math.max(1, max / 2);
        if (max <= min) return;
        float dp = b.getResources().getDisplayMetrics().density;
        int pad = Math.round(2 * dp);
        b.setPadding(Math.min(b.getPaddingLeft(), pad), b.getPaddingTop(),
                Math.min(b.getPaddingRight(), pad), b.getPaddingBottom());
        b.setMaxLines(1);
        b.setAutoSizeTextTypeUniformWithConfiguration(min, max, 1, 0);
    }
}
