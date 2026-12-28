package android.content.pm;

import android.content.Intent;

public class PackageManager {
    public static final String FEATURE_FINGERPRINT = "android.hardware.fingerprint";

    public static final int PERMISSION_GRANTED = 0, PERMISSION_DENIED = -1;
    public static final String FEATURE_CAMERA_ANY = "android.hardware.camera.any", FEATURE_CAMERA_FLASH = "android.hardware.camera.flash", FEATURE_NFC = "android.hardware.nfc";

    public static class NameNotFoundException extends Exception {}

    public PackageInfo getPackageInfo(String name, int flags) throws NameNotFoundException {
        if (!name.equals("app.zwergentakt")) throw new NameNotFoundException();
        return new PackageInfo();
    }

    public Intent getLaunchIntentForPackage(String name) {
        return null;
    }

    public boolean hasSystemFeature(String name) {
        return false;
    }
}
