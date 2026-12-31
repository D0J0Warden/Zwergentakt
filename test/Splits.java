package app.zwergentakt;

import java.time.LocalDate;
import java.util.*;

/** Aufteilen von Gesprochenem und Fotografiertem. */
public class Splits {
    static int bad;
    static final LocalDate TODAY = LocalDate.of(2026, 12, 29), MONDAY = LocalDate.of(2027, 1, 4);

    static void is(String name, String got, String want) {
        boolean ok = got.equals(want);
        if (!ok) bad++;
        System.out.println(ok ? "ok " + name : "FEHLER " + name + "\n  ist  " + got.replace("\n", "/") + "\n  soll " + want.replace("\n", "/"));
    }

    static String run(int kind, String s, LocalDate monday, String... known) {
        StringBuilder b = new StringBuilder();
        for (Split.Part p : Split.parts(s, kind, TODAY, monday, Arrays.asList(known))) {
            b.append(b.length() == 0 ? "" : " | ").append(p.day == Split.NONE ? "?" : kind == Split.SCHOOL ? p.day + "" : LocalDate.ofEpochDay(p.day).toString().substring(5)).append(kind == Split.EXAM || kind == Split.CLOSED ? "x" + p.type : "").append(" ").append(p.text);
            if (!p.more.isEmpty()) b.append(" {").append(p.more).append("}");
        }
        return b.toString().replace("\n", "/");
    }

    static PassReader.Line line(int x, int y, String s) {
        PassReader.Line l = new PassReader.Line();
        l.left = x;
        l.top = y;
        l.right = x + 10 * s.length();
        l.bottom = y + 20;
        l.text = s;
        return l;
    }

    public static void main(String[] args) {
        is("Speiseplan gesprochen", run(0, "am Montag gibt es Nudeln mit Tomatensoße Dienstag Fischstäbchen mit Kartoffelbrei und am Mittwoch Pfannkuchen", MONDAY), "01-04 Nudeln mit Tomatensoße | 01-05 Fischstäbchen mit Kartoffelbrei | 01-06 Pfannkuchen");
        is("Speiseplan mit Datum", run(0, "Speiseplan KW 1\nMontag, 04.01.2027\nLinsensuppe\nBrot\nDienstag, 05.01.2027: Reis", MONDAY), "01-04 Linsensuppe, Brot | 01-05 Reis");
        is("Woche aus der Überschrift", run(0, "Speiseplan vom 11.1. bis 15.1.\nMontag: Nudeln.\nFreitag: Fisch", MONDAY), "01-11 Nudeln | 01-15 Fisch");
        is("Woche aus der Kalenderwoche", run(0, "KW 2 Montag Nudeln Dienstag Reis", MONDAY), "01-11 Nudeln | 01-12 Reis");
        is("Woche mit Strich", run(0, "11.01. - 15.01.2027 Mo Nudeln\nDi Reis", null), "01-11 Nudeln | 01-12 Reis");
        is("Kurzformen", run(0, "Mo: Nudeln\nDi: Suppe\nMi. Reis so viel wie du magst", MONDAY), "01-04 Nudeln | 01-05 Suppe | 01-06 Reis so viel wie du magst");
        is("Ein Gericht ohne Tag", run(0, "Nudeln", MONDAY), "01-04 Nudeln");
        is("Notizen rückwärts", run(5, "Gestern war Lea im Zoo. Heute hat sie viel geschlafen und am Sonntag waren wir bei Oma", null), "12-27 Waren wir bei Oma | 12-28 War Lea im Zoo. | 12-29 Hat sie viel geschlafen");
        is("Guten Morgen ist kein Tag", run(5, "Heute am Morgen war sie müde", null), "12-29 Am Morgen war sie müde".replace("Am Morgen", "Morgen"));
        is("Stundenplan gesprochen", run(1, "Montag Mathe Deutsch Sport Dienstag erste Stunde Englisch zweite Stunde Musik dann Kunst", null), "1 Mathe/Deutsch/Sport | 2 Englisch/Musik/Kunst");
        is("Stundenplan geschrieben", run(1, "Montag\n1. Mathe\n2. Mathe\n3. Sachunterricht\nDienstag\n8:00 - 8:45 Deutsch\n8:50-9:35 Yoga", null), "1 Mathe/Mathe/Sachunterricht | 2 Deutsch/Yoga");
        is("Doppelstunde", run(1, "Freitag Doppelstunde Kunst und Religion", null), "5 Kunst/Kunst/Religion");
        is("Eigenes Fach", run(1, "Freitag Mathe Zirkus Deutsch", null, "Zirkus"), "5 Mathe/Zirkus/Deutsch");
        is("Hausaufgaben", run(2, "Mathe Seite 12 Nummer 3 bis Freitag Deutsch Aufsatz schreiben bis Montag und Englisch Vokabeln lernen", null), "01-01 Mathe Seite 12 Nummer 3 | 01-04 Deutsch Aufsatz schreiben | ? Englisch Vokabeln lernen");
        is("Hausaufgaben für einen Tag", run(2, "Für morgen: Mathe Seite 5, Deutsch Gedicht lernen", null), "12-30 Mathe Seite 5 | 12-30 Deutsch Gedicht lernen");
        is("Hausaufgaben ohne Fach", run(2, "Zettel abgeben. Schere mitbringen bis 7.1.", null), "? Zettel abgeben | 01-07 Schere mitbringen");
        is("Tag vor den nächsten Fächern", run(2, "Für Montag: Mathe S. 3\nFür Freitag: Deutsch S. 4", null), "01-04 Mathe S. 3 | 01-01 Deutsch S. 4");
        is("Prüfungen", run(3, "Am 12. Januar Mathe Arbeit Thema Brüche und Dezimalzahlen, am 15.1. Englisch Vokabeltest", null), "01-12x1 Mathe {Brüche/Dezimalzahlen} | 01-15x2 Englisch");
        is("Prüfung im Satz", run(3, "Wir schreiben am Freitag in Mathe eine Klassenarbeit", null), "01-01x1 Mathe");
        is("Schließtage", run(4, "24.12. bis 2.1. Weihnachtsferien\n15. Mai Brückentag", null), "12-24x10 Weihnachtsferien | 05-15x1 Brückentag");
        is("Schließtage, Grund davor", run(4, "Weihnachtsferien 24.12. - 2.1.\nBrückentag 15.5.", null), "12-24x10 Weihnachtsferien | 05-15x1 Brückentag");
        is("Termine aus einem Brief", run(6, "Elternabend\nam Dienstag, 12.01. um 19 Uhr in der Aula\nBitte Stift mitbringen", null), "01-12 Elternabend {Um 19 Uhr in der Aula/Bitte Stift mitbringen}");
        is("Uhrzeit", Split.time("um 19 Uhr") + " " + Split.time("18:30 Uhr") + " " + Split.time("am 12.01.") + " " + Split.time("8 Uhr 15"), "1140 1110 -1 495");
        is("Ohne Wörter", run(0, "", MONDAY) + run(1, "Mathe", null) + run(4, "zu", null), "");
        List<PassReader.Line> t = new ArrayList<>(Arrays.asList(line(0, 100, "Speiseplan"), line(100, 200, "Montag"), line(400, 202, "Dienstag"), line(700, 199, "Mittwoch"),
                line(100, 260, "Nudeln mit"), line(100, 284, "Tomatensoße"), line(400, 260, "Fisch"), line(700, 262, "Suppe"), line(700, 330, "Obst")));
        is("Tabelle mit Spalten", run(0, Split.table(t), MONDAY), "01-04 Nudeln mit Tomatensoße | 01-05 Fisch | 01-06 Suppe, Obst");
        t = new ArrayList<>(Arrays.asList(line(10, 100, "Std"), line(100, 100, "Montag Dienstag Mittwoch"), line(10, 160, "1."), line(100, 160, "Mathe"), line(190, 160, "Kunst"), line(285, 160, "Sport"), line(10, 210, "2."), line(100, 210, "Deutsch"), line(285, 210, "Musik")));
        is("Stundenplan mit Spalten", run(1, Split.table(t), null), "1 Mathe/Deutsch | 2 Kunst | 3 Sport/Musik");
        t = new ArrayList<>(Arrays.asList(line(100, 100, "Montag"), line(340, 100, "Dienstag"), line(560, 100, "MittwochDonnerstag"), line(100, 160, "Mathe"), line(560, 160, "Kunst"), line(645, 160, "Sport")));
        is("Zusammengeklebte Tage", run(1, Split.table(t), null), "1 Mathe | 3 Kunst | 4 Sport");
        t = new ArrayList<>(Arrays.asList(line(10, 100, "Montag"), line(200, 100, "Nudeln"), line(200, 130, "Apfel"), line(10, 200, "Dienstag"), line(200, 200, "Reis"), line(10, 300, "Mittwoch"), line(200, 302, "Suppe")));
        is("Tabelle mit Zeilen", run(0, Split.table(t), MONDAY), "01-04 Nudeln, Apfel | 01-05 Reis | 01-06 Suppe");
        is("Brief", Split.table(Arrays.asList(line(10, 100, "Liebe Eltern,"), line(10, 140, "wir gehen"), line(200, 141, "in den Zoo."))), "Liebe Eltern,\nwir gehen in den Zoo.");
        // Mehrere Wochen untereinander, die Kürzel fallen weg, die Beilage bleibt eigener Teil.
        List<PassReader.Line> w = new ArrayList<>(Arrays.asList(line(300, 100, "Montag"), line(700, 100, "Dienstag"), line(1100, 100, "Mittwoch"),
                line(0, 200, "Woche vom"), line(0, 226, "04.01. bis 08.01.2027"), line(290, 180, "Nudeln GL1,EI, mit"), line(290, 206, "Tomatensoße2"), line(690, 180, "Linsensuppe SL"), line(1090, 180, "Fisch, FE,GL1 mit Kar-"), line(1090, 206, "toffeln"), line(290, 290, "Obst"),
                line(0, 400, "Woche vom"), line(0, 426, "11.01. bis 15.01.2027"), line(290, 380, "Reis mit Gemüse"), line(690, 380, "Milchreis LC,ME"), line(690, 480, "(x)"), line(1090, 380, "Eintopf, HF"), line(0, 800, "Alle Angaben ohne Gewähr. EI: Hühnerei, SL: Sellerie, GL1: Weizen, ME: Milch und noch viel mehr Text")));
        is("Vier Wochen", run(0, Meals.best(w, new ArrayList<>(), null, TODAY), null), "01-04 Nudeln mit Tomatensoße, Obst | 01-05 Linsensuppe | 01-06 Fisch mit Kartoffeln | 01-11 Reis mit Gemüse | 01-12 Milchreis | 01-13 Eintopf");
        w = new ArrayList<>(Arrays.asList(line(0, 0, "Januar 2027"), line(300, 100, "Mo"), line(700, 100, "Di"), line(1100, 100, "Mi")));
        String[] food = {"Nudeln", "Suppe", "Fisch", "Reis", "Pizza", "Auflauf", "Eintopf", "Lasagne", "Bratling"};
        int[] no = {4, 5, 6, 11, 12, 13, 18, 19, 20};
        // Die 12 war nicht zu lesen und ergibt sich aus den Nachbarn.
        for (int i = 0; i < 9; i++) {
            if (no[i] != 12) w.add(line(300 + 400 * (i % 3), 200 + 200 * (i / 3), no[i] + ""));
            w.add(line(300 + 400 * (i % 3), 230 + 200 * (i / 3), food[i]));
        }
        is("Kalenderblatt", run(0, Meals.best(w, new ArrayList<>(), null, TODAY), null), "01-04 Nudeln | 01-05 Suppe | 01-06 Fisch | 01-11 Reis | 01-12 Pizza | 01-13 Auflauf | 01-18 Eintopf | 01-19 Lasagne | 01-20 Bratling");
        is("Eine Woche ohne Datum bleibt beim Alten", "" + Meals.best(new ArrayList<>(Arrays.asList(line(100, 200, "Montag"), line(400, 202, "Dienstag"), line(700, 199, "Mittwoch"), line(100, 260, "Nudeln"))), new ArrayList<>(), null, TODAY), "null");
        is("Wochen als Text", run(0, "KW 1\nMontag Nudeln\nFreitag Fisch\nKW 2\nMontag Reis\nFreitag Suppe", MONDAY), "01-04 Nudeln | 01-08 Fisch | 01-11 Reis | 01-15 Suppe");
        is("Wochen mit Zeitraum", run(0, "Woche vom 4.1. bis 8.1.\nMontag Nudeln\nFreitag Fisch\nWoche vom 11.1. bis 15.1.\nMontag Reis", null), "01-04 Nudeln | 01-08 Fisch | 01-11 Reis");
        is("Ein Zeitraum über Wochen", run(0, "Speiseplan 4.1. bis 15.1.2027\nMontag Nudeln\nFreitag Fisch\nMontag Reis\nDienstag Suppe", null), "01-04 Nudeln | 01-08 Fisch | 01-11 Reis | 01-12 Suppe");
        is("Zeitraum über den Jahreswechsel", run(0, "28.12. bis 1.1.2027\nMontag Nudeln\nFreitag Fisch", null), "12-28 Nudeln | 01-01 Fisch");
        is("Tage nur mit Zahl", run(0, "Speiseplan Januar 2027\nMo 4 Nudeln\nDi 5 Reis\nMo 11. Suppe", MONDAY), "01-04 Nudeln | 01-05 Reis | 01-11 Suppe");
        is("Kürzel", Meals.plain("Nudeln (A,C,G) mit Soße, GL1,LC,ME und 2 Eier, 5") + "/" + Meals.plain("Pizza (1,2) mit TK Gemüse, GL,EI") + "/" + Meals.plain("Brot mit Käse"), "Nudeln mit Soße und 2 Eier/Pizza mit TK Gemüse/Brot mit Käse");
        is("Ohne Kürzel bleibt alles", run(0, "Montag 2 Eier, 1 Brot und Vitamin C", MONDAY), "01-04 2 Eier, 1 Brot und Vitamin C");
        // Eine gezeichnete Tabelle mit winziger Schrift: zugeschnitten, vergrößert, Linien gefunden.
        int sw = 900, sh = 1800;
        byte[] g = new byte[sw * sh];
        Arrays.fill(g, (byte) 250);
        for (int y = 0; y < 300; y++) for (int x = 0; x < sw; x++) g[y * sw + x] = 30;
        for (int k = 0; k <= 4; k++) {
            for (int x = 50; x < 850; x++) g[(700 + k * 80) * sw + x] = 0;
            for (int y = 700; y <= 1020; y++) g[y * sw + 50 + Math.min(799, k * 200)] = 0;
        }
        Sheet s = new Sheet(g, sw, sh).near();
        s.unrule();
        is("Blatt zugeschnitten", (s.w > 2000) + " " + (s.h < s.w) + " " + s.between(s.w / 2 - 40, s.w / 2 + 40, s.h * 3 / 4) + " " + s.between(s.w / 2 + 60, s.w / 2 + 100, s.h * 3 / 4) + " " + (s.rule(s.w / 3, 0, s.h) > 0), "true true true false true");
        T.lang = "en";
        is("Englisch", run(0, "Monday pasta Tuesday fish and on Wednesday soup", MONDAY), "01-04 Pasta | 01-05 Fish | 01-06 Soup");
        T.lang = "fr";
        is("Französisch, gebogener Apostroph", run(0, "aujourd’hui pâtes demain soupe", MONDAY).replaceAll("\\d\\d-\\d\\d ", ""), "Pâtes | Soupe");
        T.lang = "uk";
        is("Ukrainisch, gebogener Apostroph", run(0, "четвер борщ п’ятниця вареники", MONDAY), "01-07 Борщ | 01-08 Вареники");
        T.lang = "de";
        System.out.println("Fehler: " + bad);
    }
}
