package app.zwergentakt;

/** Texterkennung mit Tesseract, ganz auf dem Handy. Der Quellcode der Brücke liegt in native/. */
final class Ocr {
    /** Textblöcke suchen oder verstreute Wörter, so heißen die Verfahren in Tesseract. */
    static final int BLOCKS = 3, SPARSE = 11;

    static {
        System.loadLibrary("ocr");
    }

    private Ocr() {}

    /**
     * @param model Inhalt der Sprachdatei
     * @param gray  je Bildpunkt ein Byte, 0 ist schwarz
     * @return Wörter für PassReader.words, null bei einem Fehler
     */
    static native byte[] read(byte[] model, byte[] gray, int w, int h, int mode);
}
