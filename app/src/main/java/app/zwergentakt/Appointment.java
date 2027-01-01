package app.zwergentakt;

import java.util.ArrayList;
import java.util.List;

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
    /** Bis zum Ende, in Minuten nach der Uhr an der Wand, 0 = ohne Ende. Bei ganzen Tagen 1440 für jeden weiteren Tag. */
    int span;
    /** Den ganzen Tag. at ist dann die Zeit, von der aus erinnert wird. */
    boolean whole;
    /** Tage (epochDay), an denen ein wiederkehrender Termin ausfällt. */
    final java.util.TreeSet<Long> skips = new java.util.TreeSet<>();

    /** Höchstens ein Jahr am Stück und so viele ausgefallene Tage. */
    static final int LONGEST = 366 * 1440, SKIPS = 100;
    private static final String MORE = "\n⏱";
    /** So liest eine App vor 6.0.31 die neuen Wiederholungen: alle zwei Wochen als jede Woche, jährlich als einmalig. */
    private static final int[] OLD = {0, 1, 2, 3, 2, 0};

    /** Was Apps vor 6.0.31 nicht kennen, als Text. Sie lassen ihn stehen, ein eigenes Feld ließen sie weg, und die Datei ginge endlos hin und her. */
    String code() {
        List<String> l = new ArrayList<>();
        if (span > 0) l.add("e" + span);
        if (whole) l.add("d");
        if (repeat == Alarm.FORTNIGHT) l.add("w");
        if (repeat == Alarm.YEARLY) l.add("y");
        if (repeat > 0) for (long x : skips) l.add("x" + x);
        return String.join(",", l);
    }

    /** Übernimmt aus code(), was gültig ist. Die alte Nummer der Wiederholung steht schon in repeat. */
    void code(String code) {
        span = 0;
        whole = false;
        skips.clear();
        for (String s : code.split(",")) {
            if (s.equals("d")) whole = true;
            else if (s.equals("w") && repeat == OLD[Alarm.FORTNIGHT]) repeat = Alarm.FORTNIGHT;
            else if (s.equals("y") && repeat == OLD[Alarm.YEARLY]) repeat = Alarm.YEARLY;
            else if (s.matches("e\\d{1,6}")) span = Math.min(LONGEST, Integer.parseInt(s.substring(1)));
            else if (s.matches("x\\d{1,6}")) skips.add(Long.parseLong(s.substring(1)));
        }
        if (whole) span -= span % 1440;
        while (skips.size() > SKIPS) skips.pollFirst();
    }

    static int old(int repeat) {
        return OLD[repeat];
    }

    /** who und code() zusammen, wie sie in der Datei stehen. */
    String stored() {
        String c = code();
        return c.isEmpty() ? who : who + MORE + c;
    }

    void stored(String s) {
        int i = s.lastIndexOf(MORE);
        who = i < 0 ? s : s.substring(0, i);
        code(i < 0 ? "" : s.substring(i + MORE.length()));
    }

    /** Dauer, ganze Tage, Wiederholung und Ausfälle von einem anderen Termin. */
    void timing(Appointment from) {
        span = from.span;
        whole = from.whole;
        repeat = from.repeat;
        skips.clear();
        skips.addAll(from.skips);
    }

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
