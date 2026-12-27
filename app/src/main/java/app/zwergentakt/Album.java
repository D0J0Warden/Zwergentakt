package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Ordnet die Bilder für das Fotobuch in Kapitel, Seiten und Druckbögen. Ohne Android-Klassen, damit es sich auf dem PC testen lässt. */
final class Album {
    /** Vorschläge für Ereignisse. */
    static final String[] EVENTS = {"Geburt", "Monatsbild", "Geburtstag", "Familienfest", "Weihnachten", "Urlaub", "Mit Oma und Opa", "Alltag"};
    /** Ideen für Bilder: Bildunterschrift und das passende Ereignis. */
    static final String[][] IDEAS = {{"Kleine Hand in großer Hand", "Geburt"}, {"Jeden Monat neben demselben Kuscheltier", "Monatsbild"}, {"Drei Generationen auf einem Bild", "Mit Oma und Opa"},
            {"Das Lieblingsspielzeug", "Alltag"}, {"Brei überall", "Alltag"}, {"Unser Zuhause von außen", "Alltag"}, {"Beim Vorlesen", "Alltag"}, {"Fußabdruck im Sand", "Urlaub"},
            {"Der Kuchen und das Chaos danach", "Geburtstag"}, {"Die Hände der ganzen Familie", "Familienfest"}, {"Dieselbe Pose wie Mama oder Papa früher", "Alltag"}, {"Das erste selbst gemalte Bild", "Alltag"}};

    private Album() {}

    /** Ein Bild oder ein Ereignis ohne Bild. */
    static final class Pic {
        final long day;
        final String title, event, story, path;
        /** Bekommt im Buch eine ganze Seite. */
        final boolean big;

        Pic(long day, String title, String event, String story, String path, boolean big) {
            this.day = day;
            this.title = title;
            this.event = event;
            this.story = story;
            this.path = path;
            this.big = big;
        }
    }

    /** Kapitel in der Reihenfolge ihres ersten Bildes, darin nach Tag. */
    static Map<String, List<Pic>> chapters(List<Pic> all, Function<Pic, String> name) {
        List<Pic> l = new ArrayList<>(all);
        l.sort((x, y) -> Long.compare(x.day, y.day));
        Map<String, List<Pic>> m = new LinkedHashMap<>();
        for (Pic p : l) m.computeIfAbsent(name.apply(p), k -> new ArrayList<>()).add(p);
        return m;
    }

    /** Verteilt Bilder auf Seiten mit höchstens per Bildern. Die Reihenfolge bleibt, große stehen allein. */
    static List<List<Pic>> pages(List<Pic> l, int per) {
        List<List<Pic>> out = new ArrayList<>();
        List<Pic> now = new ArrayList<>();
        for (Pic p : l) {
            if (!now.isEmpty() && (p.big || now.size() == per)) {
                out.add(now);
                now = new ArrayList<>();
            }
            now.add(p);
            if (p.big) {
                out.add(now);
                now = new ArrayList<>();
            }
        }
        if (!now.isEmpty()) out.add(now);
        return out;
    }

    /**
     * Seiten für ein Heft zum Falten: je Bogenseite links und rechts, abwechselnd vorn und hinten.
     * @param n Zahl der Seiten, durch vier teilbar
     */
    static int[][] sheets(int n) {
        int[][] s = new int[n / 2][];
        for (int i = 0; i < s.length; i++) s[i] = i % 2 == 0 ? new int[] {n - 1 - i, i} : new int[] {i, n - 1 - i};
        return s;
    }

    /** Aufnahmetag aus den Bilddaten wie „2026:05:17 14:03:22“, sonst other. */
    static long taken(String exif, long other) {
        if (exif == null || !exif.matches("(19|20)\\d\\d:(0[1-9]|1[0-2]):(0[1-9]|[12]\\d|3[01]).*")) return other;
        try {
            long d = LocalDate.of(Integer.parseInt(exif.substring(0, 4)), Integer.parseInt(exif.substring(5, 7)), Integer.parseInt(exif.substring(8, 10))).toEpochDay();
            // Kameras mit falscher Uhr nennen auch Tage in der Zukunft.
            return d <= other ? d : other;
        } catch (java.time.DateTimeException e) {
            return other;
        }
    }

    static long day(long at, ZoneId z) {
        return Instant.ofEpochMilli(at).atZone(z).toLocalDate().toEpochDay();
    }
}
