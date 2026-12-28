package app.zwergentakt;

/** Texterkennung mit Tesseract, hier als WebAssembly. Alles bleibt auf dem Gerät. */
final class Ocr {
    static final int BLOCKS = 3, SPARSE = 11;

    private Ocr() {}

    static byte[] read(byte[] model, byte[] gray, int w, int h, int mode) {
        return web.Js.ocr(model, gray, w, h, mode);
    }
}
