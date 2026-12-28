package android.content;

public class ClipboardManager {
    public void setPrimaryClip(ClipData c) {
        web.Js.copy(c.getItemAt(0).getText().toString());
    }
}
