package android.view;

import android.content.Context;

/** Doppeltippen und Schieben. */
public class GestureDetector {
    public interface OnGestureListener {
        boolean onScroll(MotionEvent a, MotionEvent b, float x, float y);

        boolean onDoubleTap(MotionEvent e);

        boolean onSingleTapConfirmed(MotionEvent e);

        boolean onDown(MotionEvent e);
    }

    public static class SimpleOnGestureListener implements OnGestureListener {
        @Override
        public boolean onScroll(MotionEvent a, MotionEvent b, float x, float y) {
            return false;
        }

        @Override
        public boolean onDoubleTap(MotionEvent e) {
            return false;
        }

        @Override
        public boolean onSingleTapConfirmed(MotionEvent e) {
            return false;
        }

        @Override
        public boolean onDown(MotionEvent e) {
            return true;
        }
    }

    private final OnGestureListener l;
    private MotionEvent first, last;
    private long tapped;

    public GestureDetector(Context c, OnGestureListener l) {
        this.l = l;
    }

    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            first = last = e;
            l.onDown(e);
        } else if (e.getAction() == MotionEvent.ACTION_MOVE && last != null) {
            l.onScroll(first, e, last.getX() - e.getX(), last.getY() - e.getY());
            last = e;
        } else if (e.getAction() == MotionEvent.ACTION_UP && first != null && Math.hypot(e.getX() - first.getX(), e.getY() - first.getY()) < 8) {
            long now = System.currentTimeMillis();
            if (now - tapped < 300) {
                tapped = 0;
                l.onDoubleTap(e);
            } else {
                tapped = now;
                l.onSingleTapConfirmed(e);
            }
        }
        return true;
    }
}
