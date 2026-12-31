package app.zwergentakt;

/** Ein Termin, etwa für eine U-Untersuchung. Die Nummern bei cancelled stehen in gespeicherten Daten und bleiben fest. */
final class Appointment extends Item {
    static final int OTHER = 3;
    static final String[] BY = {"", "Praxis", "uns", "andere"};

    /** Name der U-Untersuchung oder ein eigener Titel. */
    String title = "";
    long at;
    String note = "";
    /** 0 = findet statt, sonst abgesagt durch BY[cancelled]. */
    int cancelled;
    /** Steht in who, wenn der Termin erledigt ist. Ein eigenes Feld ließen Apps vor 6.0 weg, und die Datei ginge endlos hin und her. */
    static final String DONE = "✓";
    /** Wer genau abgesagt hat oder warum, freiwillig. Ohne Absage leer oder DONE. */
    String who = "";
    /** Minuten vorher erinnern, -1 = nicht. Immer ein Wert aus Alarm.LEADS, denn Apps vor 3.4.1 stürzen bei anderen ab. */
    int remind = -1;
    /** Freie Zeiten in Minuten vorher wie „120,4320“. Leer, solange remind genügt. */
    String leads = "";
    boolean loud;
    /** Nummer aus Alarm.REPEATS. */
    int repeat;

    static boolean valid(int cancelled) {
        return cancelled >= 0 && cancelled < BY.length;
    }

    /** "Abgesagt durch …" oder leer. */
    String cancelText() {
        if (cancelled == 0) return "";
        if (cancelled == OTHER && !who.isEmpty()) return T.t("Abgesagt durch {0}", who);
        return T.t("Abgesagt durch {0}{1}", BY[cancelled], who.isEmpty() ? "" : " (" + who + ")");
    }
}
