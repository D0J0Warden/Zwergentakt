package android.view.inputmethod;

public final class InputMethodManager {
    public static final int SHOW_IMPLICIT = 1;

    @org.teavm.jso.JSBody(script = "if (document.activeElement) document.activeElement.blur();")
    private static native void leave();

    public boolean hideSoftInputFromWindow(android.os.IBinder b, int flags) {
        leave();
        return true;
    }

    public boolean showSoftInput(android.view.View v, int flags) {
        return v.requestFocus();
    }
}
