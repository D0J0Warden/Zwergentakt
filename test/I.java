package app.lichtblick.schlummerzeit;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDateTime;
import java.time.ZoneId;

/** Krankheit: Tage, Zusammenfassung, Abgleich. */
public class I {
    private static int errors;

    private static void ok(boolean b, String s) {
        if (!b) errors++;
        System.out.println((b ? "ok   " : "FEHLER ") + s);
    }

    private static Store store() throws Exception {
        return new Store(new Context(new SharedPreferences()));
    }

    public static void main(String[] x) throws Exception {
        ZoneId z = ZoneId.of("Europe/Berlin");
        long start = LocalDateTime.of(2026, 12, 20, 0, 0).atZone(z).toInstant().toEpochMilli(), day = SleepMath.DAY;
        Event e = new Event();
        e.type = Event.SICK;
        e.at = start;
        ok(e.days(start + 1000, z) == 1 && e.days(start + 2 * day + 5000, z) == 3, "laufende Tage");
        e.end = start + 2 * day;
        ok(e.days(0, z) == 2, "Ende um Mitternacht: 2 Tage");
        e.end = start + 2 * day + 3_600_000;
        ok(e.days(0, z) == 3, "Ende am dritten Tag");
        e.end = 0;
        e.text = "Fieber, Husten";
        e.value = 38.9;
        e.note = "Viel trinken";
        ok(e.detail().equals("Fieber, Husten, höchstens 38,9 °C. Maßnahmen: Viel trinken"), e.detail());
        Store a = store(), b = store();
        a.events.add(e);
        a.save();
        b.merge(a.share());
        ok(b.sickNow() != null && b.sickNow().note.equals("Viel trinken") && b.sickNow().value == 38.9, "abgeglichen");
        // Eine ältere App schreibt den Eintrag ohne Maßnahmen zurück.
        String old = a.share().replace("\"note\":\"Viel trinken\",", "").replace(",\"note\":\"Viel trinken\"", "");
        ok(!old.contains("Viel trinken"), "ältere Fassung");
        a.merge(old);
        ok(a.sickNow().note.equals("Viel trinken"), "Maßnahmen bleiben erhalten");
        a.measured(38, start + day);
        ok(a.sickNow().value == 38.9, "niedrigere Messung ändert nichts");
        a.measured(39.4, start + day);
        ok(a.sickNow().value == 39.4, "höhere Messung zählt");
        System.out.println("Fehler: " + errors);
    }
}
