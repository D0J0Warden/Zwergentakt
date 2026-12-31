package app.zwergentakt;

/** Was jeder Eintrag für den Abgleich zwischen mehreren Handys braucht. */
class Item {
    /** Gleich auf allen Handys. */
    String id = "";
    /** Letzte Änderung. Beim Abgleich gewinnt die neuere. */
    long mod;
    /** Wer den Eintrag angelegt hat, leer ohne gemeinsames Profil. */
    String by = "";
    /** Nur auf diesem Handy, also in keiner gemeinsamen Datei und bei keiner Übergabe. Gibt es bei Terminen. */
    boolean secret;
}
