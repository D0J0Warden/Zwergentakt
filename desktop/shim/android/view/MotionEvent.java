package android.view;

/** Eine Berührung mit Finger oder Maus, Lage in der Ansicht. */
public final class MotionEvent {
    public static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MOVE = 2, ACTION_CANCEL = 3;
    private final int action;
    private final float x, y;

    MotionEvent(int action, float x, float y) {
        this.action = action;
        this.x = x;
        this.y = y;
    }

    public int getAction() {
        return action;
    }

    public int getActionMasked() {
        return action;
    }

    public int getPointerCount() {
        return 1;
    }

    public float getX() {
        return x;
    }

    public float getY() {
        return y;
    }
}
