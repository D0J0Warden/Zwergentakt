package android.media;

import java.io.IOException;
import java.io.InputStream;

/** Gedreht wird im Browser schon beim Laden. Das Aufnahmedatum liest er nicht, dann gilt der heutige Tag. */
public class ExifInterface {
    public static final String TAG_ORIENTATION = "Orientation", TAG_DATETIME = "DateTime", TAG_DATETIME_ORIGINAL = "DateTimeOriginal";
    private final String date;

    public ExifInterface(InputStream in) throws IOException {
        byte[] b = new byte[65536];
        int n = 0;
        for (int k; n < b.length && (k = in.read(b, n, b.length - n)) > 0; ) n += k;
        // Das Datum steht als „2026:12:28 07:30:00“ im Kopf, das erste genügt.
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(19|20)\\d\\d:[01]\\d:[0-3]\\d [0-2]\\d:[0-5]\\d:[0-5]\\d").matcher(new String(b, 0, n, "ISO-8859-1"));
        date = m.find() ? m.group() : null;
    }

    public String getAttribute(String tag) {
        return tag.equals(TAG_ORIENTATION) ? null : date;
    }

    public int getAttributeInt(String tag, int other) {
        return other;
    }
}
