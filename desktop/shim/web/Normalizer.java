package web;

public final class Normalizer {
    public enum Form {
        NFC
    }

    private Normalizer() {}

    public static String normalize(String s, Form f) {
        return Js.nfc(s);
    }
}
