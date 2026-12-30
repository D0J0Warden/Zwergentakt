package android.view;

public interface ViewParent {
    /** Im Browser entscheidet das die Ansicht selbst. */
    default void requestDisallowInterceptTouchEvent(boolean no) {}
}
