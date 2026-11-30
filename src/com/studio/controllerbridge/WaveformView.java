package com.studio.controllerbridge;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class WaveformView extends View {
    private final float[] samples = new float[120];
    private int index = 0;
    private boolean filled = false;
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float min = -10f;
    private float max = 10f;

    public WaveformView(Context c) { super(c); init(); }
    public WaveformView(Context c, AttributeSet a) { super(c, a); init(); }

    private void init() {
        linePaint.setStrokeWidth(4f);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setColor(0xFF00C853);
        axisPaint.setStrokeWidth(2f);
        axisPaint.setColor(0xFF888888);
    }

    public void setRange(float min, float max) {
        if (max <= min) max = min + 1f;
        this.min = min;
        this.max = max;
    }

    public void addSample(float v) {
        samples[index] = v;
        index = (index + 1) % samples.length;
        if (index == 0) filled = true;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float mid = h / 2f;
        canvas.drawLine(0, mid, w, mid, axisPaint);
        int count = filled ? samples.length : index;
        if (count < 2) return;
        float dx = w / (float) (samples.length - 1);
        float prevX = 0f, prevY = valueToY(getSampleAt(0, count), h);
        for (int i = 1; i < count; i++) {
            float x = i * dx;
            float y = valueToY(getSampleAt(i, count), h);
            canvas.drawLine(prevX, prevY, x, y, linePaint);
            prevX = x; prevY = y;
        }
    }

    private float getSampleAt(int i, int count) {
        int start = filled ? index : 0;
        int idx = (start + i) % samples.length;
        if (!filled && idx >= count) idx = count - 1;
        return samples[idx];
    }

    private float valueToY(float v, float h) {
        float clamped = Math.max(min, Math.min(max, v));
        float norm = (clamped - min) / (max - min);
        return h - norm * h;
    }
}
