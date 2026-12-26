package app.lichtblick.schlummerzeit;

/** Einträge mit einem einzigen Tipp, für die App, das Widget, Sticker und Benachrichtigungen. */
final class Quick {
    private Quick() {}

    /** Ein Schlaf, der jetzt beginnt. Merkt sich, was dabei in der App spielt. */
    static SleepMath.Sleep sleep(long now) {
        SleepMath.Sleep s = new SleepMath.Sleep(now, 0);
        if (SoundService.playing != SoundService.NONE) s.sound = SoundService.name();
        return s;
    }

    static Event last(Store s, int type) {
        for (int i = s.events.size() - 1; i >= 0; i--) if (s.events.get(i).type == type) return s.events.get(i);
        return null;
    }

    private static Event add(Store s, int type, double value, String text) {
        Event e = new Event();
        e.type = type;
        e.at = System.currentTimeMillis();
        e.value = value;
        e.text = text;
        s.events.add(e);
        return e;
    }

    /** Nur dass etwas war, ohne Menge oder andere Angaben. */
    static Event plain(Store s, int type) {
        return add(s, type, 0, "");
    }

    /** Die letzte Flasche mit Menge, möglichst keine aus dem Vorrat: Deren Menge richtet sich nach dem Beutel. */
    static Event lastBottle(Store s) {
        Event stored = null;
        for (int i = s.events.size() - 1; i >= 0; i--) {
            Event e = s.events.get(i);
            if (e.type != Event.BOTTLE || e.value == 0) continue;
            if (!e.text.contains(Pantry.BREAST)) return e;
            if (stored == null) stored = e;
        }
        return stored;
    }

    /** Wie die letzte Flasche; null, wenn es noch keine gab. */
    static Event bottle(Store s) {
        Event before = lastBottle(s);
        return before == null ? null : add(s, Event.BOTTLE, before.value, before.text.contains(Pantry.BREAST) ? before.text : "");
    }

    static Event diaper(Store s, boolean full) {
        return add(s, Event.DIAPER, 0, Event.CHOICES[Event.DIAPER][full ? 1 : 0]);
    }

    /** Dasselbe Medikament noch einmal, mit derselben Erinnerung. */
    static Event medicine(Store s, String id) {
        for (Event e : s.events) {
            if (!e.id.equals(id) || e.type != Event.MEDICINE) continue;
            Event n = add(s, Event.MEDICINE, 0, e.text);
            n.again = e.again;
            n.loud = e.loud;
            return n;
        }
        return null;
    }

    // ---------------------------------------------------------------- Stilluhr

    /** Vorschlag: die andere Seite als beim letzten Mal zuletzt. */
    static boolean nextIsRight(Store s) {
        Event e = last(s, Event.NURSING);
        if (e == null) return false;
        return !(e.text.lastIndexOf("rechts") > e.text.lastIndexOf("links"));
    }

    static void nurse(Store s, boolean right, long now) {
        s.nurseStart = now;
        s.nurseSince = now;
        s.nurseLeft = 0;
        s.nurseRight = 0;
        s.nurseIsRight = right;
    }

    static long left(Store s, long now) {
        return s.nurseLeft + (s.nurseSince != 0 && !s.nurseIsRight ? now - s.nurseSince : 0);
    }

    static long right(Store s, long now) {
        return s.nurseRight + (s.nurseSince != 0 && s.nurseIsRight ? now - s.nurseSince : 0);
    }

    static void pause(Store s, long now) {
        s.nurseLeft = left(s, now);
        s.nurseRight = right(s, now);
        s.nurseSince = s.nurseSince == 0 ? now : 0;
    }

    static void swap(Store s, long now) {
        s.nurseLeft = left(s, now);
        s.nurseRight = right(s, now);
        s.nurseSince = now;
        s.nurseIsRight = !s.nurseIsRight;
    }

    /** Beendet die Uhr. null, wenn weniger als eine Minute gestillt wurde. */
    static Event finish(Store s, long now) {
        long l = Math.round(left(s, now) / (double) SleepMath.MIN), r = Math.round(right(s, now) / (double) SleepMath.MIN);
        long start = s.nurseStart;
        boolean right = s.nurseIsRight;
        s.nurseStart = 0;
        s.nurseSince = 0;
        s.nurseLeft = 0;
        s.nurseRight = 0;
        if (l + r == 0) return null;
        // Die zuletzt gestillte Seite steht hinten, daraus ergibt sich der nächste Vorschlag.
        String a = "links " + l + " Min", b = "rechts " + r + " Min";
        Event e = add(s, Event.NURSING, Math.min(120, l + r), r == 0 ? "links" : l == 0 ? "rechts" : right ? a + ", " + b : b + ", " + a);
        e.at = start;
        return e;
    }
}
