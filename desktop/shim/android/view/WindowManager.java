package android.view;

public interface WindowManager {
    class LayoutParams {
        public static final int FLAG_KEEP_SCREEN_ON = 128, FLAG_SECURE = 8192, FLAG_SHOW_WHEN_LOCKED = 524288, FLAG_TURN_SCREEN_ON = 2097152, FLAG_DISMISS_KEYGUARD = 4194304, FLAG_NOT_TOUCHABLE = 16, FLAG_FULLSCREEN = 1024;
        public static final int SOFT_INPUT_STATE_VISIBLE = 4, SOFT_INPUT_STATE_ALWAYS_VISIBLE = 5, SOFT_INPUT_ADJUST_RESIZE = 16, SOFT_INPUT_ADJUST_PAN = 32, SOFT_INPUT_STATE_HIDDEN = 2, SOFT_INPUT_STATE_ALWAYS_HIDDEN = 3;
        public static final float BRIGHTNESS_OVERRIDE_NONE = -1;
        public static final int LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES = 1;
        public float screenBrightness = -1;
        public int flags, layoutInDisplayCutoutMode;
    }
}
