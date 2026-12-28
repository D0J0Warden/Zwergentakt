package android.nfc;

import android.app.Activity;
import android.content.Context;

/** Browser haben kein NFC. */
public final class NfcAdapter {
    public static final int FLAG_READER_NFC_A = 1, FLAG_READER_NFC_B = 2, FLAG_READER_NFC_F = 4, FLAG_READER_NFC_V = 8, FLAG_READER_NO_PLATFORM_SOUNDS = 256, FLAG_READER_SKIP_NDEF_CHECK = 128;

    public interface ReaderCallback {
        void onTagDiscovered(Tag t);
    }

    private NfcAdapter() {}

    public static NfcAdapter getDefaultAdapter(Context c) {
        return null;
    }

    public boolean isEnabled() {
        return false;
    }

    public void enableReaderMode(Activity a, ReaderCallback c, int flags, android.os.Bundle b) {}

    public void disableReaderMode(Activity a) {}
}
