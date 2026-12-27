package app.zwergentakt;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Quellenprüfung und Statistik für die Rückmeldung. */
public class Q {
    private static int errors;

    private static void ok(boolean b, String s) {
        if (!b) errors++;
        System.out.println((b ? "ok   " : "FEHLER ") + s);
    }

    private static String page(int blocks, int from, String extra) {
        StringBuilder b = new StringBuilder("<html><head><script>var t=" + System.nanoTime() + ";</script></head><nav>Menü " + System.nanoTime() + "</nav>" + extra);
        for (int i = from; i < from + blocks; i++) b.append("<p>Absatz ").append(i).append(" mit <b>genug</b> Text, damit er als Absatz mitzählt.</p>\n");
        return b.append("</html>").toString();
    }

    private static String mark(String s) {
        return SourceMark.of(s.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static void calm() {
        List<Event> l = new ArrayList<>();
        String[] ways = {"Tragen, Singen", "Tragen", "Tragen, Musik", "Schnuller"};
        boolean[] helped = {true, true, false, true};
        for (int i = 0; i < ways.length; i++) {
            Event e = new Event();
            Calm.set(e, ways[i], helped[i]);
            l.add(e);
        }
        Event note = new Event();
        note.type = Event.NOTE;
        note.text = "Tragen";
        l.add(note);
        List<Calm.Way> r = Calm.rank(l);
        ok(r.size() == 4 && r.get(3).name.equals("Musik") && r.stream().anyMatch(w -> w.name.equals("Tragen") && w.helped == 2 && w.tried == 3), "Weinen gezählt");
        ok(l.get(0).name().equals("Weinen") && note.name().equals("Notiz") && Calm.ways(l.get(0)).equals("Tragen, Singen"), "Weinen erkannt");
    }

    private static void phases() {
        long m = SleepMath.MIN;
        for (double age : new double[] {-1, 0, 2.9, 3, 7, 18, 40, 100}) for (boolean night : new boolean[] {true, false}) {
            Phases p = new Phases(age, night);
            ok(p.cycle >= 55 * m && p.cycle <= 79 * m && p.from > 0 && p.to > p.from && p.to < p.cycle, "Zyklus " + age);
            long deep = 0, wrong = 0;
            for (long t = 0; t < 600 * m; t += m) {
                if (p.deep(t)) deep += m;
                if (p.next(t) <= t || p.deep(p.next(t)) == p.deep(t)) wrong++;
            }
            ok(wrong == 0, "Wechsel " + age);
            ok(Math.abs(deep - p.deepIn(600 * m)) < 15 * m, "Summe " + age);
            ok(p.deepIn(0) == 0 && !p.deep(0) && p.known(0) && !p.known(3 * p.cycle), "Anfang und Ende " + age);
        }
        Phases p = new Phases(6, true);
        ok(p.cycle == 56 * m && Math.abs((p.to - p.from) / (double) p.cycle - .33) < .001, "Werte der Studie");
    }

    /** Nachts um halb eins läuft noch der Tag davor, auch wenn das Kind länger schläft als sonst. */
    private static void midnight(ZoneId z) {
        LocalDate fri = LocalDate.of(2026, 12, 25), sat = fri.plusDays(1);
        SleepMath.Settings s = new SleepMath.Settings();
        s.birthDay = fri.minusMonths(7).toEpochDay();
        List<SleepMath.Sleep> l = new ArrayList<>();
        ok(Stats.today(l, s, SleepMath.at(sat, 26, z), z).equals(fri) && Stats.today(l, s, SleepMath.at(sat, 600, z), z).equals(sat), "Tag ohne Schlaf");
        SleepMath.Sleep n = new SleepMath.Sleep(SleepMath.at(fri, 1210, z), 0);
        l.add(n);
        ok(Stats.today(l, s, SleepMath.at(sat, 26, z), z).equals(fri) && Stats.today(l, s, SleepMath.at(sat, 500, z), z).equals(fri), "laufende Nacht");
        n.end = SleepMath.at(sat, 420, z);
        ok(Stats.today(l, s, SleepMath.at(sat, 430, z), z).equals(sat), "aufgewacht");
        List<Stats.Day> d = Stats.days(l, s, SleepMath.at(sat, 430, z), z, sat, 2);
        ok(d.get(0).night == 650 * SleepMath.MIN && d.get(1).night == 0 && d.get(0).deep > 0, "Nacht in einem Stück");
    }

    private static void duty() throws Exception {
        long mon = LocalDate.of(2026, 12, 21).toEpochDay();
        Duty d = new Duty();
        ok(!d.on() && d.text().isEmpty(), "kein Plan");
        d.set(java.util.Arrays.asList("Anna", "Ben"), mon);
        ok(d.who(mon).equals("Anna") && d.who(mon + 1).equals("Ben") && d.who(mon - 1).equals("Ben"), "abwechselnd");
        d.swap(mon + 1, mon);
        ok(d.who(mon + 1).equals("Anna") && d.swapped(mon + 1) && d.who(mon + 2).equals("Anna"), "nur eine Nacht getauscht");
        Duty c = new Duty();
        c.read(d.text());
        ok(c.text().equals(d.text()) && c.who(mon + 1).equals("Anna"), "gespeichert " + d.text());
        c.swap(mon + 1, mon);
        ok(!c.swapped(mon + 1), "zurückgetauscht");
        c.weekly = true;
        c.week[5] = 0;
        c.week[6] = 0;
        ok(c.who(mon + 5).equals("Anna") && c.who(mon + 6).equals("Anna") && c.who(mon + 8).equals("Ben"), "nach Wochentag");
        c.read("");
        ok(!c.on(), "gelöscht");
        ZoneId z = ZoneId.of("Europe/Berlin");
        ok(Duty.night(SleepMath.at(LocalDate.ofEpochDay(mon), 180, z), z) == mon - 1 && Duty.night(SleepMath.at(LocalDate.ofEpochDay(mon), 1200, z), z) == mon, "Nacht bis Mittag");
    }

    /** Einträge ohne Menge. */
    private static void plain(SleepMath.Settings s, LocalDate today, ZoneId z) {
        List<Event> l = new ArrayList<>();
        long noon = SleepMath.at(today, 720, z);
        for (int type : new int[] {Event.BOTTLE, Event.DIAPER, Event.FOOD}) {
            Event e = new Event();
            e.type = type;
            e.at = noon;
            l.add(e);
        }
        ok(l.get(0).name().equals("Trinken") && l.get(0).detail().isEmpty() && l.get(2).detail().isEmpty(), "Namen ohne Angaben");
        ok(Feeding.ml(l, z).isEmpty() && Feeding.of(l, s, noon + SleepMath.MIN, z).last == noon, "zählt als Mahlzeit, nicht als Menge");
        String over = String.join("|", Digest.handover(new ArrayList<>(), l, z));
        ok(over.equals("1 Mal getrunken, zuletzt um 12:00|1 Windel, zuletzt um 12:00|12:00 Beikost"), over);
    }

    public static void main(String[] x) throws Exception {
        String a = mark(page(20, 0, ""));
        ok(!SourceMark.changed(a, mark(page(20, 0, "<p>Heute ist Donnerstag und das ist eine kurze Meldung am Rand der Seite.</p>"))), "kleine Meldung zählt nicht");
        ok(SourceMark.changed(a, mark(page(20, 6, ""))), "anderer Text zählt");
        ok(SourceMark.changed(mark("%PDF-1 a"), mark("%PDF-1 b")) && !SourceMark.changed(mark("%PDF-1 a"), mark("%PDF-1 a")), "PDF");
        String law = "<p>Die Geburt eines Kindes muss dem Standesamt binnen %s angezeigt werden.</p>";
        ok(SourceMark.changed(SourceMark.exact(page(20, 0, law.replace("%s", "einer Woche")).getBytes()), SourceMark.exact(page(20, 0, law.replace("%s", "zwei Wochen")).getBytes())), "Gesetz: jede Frist zählt");
        ok(!SourceMark.changed(SourceMark.exact(page(20, 0, law).getBytes()), SourceMark.exact(page(20, 0, law).getBytes())), "Gesetz unverändert");
        ok(SourceMark.changed(a, "gone") && SourceMark.changed(mark("%PDF-1 a"), a), "entfernt oder ersetzt");
        ok(!SourceMark.changed("", a) && !SourceMark.changed(a, mark("<html></html>")), "erste oder leere Antwort");
        String p = "Kinder-RL_[0-9A-Za-z_-]+\\.pdf";
        String one = SourceMark.of("<a href='/downloads/1/Kinder-RL_2026-06-18.pdf'>".getBytes(), p), two = SourceMark.of("<a href='/downloads/2/Kinder-RL_2026-11-01.pdf'>".getBytes(), p);
        ok(SourceMark.changed(one, two) && !SourceMark.changed(one, one), "neue Fassung der Richtlinie");

        ZoneId z = ZoneId.of("Europe/Berlin");
        LocalDate today = LocalDate.of(2026, 12, 20);
        SleepMath.Settings s = new SleepMath.Settings();
        s.birthDay = today.minusMonths(7).toEpochDay();
        List<SleepMath.Sleep> l = new ArrayList<>();
        for (int i = 14; i >= 1; i--) {
            LocalDate d = today.minusDays(i);
            for (int[] n : new int[][] {{560, 620}, {790, 870}, {1040, 1075}}) l.add(new SleepMath.Sleep(SleepMath.at(d, n[0], z), SleepMath.at(d, n[1], z)));
            l.add(new SleepMath.Sleep(SleepMath.at(d, 1220, z), SleepMath.at(d.plusDays(1), 390, z)));
        }
        List<Event> e = new ArrayList<>();
        Event sick = new Event();
        sick.type = Event.SICK;
        sick.at = SleepMath.at(today, 0, z);
        sick.text = "Fieber";
        e.add(sick);
        String t = Usage.text(l, e, 0, s, true, SleepMath.at(today, 600, z), z);
        System.out.println(t);
        ok(!t.contains("Fieber") && t.contains("6 bis 11 Monate") && t.contains("Genauigkeit: im Mittel"), "Statistik");
        ok(Usage.text(new ArrayList<>(), new ArrayList<>(), 0, null, false, 0, z).contains("zu wenig"), "leer");
        plain(s, today, z);
        calm();
        duty();
        phases();
        midnight(z);
        System.out.println("Fehler: " + errors);
    }
}
