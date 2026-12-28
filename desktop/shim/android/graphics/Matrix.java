package android.graphics;

/** Nur Drehen und Vergrößern, mehr braucht die App nicht. */
public class Matrix {
    float scale = 1, turn;

    public boolean postScale(float x, float y) {
        scale *= x;
        return true;
    }

    public boolean postRotate(float degrees) {
        turn += degrees;
        return true;
    }

    public void setRotate(float degrees) {
        scale = 1;
        turn = degrees;
    }
}
