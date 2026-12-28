package android.hardware.camera2;

/** Eine steuerbare LED gibt es im Browser nicht. */
public class CameraManager {
    public static class TorchCallback {
        public void onTorchModeChanged(String id, boolean on) {}

        public void onTorchModeUnavailable(String id) {}
    }

    public String[] getCameraIdList() throws CameraAccessException {
        return new String[0];
    }

    public CameraCharacteristics getCameraCharacteristics(String id) throws CameraAccessException {
        return null;
    }

    public void setTorchMode(String id, boolean on) throws CameraAccessException {}

    public void turnOnTorchWithStrengthLevel(String id, int level) throws CameraAccessException {}

    public void registerTorchCallback(TorchCallback c, android.os.Handler h) {}

    public void unregisterTorchCallback(TorchCallback c) {}
}
