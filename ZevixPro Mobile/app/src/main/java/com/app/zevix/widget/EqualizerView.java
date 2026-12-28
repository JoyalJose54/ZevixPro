package com.app.zevix.widget;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PointF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;

import java.util.ArrayList;

public class EqualizerView extends View {

    public interface OnEqualizerChangeListener {
        void onProgressChanged(EqualizerView view, int[] progress, int bandIndex);
        void onStartTrackingTouch(EqualizerView view, int[] progress, int bandIndex);
        void onStopTrackingTouch(EqualizerView view, int[] progress, int bandIndex);
    }

    private Paint paint;
    private int bgLineWidth;
    private int thumbFillColor;
    private int thumbRadius;
    private int textColor;
    private int textSize;
    private int textVerticalMargin;
    private int topTextMargin;
    private int bandCount = 5;
    private int maxProgress = 3000;
    private int[] progress;
    private String[] freqLabels;

    private int viewHeight;
    private int viewWidth;
    private float activeHeight;
    private float baselineY;

    private int activeTouchIndex = -1;
    private float touchLastY;
    private float touchLastX;
    private int touchStartVal;

    private OnEqualizerChangeListener listener;

    public EqualizerView(Context context) {
        this(context, null);
    }

    public EqualizerView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public EqualizerView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        bgLineWidth = dpToPx(4);
        thumbFillColor = Color.parseColor("#ffffff");
        thumbRadius = dpToPx(7);

        textColor = Color.parseColor("#99ffffff");
        textSize = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12, dm);
        textVerticalMargin = dpToPx(14);
        topTextMargin = dpToPx(14);

        freqLabels = new String[]{"60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"};
        progress = new int[]{1500, 1500, 1500, 1500, 1500};
    }

    private int dpToPx(float dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + 0.5f);
    }

    public void setOnEqualizerChangeListener(OnEqualizerChangeListener listener) {
        this.listener = listener;
    }

    public void setFreqLabels(String[] labels) {
        if (labels != null && labels.length > 0) {
            this.freqLabels = labels;
            this.bandCount = labels.length;
            if (this.progress == null || this.progress.length != bandCount) {
                this.progress = new int[bandCount];
                for (int i = 0; i < bandCount; i++) this.progress[i] = maxProgress / 2;
            }
            invalidate();
        }
    }

    public int[] getProgress() {
        return progress;
    }

    public void setProgress(int[] newProgress) {
        if (newProgress == null) return;
        if (progress == null || progress.length != newProgress.length) {
            progress = new int[newProgress.length];
        }
        for (int i = 0; i < newProgress.length; i++) {
            progress[i] = Math.max(0, Math.min(maxProgress, newProgress[i]));
        }
        invalidate();
    }

    public void setProgressWithAnim(int[] targetProgress) {
        if (targetProgress == null) return;
        if (progress == null || progress.length != targetProgress.length) {
            setProgress(targetProgress);
            return;
        }

        ArrayList<Animator> animators = new ArrayList<>();
        for (int i = 0; i < targetProgress.length; i++) {
            final int band = i;
            ValueAnimator anim = ValueAnimator.ofInt(progress[band], targetProgress[band]);
            anim.addUpdateListener(animation -> {
                progress[band] = (int) animation.getAnimatedValue();
                postInvalidate();
            });
            animators.add(anim);
        }
        AnimatorSet set = new AnimatorSet();
        set.setDuration(350);
        set.playTogether(animators);
        set.start();
    }

    public void setBandProgress(int bandIndex, int val) {
        if (progress == null || bandIndex < 0 || bandIndex >= progress.length) return;
        progress[bandIndex] = Math.max(0, Math.min(maxProgress, val));
        invalidate();
    }

    public int getMaxProgress() {
        return maxProgress;
    }

    public void setMaxProgress(int max) {
        this.maxProgress = max;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int hMode = MeasureSpec.getMode(heightMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        if (hMode == MeasureSpec.AT_MOST || hMode == MeasureSpec.UNSPECIFIED) {
            h = dpToPx(190);
        }
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        this.viewWidth = w;
        this.viewHeight = h;

        int padTop = getPaddingTop();
        int padBottom = getPaddingBottom();

        // Top dB text takes ~20dp, bottom freq text takes ~20dp
        float topSpacing = topTextMargin + textSize + thumbRadius;
        float bottomSpacing = textVerticalMargin + textSize + thumbRadius;

        this.activeHeight = h - padTop - padBottom - topSpacing - bottomSpacing;
        this.baselineY = h - padBottom - bottomSpacing;
    }

    private float getBandCenterX(int index) {
        if (bandCount <= 1) return viewWidth / 2f;
        float usableWidth = viewWidth - getPaddingLeft() - getPaddingRight() - (thumbRadius * 2);
        float step = usableWidth / (bandCount - 1);
        return getPaddingLeft() + thumbRadius + (index * step);
    }

    private PointF[] calculateThumbPoints() {
        PointF[] points = new PointF[bandCount];
        for (int i = 0; i < bandCount; i++) {
            float x = getBandCenterX(i);
            float ratio = (float) progress[i] / (float) maxProgress;
            float y = baselineY - (ratio * activeHeight);
            points[i] = new PointF(x, y);
        }
        return points;
    }

    /** One color per band, from warm bass to cool treble. */
    public static final int[] BAND_COLORS = {0xFFFF6B5E, 0xFFFFB02E, 0xFF35D07F, 0xFF2EB8E6, 0xFF9B7BFF};

    private int bandColor(int index) {
        if (bandCount <= 1) return BAND_COLORS[0];
        return BAND_COLORS[Math.round(index * (BAND_COLORS.length - 1) / (float) (bandCount - 1))];
    }

    private final Path curve = new Path();
    private final Path area = new Path();

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bandCount <= 0 || progress == null || progress.length < bandCount) return;

        PointF[] thumbs = calculateThumbPoints();
        float zeroY = baselineY - activeHeight / 2f;
        float left = thumbs[0].x;
        float right = thumbs[bandCount - 1].x;
        paint.setStrokeCap(Paint.Cap.ROUND);

        // 1. 0 dB line
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0x26FFFFFF);
        paint.setStrokeWidth(dpToPx(1));
        canvas.drawLine(left, zeroY, right, zeroY, paint);

        // 2. Tracks
        paint.setStrokeWidth(bgLineWidth);
        paint.setColor(0xFF2A2D36);
        for (int i = 0; i < bandCount; i++) {
            canvas.drawLine(thumbs[i].x, baselineY, thumbs[i].x, baselineY - activeHeight, paint);
        }

        // 3. Smooth response curve, filled down to the 0 dB line
        if (bandCount > 1) {
            curve.reset();
            curve.moveTo(left, thumbs[0].y);
            for (int i = 1; i < bandCount; i++) {
                float mid = (thumbs[i - 1].x + thumbs[i].x) / 2f;
                curve.cubicTo(mid, thumbs[i - 1].y, mid, thumbs[i].y, thumbs[i].x, thumbs[i].y);
            }
            area.set(curve);
            area.lineTo(right, zeroY);
            area.lineTo(left, zeroY);
            area.close();
            int[] colors = new int[bandCount];
            for (int i = 0; i < bandCount; i++) colors[i] = bandColor(i);
            paint.setColor(Color.WHITE);
            paint.setShader(new LinearGradient(left, 0, right, 0, colors, null, Shader.TileMode.CLAMP));
            paint.setStyle(Paint.Style.FILL);
            paint.setAlpha(56);
            canvas.drawPath(area, paint);
            paint.setAlpha(255);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dpToPx(3));
            canvas.drawPath(curve, paint);
            paint.setShader(null);
        }

        // 4. Thumbs; the one being moved grows
        for (int i = 0; i < bandCount; i++) {
            float r = i == activeTouchIndex ? thumbRadius * 1.35f : thumbRadius;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(thumbFillColor);
            canvas.drawCircle(thumbs[i].x, thumbs[i].y, r, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dpToPx(3));
            paint.setColor(bandColor(i));
            canvas.drawCircle(thumbs[i].x, thumbs[i].y, r, paint);
        }

        // 5. dB above and frequency below each band; the outer labels stay inside the view
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(textSize);
        paint.setTextAlign(Paint.Align.CENTER);
        int centerVal = maxProgress / 2;
        for (int i = 0; i < bandCount; i++) {
            int db = Math.round((progress[i] - centerVal) / 100f);
            paint.setColor(db == 0 ? textColor : bandColor(i));
            drawLabel(canvas, (db > 0 ? "+" : "") + db + "dB", thumbs[i].x, getPaddingTop() + textSize);
            paint.setColor(textColor);
            String freq = (freqLabels != null && i < freqLabels.length) ? freqLabels[i] : "";
            drawLabel(canvas, freq, thumbs[i].x, viewHeight - getPaddingBottom() - dpToPx(3));
        }
    }

    private void drawLabel(Canvas canvas, String text, float x, float y) {
        float half = paint.measureText(text) / 2f;
        canvas.drawText(text, Math.max(half, Math.min(viewWidth - half, x)), y, paint);
    }

    private int findClosestBand(float touchX, float touchY) {
        float minDist = Float.MAX_VALUE;
        int closestIndex = -1;
        float touchSlop = dpToPx(36);

        for (int i = 0; i < bandCount; i++) {
            float x = getBandCenterX(i);
            float dist = Math.abs(touchX - x);
            if (dist < touchSlop && dist < minDist) {
                minDist = dist;
                closestIndex = i;
            }
        }
        return closestIndex;
    }

    private void requestDisallowIntercept(boolean disallow) {
        ViewParent parent = getParent();
        if (parent != null) {
            parent.requestDisallowInterceptTouchEvent(disallow);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;

        float x = event.getX();
        float y = event.getY();

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                activeTouchIndex = findClosestBand(x, y);
                if (activeTouchIndex >= 0) {
                    requestDisallowIntercept(true);
                    touchLastX = x;
                    touchLastY = y;
                    touchStartVal = progress[activeTouchIndex];

                    updateProgressFromTouch(activeTouchIndex, y);
                    if (listener != null) {
                        listener.onStartTrackingTouch(this, progress, activeTouchIndex);
                        listener.onProgressChanged(this, progress, activeTouchIndex);
                    }
                    return true;
                }
                break;

            case MotionEvent.ACTION_MOVE:
                if (activeTouchIndex >= 0) {
                    updateProgressFromTouch(activeTouchIndex, y);
                    if (listener != null) {
                        listener.onProgressChanged(this, progress, activeTouchIndex);
                    }
                    return true;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (activeTouchIndex >= 0) {
                    requestDisallowIntercept(false);
                    if (listener != null) {
                        listener.onStopTrackingTouch(this, progress, activeTouchIndex);
                    }
                    activeTouchIndex = -1;
                    invalidate();
                    return true;
                }
                break;
        }
        return super.onTouchEvent(event);
    }

    private void updateProgressFromTouch(int bandIndex, float touchY) {
        if (activeHeight <= 0) return;
        float relativeY = baselineY - touchY;
        float ratio = relativeY / activeHeight;
        int val = Math.round(ratio * maxProgress);
        val = Math.max(0, Math.min(maxProgress, val));

        progress[bandIndex] = val;
        invalidate();
    }
}

