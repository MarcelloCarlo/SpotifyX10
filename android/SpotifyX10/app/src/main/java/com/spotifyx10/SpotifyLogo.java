package com.spotifyx10;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

public class SpotifyLogo {

    public static Bitmap create(int size) {
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float cx = size / 2f;
        float cy = size / 2f;
        float r = size / 2f;

        // Green circle background (2010 lime green)
        Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        circlePaint.setColor(Color.rgb(132, 189, 0));
        circlePaint.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, r, circlePaint);

        // Three curved sound wave arcs (white)
        Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        arcPaint.setColor(Color.WHITE);
        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeCap(Paint.Cap.ROUND);

        float[] radii = {r * 0.28f, r * 0.50f, r * 0.72f};
        float[] strokes = {size * 0.08f, size * 0.08f, size * 0.08f};

        for (int i = 0; i < 3; i++) {
            arcPaint.setStrokeWidth(strokes[i]);
            float ar = radii[i];
            RectF oval = new RectF(cx - ar, cy - ar, cx + ar, cy + ar);
            c.drawArc(oval, -55, -70, false, arcPaint);
        }

        return bmp;
    }
}
