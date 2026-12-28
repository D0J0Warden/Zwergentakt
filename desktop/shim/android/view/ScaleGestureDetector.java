package android.view;

import android.content.Context;

/** Vergrößern mit zwei Fingern fehlt im Browser, dafür gibt es Doppeltippen. */
public class ScaleGestureDetector {
    public interface OnScaleGestureListener {
        boolean onScale(ScaleGestureDetector d);
    }

    public static class SimpleOnScaleGestureListener implements OnScaleGestureListener {
        @Override
        public boolean onScale(ScaleGestureDetector d) {
            return false;
        }
    }

    public ScaleGestureDetector(Context c, OnScaleGestureListener l) {}

    public boolean onTouchEvent(MotionEvent e) {
        return true;
    }

    public boolean isInProgress() {
        return false;
    }

    public float getFocusX() {
        return 0;
    }

    public float getFocusY() {
        return 0;
    }

    public float getScaleFactor() {
        return 1;
    }
}
