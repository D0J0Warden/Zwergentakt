package app.zwergentakt;

import java.io.File;
import java.io.IOException;
import java.util.function.Consumer;

/** Im Browser nehmen MediaRecorder und die Spracherkennung den Ton getrennt auf, siehe Scribe. */
final class Tape {
    Tape(File file, boolean small, int millis, Consumer<short[]> heard, Runnable full) throws IOException {
        throw new IOException();
    }

    int peak() {
        return 0;
    }

    void pause(boolean on) {}

    boolean end() {
        return false;
    }
}
