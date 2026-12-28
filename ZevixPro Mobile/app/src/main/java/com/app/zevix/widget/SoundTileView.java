package com.app.zevix.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** A selectable tile with a small picture: the shape of a sound preset, or the size of a room. */
public class SoundTileView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final String label;
    private final int color;
    private final int[] gains; // dB per band, or null for a room
    private final int roomSize; // 0 = no echo
    private final float d;

    private SoundTileView(Context context, String label, int color, int[] gains, int roomSize) {
        super(context);
        this.label = label;
        this.color = color;
        this.gains = gains;
        this.roomSize = roomSize;
        d = getResources().getDisplayMetrics().density;
        setContentDescription(label);
        setClickable(true);
        setFocusable(true);
    }

    public static SoundTileView preset(Context context, String label, int color, int[] gains) {
        return new SoundTileView(context, label, color, gains, 0);
    }

    public static SoundTileView room(Context context, String label, int color, int size) {
        return new SoundTileView(context, label, color, null, size);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        boolean on = isSelected();
        float w = getWidth();
        float h = getHeight();

        rect.set(d, d, w - d, h - d);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on ? color : isPressed() ? 0xFF262932 : 0xFF17191F);
        canvas.drawRoundRect(rect, 14 * d, 14 * d, paint);

        int ink = on ? 0xFF0B0C10 : color;
        float top = 14 * d;
        float bottom = h - 32 * d;
        if (gains != null) {
            float barW = 6 * d;
            float gap = 5 * d;
            float x = 14 * d;
            float mid = (top + bottom) / 2f;
            paint.setColor(ink);
            for (int gain : gains) {
                // Bars grow up for a boost and down for a cut
                float len = Math.max(3 * d, Math.abs(gain) / 9f * (mid - top));
                if (gain == 0) rect.set(x, mid - 1.5f * d, x + barW, mid + 1.5f * d);
                else if (gain > 0) rect.set(x, mid - len, x + barW, mid);
                else rect.set(x, mid, x + barW, mid + len);
                canvas.drawRoundRect(rect, 2 * d, 2 * d, paint);
                x += barW + gap;
            }
        } else {
            // A sound source with one more echo ring for every larger room
            float cx = 18 * d;
            float cy = (top + bottom) / 2f;
            paint.setColor(ink);
            canvas.drawCircle(cx, cy, 3.5f * d, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * d);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 1; i <= roomSize; i++) {
                float r = 3.5f * d + i * 6.5f * d;
                rect.set(cx - r, cy - r, cx + r, cy + r);
                canvas.drawArc(rect, -38, 76, false, paint);
            }
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(on ? 0xFF0B0C10 : 0xFFE8EAF0);
        paint.setTextAlign(Paint.Align.LEFT);
        paint.setFakeBoldText(on);
        float size = 13 * getResources().getDisplayMetrics().scaledDensity;
        paint.setTextSize(size);
        float room = w - 24 * d;
        float textW = paint.measureText(label);
        if (textW > room) paint.setTextSize(size * room / textW);
        canvas.drawText(label, 13 * d, h - 13 * d, paint);
    }
}
