package app.mfilm.darkroom;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.util.AttributeSet;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * The preview picture on its own view: the rendered frame, the original
 * picture behind it, and the ways to compare them (hold, a side-by-side
 * slider, or the original on top of the rendered frame). Pinch to zoom is a
 * setting; a double tap puts the zoom back to fit.
 */
public class PreviewView extends View {

    public static final int MODE_HOLD = 0;
    public static final int MODE_SIDE = 1;
    public static final int MODE_TOP = 2;

    public interface OnHoldListener {
        void onHold(boolean holding);
    }

    private Bitmap render, original;
    private int mode = MODE_HOLD;
    private boolean holding;
    private float split = 0.5f;
    private boolean zoomEnabled = true;
    private float zoom = 1f, panX, panY;
    private float lastX, lastY, downX, downY;
    private boolean draggingSplit;
    private int touchSlop;
    private OnHoldListener holdListener;

    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint divider = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);

    private ScaleGestureDetector scaleDetector;
    private GestureDetector tapDetector;

    public PreviewView(Context c) {
        super(c);
        init(c);
    }

    public PreviewView(Context c, AttributeSet a) {
        super(c, a);
        init(c);
    }

    public PreviewView(Context c, AttributeSet a, int defStyle) {
        super(c, a, defStyle);
        init(c);
    }

    private void init(Context c) {
        float d = c.getResources().getDisplayMetrics().density;
        touchSlop = ViewConfiguration.get(c).getScaledTouchSlop();
        divider.setColor(0xFFE0A33E);
        divider.setStrokeWidth(3f * d);
        knob.setColor(0xFFE0A33E);
        knob.setAntiAlias(true);
        scaleDetector = new ScaleGestureDetector(c,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(ScaleGestureDetector det) {
                        if (!zoomEnabled || render == null) return false;
                        zoom = clampf(zoom * det.getScaleFactor(), 1f, 8f);
                        if (zoom <= 1.001f) { zoom = 1f; panX = 0; panY = 0; }
                        else clampPan();
                        invalidate();
                        return true;
                    }
                });
        tapDetector = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) {
                resetZoom();
                return true;
            }
        });
    }

    public void setBitmaps(Bitmap rendered, Bitmap plain) {
        render = rendered;
        original = plain;
        split = 0.5f;                 // a new print starts with the divider in the middle
        draggingSplit = false;
        clampPan();
        invalidate();
    }

    public void setMode(int m) {
        mode = m;
        split = 0.5f;
        if (m == MODE_HOLD) resetZoom();
        invalidate();
    }

    public int getMode() { return mode; }

    public void setZoomEnabled(boolean on) {
        zoomEnabled = on;
        if (!on) resetZoom();
    }

    public void setOnHoldListener(OnHoldListener l) { holdListener = l; }

    public void setHolding(boolean on) {
        if (holding == on) return;
        holding = on;
        if (holdListener != null) holdListener.onHold(on);
        invalidate();
    }

    public boolean isHolding() { return holding; }

    public void resetZoom() {
        zoom = 1f;
        panX = 0;
        panY = 0;
        invalidate();
    }

    private void clampPan() {
        if (render == null || getWidth() == 0 || getHeight() == 0) { panX = 0; panY = 0; return; }
        float base = Math.min((float) getWidth() / render.getWidth(),
                (float) getHeight() / render.getHeight());
        float sc = base * zoom;
        float maxX = Math.max(0f, (render.getWidth() * sc - getWidth()) / 2f);
        float maxY = Math.max(0f, (render.getHeight() * sc - getHeight()) / 2f);
        panX = clampf(panX, -maxX, maxX);
        panY = clampf(panY, -maxY, maxY);
    }

    private static float clampf(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (render == null || render.isRecycled()) return;
        float vw = getWidth(), vh = getHeight();
        if (vw <= 0 || vh <= 0) return;
        float bw = render.getWidth(), bh = render.getHeight();
        float base = Math.min(vw / bw, vh / bh);
        float sc = base * zoom;
        clampPan();
        float cx = vw / 2f + panX, cy = vh / 2f + panY;

        if (mode == MODE_HOLD || original == null || original.isRecycled()) {
            Bitmap b = (holding && original != null && !original.isRecycled()) ? original : render;
            drawAt(canvas, b, cx, cy, sc);
            return;
        }
        if (mode == MODE_SIDE) {
            float sx = split * vw;
            canvas.save();
            canvas.clipRect(0, 0, sx, vh);
            drawAt(canvas, original, cx, cy, sc);
            canvas.restore();
            canvas.save();
            canvas.clipRect(sx, 0, vw, vh);
            drawAt(canvas, render, cx, cy, sc);
            canvas.restore();
            canvas.drawLine(sx, 0, sx, vh, divider);
            canvas.drawCircle(sx, vh / 2f, divider.getStrokeWidth() * 3f, knob);
            return;
        }
        float sy = split * vh;
        canvas.save();
        canvas.clipRect(0, 0, vw, sy);
        drawAt(canvas, original, cx, cy, sc);
        canvas.restore();
        canvas.save();
        canvas.clipRect(0, sy, vw, vh);
        drawAt(canvas, render, cx, cy, sc);
        canvas.restore();
        canvas.drawLine(0, sy, vw, sy, divider);
        canvas.drawCircle(vw / 2f, sy, divider.getStrokeWidth() * 3f, knob);
    }

    private void drawAt(Canvas canvas, Bitmap b, float cx, float cy, float sc) {
        canvas.save();
        canvas.translate(cx, cy);
        canvas.scale(sc, sc);
        canvas.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() / 2f, paint);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (render == null) return true;
        tapDetector.onTouchEvent(e);
        if (zoomEnabled) scaleDetector.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = downX = e.getX();
                lastY = downY = e.getY();
                draggingSplit = false;
                /* a split waits for a sideways drag, so the page can still scroll */
                if (getParent() != null)
                    getParent().requestDisallowInterceptTouchEvent(mode == MODE_HOLD || zoom > 1.001f);
                if (mode == MODE_HOLD && original != null && !original.isRecycled()) setHolding(true);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (mode == MODE_HOLD) setHolding(false);
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (e.getPointerCount() > 1) { lastX = e.getX(); lastY = e.getY(); return true; }
                if (mode != MODE_HOLD && original != null && !original.isRecycled() && zoom <= 1.001f) {
                    float dx = e.getX() - downX, dy = e.getY() - downY;
                    float along = mode == MODE_SIDE ? dx : dy;
                    float across = mode == MODE_SIDE ? dy : dx;
                    if (!draggingSplit && Math.abs(along) > touchSlop
                            && Math.abs(along) > Math.abs(across)) {
                        draggingSplit = true;
                        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (draggingSplit) {
                        float vw = Math.max(1, getWidth()), vh = Math.max(1, getHeight());
                        split = mode == MODE_SIDE
                                ? clampf(e.getX() / vw, 0.10f, 0.90f)
                                : clampf(e.getY() / vh, 0.10f, 0.90f);
                        invalidate();
                    }
                } else if (zoom > 1.001f) {
                    panX += e.getX() - lastX;
                    panY += e.getY() - lastY;
                    clampPan();
                    invalidate();
                }
                lastX = e.getX();
                lastY = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (holding) setHolding(false);
                draggingSplit = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return true;
        }
    }
}
