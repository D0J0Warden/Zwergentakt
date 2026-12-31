package app.zwergentakt;
import java.util.*;
import android.content.*;
import org.json.*;
/** Private Termine: Sie verlassen das Handy nicht, auch nicht nach dem Umschalten. */
class Secrets {
    static int bad;
    static void ok(boolean b, String s) { if (!b) { bad++; System.out.println("FEHLER " + s); } }
    static Context last;
    static Store fresh() { return new Store(last = new Context(new SharedPreferences())); }
    static Appointment date(Store s, String title) { for (Appointment t : s.appointments) if (t.title.equals(title)) return t; return null; }
    static Thing thing(Store s, String title) { for (Thing t : s.things) if (t.title.equals(title)) return t; return null; }
    static Appointment make(String title, long at) { Appointment t = new Appointment(); t.title = title; t.at = at; return t; }
    static Thing family(String title, long at) { Thing t = new Thing(); t.kind = Thing.DATE; t.title = title; t.at = at; Dates.details(t, Collections.singleton(120), false, "geheimer Ort"); return t; }
    static void both(Store a, Store b) throws Exception { for (int i = 0; i < 2; i++) { b.merge(a.share()); b.save(); a.merge(b.share()); a.save(); } }
    public static void main(String[] x) throws Exception {
        long now = System.currentTimeMillis(), soon = now + 3 * SleepMath.DAY;
        Store a = fresh(); Context ca = last;
        Store b = fresh(); Context cb = last;
        Appointment open = make("Zahnarzt", soon), own = make("Beratung", soon);
        own.secret = true; own.note = "geheime Notiz";
        a.appointments.add(open); a.appointments.add(own);
        Thing fam = family("Elternzeit", soon), sec = family("Ringkauf", soon);
        sec.secret = true;
        a.things.add(fam); a.things.add(sec);
        a.save();
        String out = a.share();
        ok(out.contains("Zahnarzt") && out.contains("Elternzeit"), "Offenes geht mit");
        ok(!out.contains("Beratung") && !out.contains("geheime Notiz") && !out.contains("Ringkauf") && !out.contains("secret"), "Privates bleibt hier");
        ok(!out.contains(own.id) && !out.contains(sec.id), "auch die Kennung bleibt hier");
        ok(!a.mods().containsKey(own.id) && !a.part(new HashSet<>(Arrays.asList(own.id, sec.id, open.id))).contains("Beratung"), "auch beim Abgleich ohne Datei");
        Store again = new Store(ca, 0);
        ok(date(again, "Beratung").secret && thing(again, "Ringkauf").secret && !date(again, "Zahnarzt").secret && !thing(again, "Elternzeit").secret, "nach dem Neustart");
        both(a, b);
        ok(date(b, "Beratung") == null && thing(b, "Ringkauf") == null && date(b, "Zahnarzt") != null, "das andere Handy");
        ok(date(a, "Beratung") != null && thing(a, "Ringkauf") != null, "hier noch da");
        ok(a.sum().equals(b.sum()), "beide gelten als gleich");
        // Nachträglich privat
        date(a, "Zahnarzt").secret = true; thing(a, "Elternzeit").secret = true; a.save();
        ok(!a.share().contains("\"Zahnarzt\"") && !a.share().contains("Elternzeit"), "umgeschaltet, nicht mehr dabei");
        // Das andere Handy ändert in derselben Zeit noch etwas.
        Appointment late = date(b, "Zahnarzt"); late.note = "Karte mitnehmen"; late.mod += 5000; b.save(); late.mod += 5000; 
        both(a, b);
        ok(date(b, "Zahnarzt") == null && thing(b, "Elternzeit") == null, "drüben weg");
        ok(date(a, "Zahnarzt") != null && date(a, "Zahnarzt").secret && date(a, "Zahnarzt").note.isEmpty(), "hier unverändert");
        String one = a.share(); both(a, b);
        ok(one.equals(a.share()) && a.share().equals(b.share()), "kein Hin und Her");
        // Ändern im privaten Zustand, dann wieder offen
        date(a, "Zahnarzt").note = "Zimmer 3"; a.save(); both(a, b);
        ok(date(b, "Zahnarzt") == null, "bleibt privat");
        date(a, "Zahnarzt").secret = false; thing(a, "Ringkauf").secret = false; a.save(); both(a, b);
        ok(date(b, "Zahnarzt") != null && date(b, "Zahnarzt").note.equals("Zimmer 3") && thing(b, "Ringkauf") != null, "wieder für alle");
        ok(date(a, "Zahnarzt") != null, "und hier auch");
        // Löschen eines privaten hinterlässt nichts
        String id = date(a, "Beratung").id;
        a.appointments.remove(date(a, "Beratung")); a.save();
        ok(!a.share().contains(id), "gelöscht ohne Spur");
        both(a, b);
        // Sicherung
        date(a, "Zahnarzt").secret = true; a.save();
        Store c = fresh(); c.restore(a.backup()); c.save();
        ok(date(c, "Zahnarzt") != null && date(c, "Zahnarzt").secret, "Sicherung behält privat");
        // Anzeige
        Appointment old = make("Gericht", now - 8 * 60 * SleepMath.MIN), fresh = make("Gericht", now - 2 * 60 * SleepMath.MIN), done = make("Gericht", now - 1), week = make("Kurs", now - 9 * SleepMath.DAY);
        for (Appointment t : new Appointment[] {old, fresh, done, week}) t.secret = true;
        Dates.done(done, true); week.repeat = 2;
        ok(Dates.veiled(old, now) && !Dates.veiled(fresh, now) && Dates.veiled(done, now) && !Dates.veiled(week, now), "anonym erst danach");
        old.secret = false; ok(!Dates.veiled(old, now), "offene nie");
        Store d = fresh(); done.note = "Saal 4"; d.appointments.add(done);
        Thing dt = family("Notar", now - 9 * 60 * SleepMath.MIN); dt.secret = true; dt.text = "Papa"; Dates.done(dt, true); d.things.add(dt); d.save();
        for (Dates.Row r : After.kid(d, "Mia")) ok(r.title.equals("Privater Termin") && r.below.isEmpty(), "Archiv Kind " + r.title);
        for (Dates.Row r : After.home(d)) ok(r.title.equals("Privater Termin") && r.below.isEmpty(), "Archiv Familie " + r.title);
        ok(After.kid(d, "Mia").size() == 1 && After.home(d).size() == 1, "beide im Archiv");
        java.time.ZoneId z = java.time.ZoneId.systemDefault(); long day = java.time.LocalDate.now().toEpochDay();
        d.appointments.add(make("Zoo", soon)); Appointment hid = make("Anwalt", soon); hid.secret = true; hid.note = "Akte"; d.appointments.add(hid); d.save();
        List<Dates.Row> rows = Dates.span(d, "Mia", day - 2, day + 5, z); rows.addAll(Dates.span(d, null, day - 2, day + 5, z)); Dates.sort(rows, z);
        boolean seen = false; for (Dates.Row r : rows) seen |= r.title.equals("Anwalt");
        ok(seen, "Künftiges zeigt das eigene Handy ganz");
        String csv = Agenda.csv(Agenda.lines(rows, new ArrayList<>(), day - 2, day + 5, true, z));
        ok(csv.contains("Zoo") && csv.contains("Privater Termin") && !csv.contains("Anwalt") && !csv.contains("Akte") && !csv.contains("Notar") && !csv.contains("Papa") && !csv.contains("Gericht"), "Kalender als Tabelle " + csv);
        String all = Csv.write(d.sleeps, d.events, Dates.veil(d.appointments), d.settings, z);
        ok(all.contains("Zoo") && all.contains("Privater Termin") && !all.contains("Anwalt") && !all.contains("Akte"), "Tabelle");
        ok(Dates.rings(dt, d.things, "Mama", Role.PARENT), "erinnert dieses Handy");
        System.out.println("Fehler: " + bad);
    }
}
