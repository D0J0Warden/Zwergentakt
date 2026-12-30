package app.zwergentakt;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/** Ein Bild zum Vergrößern mit zwei Fingern oder doppeltem Tippen, damit sich Dokumente lesen lassen. */
final class ZoomView extends View {
    /** Wischen zur Seite, solange das Bild ganz zu sehen ist. */
    interface Turn {
        /** by = 1 weiter, -1 zurück. Liefert false, wenn dort nichts mehr kommt. */
        boolean turn(int by);
    }

    Turn turn;
    private float slip, downX, downY;
    private boolean side;

    private static final float MOST = 6;
    private final Bitmap image;
    private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
    private final ScaleGestureDetector pinch;
    private final GestureDetector move;
    /** 1 = ganz zu sehen. x und y verschieben die Mitte. */
    private float zoom = 1, x, y;

    ZoomView(Context c, Bitmap image) {
        super(c);
        this.image = image;
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                zoom(zoom * d.getScaleFactor(), d.getFocusX(), d.getFocusY());
                return true;
            }
        });
        move = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                x -= dx;
                y -= dy;
                limit();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                zoom(zoom > 1.1f ? 1 : 2.5f, e.getX(), e.getY());
                return true;
            }
        });
    }

    private float fit() {
        return Math.min(getWidth() / (float) image.getWidth(), getHeight() / (float) image.getHeight());
    }

    /** Die Stelle unter den Fingern bleibt stehen. */
    private void zoom(float to, float px, float py) {
        to = Math.max(1, Math.min(MOST, to));
        float cx = px - getWidth() / 2f, cy = py - getHeight() / 2f, by = to / zoom;
        x = cx - (cx - x) * by;
        y = cy - (cy - y) * by;
        zoom = to;
        limit();
    }

    /** Das Bild lässt sich nicht aus dem Rand schieben. */
    private void limit() {
        float s = fit() * zoom, w = Math.max(0, (image.getWidth() * s - getWidth()) / 2), h = Math.max(0, (image.getHeight() * s - getHeight()) / 2);
        x = Math.max(-w, Math.min(w, x));
        y = Math.max(-h, Math.min(h, y));
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        if (!pinch.isInProgress()) move.onTouchEvent(e);
        slip(e);
        return true;
    }

    private void slip(MotionEvent e) {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            downX = e.getX();
            downY = e.getY();
            side = turn != null && zoom < 1.05f;
        }
        if (e.getPointerCount() > 1 || zoom >= 1.05f) side = false;
        float dx = e.getX() - downX, dy = e.getY() - downY;
        boolean wide = side && Math.abs(dx) > 1.5f * Math.abs(dy);
        slip = wide && act == MotionEvent.ACTION_MOVE ? dx : 0;
        invalidate();
        if (act != MotionEvent.ACTION_UP || !wide || Math.abs(dx) < getWidth() * 0.2f) return;
        side = false;
        turn.turn((dx < 0 ? 1 : -1) * (getLayoutDirection() == LAYOUT_DIRECTION_RTL ? -1 : 1));
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = fit() * zoom;
        c.translate(getWidth() / 2f + x + slip, getHeight() / 2f + y);
        c.scale(s, s);
        c.drawBitmap(image, -image.getWidth() / 2f, -image.getHeight() / 2f, paint);
    }
}
