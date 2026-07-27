package com.spotifyx10;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.PaintDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.RoundRectShape;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;

public class UI {
    // 2010-era Spotify colors
    public static final int BG_DARK = Color.rgb(24, 24, 24);
    public static final int BG_MID = Color.rgb(40, 40, 40);
    public static final int BG_LIGHT = Color.rgb(60, 60, 60);
    public static final int SURFACE = Color.rgb(50, 50, 50);
    public static final int ACCENT = Color.rgb(132, 189, 0);    // 2010 Spotify Pantone 376
    public static final int ACCENT_DARK = Color.rgb(100, 150, 0);
    public static final int TEXT = Color.rgb(240, 240, 240);
    public static final int TEXT_DIM = Color.rgb(160, 160, 160);
    public static final int DIVIDER = Color.rgb(55, 55, 55);
    public static final int INPUT_BG = Color.rgb(35, 35, 35);

    public static LinearLayout verticalLayout(Context ctx) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setBackgroundColor(BG_DARK);
        return ll;
    }

    public static LinearLayout horizontalLayout(Context ctx) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.HORIZONTAL);
        return ll;
    }

    public static TextView label(Context ctx, String text, int color, float sizeSp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(sizeSp);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    public static TextView labelNormal(Context ctx, String text, int color, float sizeSp) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(sizeSp);
        return tv;
    }

    public static EditText input(Context ctx, String hint) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setTextColor(TEXT);
        et.setHintTextColor(TEXT_DIM);
        et.setTextSize(13);
        et.setSingleLine(true);
        et.setBackgroundColor(INPUT_BG);
        et.setPadding(8, 6, 8, 6);
        return et;
    }

    public static Button styledButton(Context ctx, String text) {
        Button btn = new Button(ctx);
        btn.setText(text);
        btn.setTextSize(13);
        btn.setTextColor(TEXT);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG_LIGHT);
        bg.setCornerRadius(4);
        bg.setStroke(1, Color.rgb(80, 80, 80));
        btn.setBackgroundDrawable(bg);
        btn.setPadding(10, 8, 10, 8);
        return btn;
    }

    public static Button accentButton(Context ctx, String text) {
        Button btn = new Button(ctx);
        btn.setText(text);
        btn.setTextSize(13);
        btn.setTextColor(Color.WHITE);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ACCENT);
        bg.setCornerRadius(4);
        btn.setBackgroundDrawable(bg);
        btn.setPadding(12, 8, 12, 8);
        return btn;
    }

    public static Button controlButton(Context ctx, String text) {
        Button btn = new Button(ctx);
        btn.setText(text);
        btn.setTextSize(18);
        btn.setTextColor(TEXT);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(BG_MID);
        bg.setCornerRadius(20);
        bg.setStroke(1, BG_LIGHT);
        btn.setBackgroundDrawable(bg);
        btn.setPadding(6, 6, 6, 6);
        return btn;
    }

    public static ListView list(Context ctx) {
        ListView lv = new ListView(ctx);
        lv.setBackgroundColor(BG_DARK);
        lv.setCacheColorHint(BG_DARK);
        lv.setDivider(null);
        lv.setDividerHeight(0);
        return lv;
    }

    public static View divider(Context ctx) {
        View v = new View(ctx);
        v.setBackgroundColor(DIVIDER);
        return v;
    }

    public static View topBar(Context ctx) {
        View v = new View(ctx);
        GradientDrawable gd = new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{Color.rgb(70, 70, 70), BG_MID});
        v.setBackgroundDrawable(gd);
        return v;
    }

    public static LinearLayout.LayoutParams fill() {
        return new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.FILL_PARENT,
            LinearLayout.LayoutParams.FILL_PARENT);
    }

    public static LinearLayout.LayoutParams fillW() {
        return new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.FILL_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams wrapW() {
        return new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams weighted(float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            0, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.weight = weight;
        return lp;
    }

    public static LinearLayout.LayoutParams weightedFill(float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.FILL_PARENT, 0);
        lp.weight = weight;
        return lp;
    }

    public static LinearLayout.LayoutParams fixedH(int heightDp, Context ctx) {
        float d = ctx.getResources().getDisplayMetrics().density;
        return new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.FILL_PARENT, (int)(heightDp * d));
    }

    public static void pad(View v, int dp) {
        float d = v.getContext().getResources().getDisplayMetrics().density;
        int px = (int)(dp * d);
        v.setPadding(px, px, px, px);
    }

    public static void padH(View v, int dp) {
        float d = v.getContext().getResources().getDisplayMetrics().density;
        int px = (int)(dp * d);
        v.setPadding(px, 0, px, 0);
    }
}
