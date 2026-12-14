package com.infectedm.tvloja;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The store's look, matched to the launcher: night colours, the Outfit typeface, frosted pills. */
final class Ui {
    static final int NIGHT = 0xFF0A0C12, SURFACE = 0xFF171A23, TEXT = 0xFFF4F2F8, MUTED = 0xFF9B9AAE,
            AMBER = 0xFFFFC978;

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, int sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(c.getResources().getFont(R.font.outfit));
        t.setFontVariationSettings("'wght' " + weight);
        t.setIncludeFontPadding(false);
        return t;
    }

    static GradientDrawable round(Context c, int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    /** A pill that turns solid when focused; rest is its colour at rest, selected marks the current tab. */
    static TextView pill(Context c, String label, int rest, int restText, Runnable action) {
        TextView t = text(c, 14, restText, 500);
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 18), dp(c, 9), dp(c, 18), dp(c, 10));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, round(c, TEXT, 40));
        bg.addState(new int[]{android.R.attr.state_selected}, round(c, 0x33FFFFFF, 40));
        bg.addState(new int[]{}, round(c, rest, 40));
        t.setBackground(bg);
        t.setTextColor(new ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {android.R.attr.state_selected}, {}},
                new int[]{NIGHT, TEXT, restText}));
        t.setFocusable(true);
        t.setClickable(true);
        t.setOnClickListener(v -> action.run());
        return t;
    }

    static void corners(View v, int radiusDp) {
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View view, Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(view.getContext(), radiusDp));
            }
        });
        v.setClipToOutline(true);
    }

    static Drawable ring(Context c, int radiusDp) {
        GradientDrawable d = round(c, Color.TRANSPARENT, radiusDp);
        d.setStroke(dp(c, 2), TEXT);
        return d;
    }

    static final class Action {
        final String label;
        final Runnable run;

        Action(String label, Runnable run) {
            this.label = label;
            this.run = run;
        }
    }

    /** A centred card with an optional picture; the first action has the focus, Back always closes. */
    static void sheet(Activity a, Bitmap picture, String title, String body, String note, Action... actions) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(a, SURFACE, 24));
        corners(card, 24);
        if (picture != null) {
            ImageView image = new ImageView(a);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setImageBitmap(picture);
            card.addView(image, new LinearLayout.LayoutParams(-1, dp(a, 236)));
        }
        LinearLayout words = new LinearLayout(a);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(a, 28), dp(a, 20), dp(a, 28), dp(a, 22));
        TextView head = text(a, 26, TEXT, 300);
        head.setText(title);
        words.addView(head);
        TextView copy = text(a, 14, MUTED, 400);
        copy.setText(body);
        copy.setLineSpacing(0, 1.2f);
        copy.setMaxLines(5);
        copy.setPadding(0, dp(a, 10), 0, 0);
        words.addView(copy);
        if (note != null) {
            TextView extra = text(a, 13, AMBER, 400);
            extra.setText(note);
            extra.setPadding(0, dp(a, 10), 0, 0);
            words.addView(extra);
        }
        LinearLayout row = new LinearLayout(a);
        row.setPadding(0, dp(a, 20), 0, 0);
        View first = null;
        for (Action action : actions) {
            TextView b = pill(a, action.label, 0x1AFFFFFF, TEXT, () -> {
                d.dismiss();
                if (action.run != null) action.run.run();
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2);
            p.rightMargin = dp(a, 10);
            row.addView(b, p);
            if (first == null) first = b;
        }
        words.addView(row);
        card.addView(words);
        d.setContentView(card);
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(dp(a, 460), WindowManager.LayoutParams.WRAP_CONTENT);
        w.setDimAmount(0.75f);
        d.show();
        if (first != null) first.requestFocus();
    }
}
