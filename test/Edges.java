package app.zwergentakt;

import java.util.*;

/** Einschränkungen am Seitenrand: für jede Fassung nur das Passende, nichts doppelt, kein Fenster ohne Ende. */
public class Edges {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static boolean has(int tab, boolean computer, boolean medical, String title) {
        return Limits.at(tab, computer, medical).stream().anyMatch(r -> r.title.equals(title));
    }

    public static void main(String[] a) {
        Set<String> titles = new HashSet<>();
        int last = 0;
        for (Limits.Row r : Limits.ROWS) {
            check(titles.add(r.title), "doppelt: " + r.title);
            check(r.group >= last && r.group < Limits.GROUPS.length, "Gruppe: " + r.title);
            last = r.group;
            check(r.text.endsWith("."), "Satzende: " + r.title);
            check(Arrays.stream(r.tabs).distinct().count() == r.tabs.length, "Seite doppelt: " + r.title);
        }
        for (int tab = 0; tab < 90; tab++) for (int i = 0; i < 4; i++) check(Limits.at(tab, i % 2 == 1, i > 1).size() <= 7, "zu viel auf Seite " + tab);
        String play = "Android-App aus Google Play", web = "Browser und Windows", line = "Direkte Leitung";
        check(has(0, false, false, play) && !has(0, false, true, play) && !has(0, true, true, play), "Google Play");
        check(has(0, true, true, web) && !has(0, false, true, web), "Browser");
        check(has(MainActivity.LINKS, false, false, line) && has(MainActivity.LINKS, false, true, line) && !has(MainActivity.LINKS, true, true, line), "direkte Leitung nur auf Android");
        check(Limits.at(MainActivity.LIMITS, false, true).isEmpty(), "Übersicht ohne Fragezeichen");
        Set<String> names = new HashSet<>();
        for (Knobs.Row r : Knobs.ROWS) {
            check(names.add(r.name), "Einstellung doppelt: " + r.name);
            check(Knobs.topic(r.name) != null, "Einstellung unbekannt: " + r.name);
            check(Arrays.stream(r.tabs).distinct().count() == r.tabs.length, "Seite doppelt: " + r.name);
        }
        for (int tab = 0; tab < 90; tab++) check(Knobs.at(tab).size() <= 5, "zu viele Einstellungen auf Seite " + tab);
        check(Knobs.at(MainActivity.GIFTS).contains("Elternsperre") && Knobs.at(MainActivity.SETTINGS).isEmpty(), "Zuordnung");
        System.out.println("Fehler: " + bad);
    }
}
