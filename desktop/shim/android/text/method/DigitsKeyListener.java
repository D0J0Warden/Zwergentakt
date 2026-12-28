package android.text.method;

public class DigitsKeyListener implements KeyListener {
    public static DigitsKeyListener getInstance(String digits) {
        return new DigitsKeyListener();
    }
}
