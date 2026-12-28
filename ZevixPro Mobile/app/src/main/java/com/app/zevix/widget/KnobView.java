package com.app.zevix.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/** Rotary dial for 0-100 %. Drag around it, or up and down, to turn it. */
public class KnobView extends View {

    public interface OnKnobChangeListener {
        void onKnobChanged(int percent);
    }

    private static final float START_ANGLE = 135f;
    private static final float SWEEP = 270f;
    private static final int TICKS = 31;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int percent = 0;
    private int color = 0xFFFF6B5E;
    private OnKnobChangeListener listener;
    private float lastAngle;
    private float lastY;
    private float exact;
    private boolean onRim;

    public KnobView(Context context) {
        this(context, null);
    }

    public KnobView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setFocusable(true);
    }

    public void setColor(int color) {
        this.color = color;
        invalidate();
    }

    public void setOnKnobChangeListener(OnKnobChangeListener listener) {
        this.listener = listener;
    }

    public int getPercent() {
        return percent;
    }

    public void setPercent(int value) {
        percent = Math.max(0, Math.min(100, value));
        invalidate();
    }

    private void changeTo(int value) {
        int old = percent;
        setPercent(value);
        if (percent != old && listener != null) listener.onKnobChanged(percent);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float d = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(cx, cy) - 2 * d;
        float needle = START_ANGLE + SWEEP * percent / 100f;

        // Ring of ticks that lights up to the current value
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(2.5f * d);
        for (int i = 0; i < TICKS; i++) {
            float at = i / (float) (TICKS - 1);
            boolean lit = percent > 0 && at * 100 <= percent;
            paint.setColor(lit ? color : 0xFF33363F);
            double a = Math.toRadians(START_ANGLE + SWEEP * at);
            float cos = (float) Math.cos(a);
            float sin = (float) Math.sin(a);
            canvas.drawLine(cx + cos * (r - 7 * d), cy + sin * (r - 7 * d), cx + cos * r, cy + sin * r, paint);
        }

        // Body
        float body = r - 14 * d;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF262932);
        canvas.drawCircle(cx, cy, body, paint);
        paint.setColor(0xFF1A1C22);
        canvas.drawCircle(cx, cy, body - 5 * d, paint);

        // Pointer
        double a = Math.toRadians(needle);
        paint.setColor(color);
        canvas.drawCircle(cx + (float) Math.cos(a) * (body - 13 * d), cy + (float) Math.sin(a) * (body - 13 * d), 4 * d, paint);

        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(body * 0.42f);
        paint.setFakeBoldText(true);
        canvas.drawText(percent + "%", cx, cy + body * 0.15f, paint);
        paint.setFakeBoldText(false);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        float dx = event.getX() - getWidth() / 2f;
        float dy = event.getY() - getHeight() / 2f;
        float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                lastAngle = angle;
                lastY = event.getY();
                exact = percent;
                onRim = Math.hypot(dx, dy) > Math.min(getWidth(), getHeight()) * 0.22f;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (onRim) {
                    float turn = angle - lastAngle;
                    if (turn > 180) turn -= 360;
                    if (turn < -180) turn += 360;
                    exact += turn / SWEEP * 100f;
                } else {
                    exact += (lastY - event.getY()) / getHeight() * 100f;
                }
                exact = Math.max(0, Math.min(100, exact));
                lastAngle = angle;
                lastY = event.getY();
                changeTo(Math.round(exact));
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                getParent().requestDisallowInterceptTouchEvent(false);
                return true;
        }
        return super.onTouchEvent(event);
    }

    // Screen readers treat it like a slider
    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.setClassName("android.widget.SeekBar");
        info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(
                AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, 0, 100, percent));
        if (isEnabled()) {
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (isEnabled() && action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) {
            changeTo(percent + 5);
            return true;
        }
        if (isEnabled() && action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
            changeTo(percent - 5);
            return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }
}
