package android.graphics.drawable;

import android.content.Context;
import android.graphics.Bitmap;

public final class Icon {
    public static Icon createWithResource(Context c, int id) {
        return new Icon();
    }

    public static Icon createWithAdaptiveBitmap(Bitmap b) {
        return new Icon();
    }
}
