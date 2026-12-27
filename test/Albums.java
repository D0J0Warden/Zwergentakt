package app.zwergentakt;

import java.io.*;
import java.util.*;

/** Fotobuch: Kapitel, Seiten, Bogenfolge, Aufnahmetag und die geschriebene PDF-Datei. */
public class Albums {
    static int f;

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static Album.Pic pic(long day, String event, boolean big) {
        return new Album.Pic(day, "", event, "", "", big);
    }

    public static void main(String[] x) throws Exception {
        List<Album.Pic> l = Arrays.asList(pic(5, "Urlaub", false), pic(1, "Geburt", false), pic(3, "Geburt", true), pic(9, "Geburt", false), pic(4, "Geburt", false), pic(6, "Geburt", false));
        Map<String, List<Album.Pic>> m = Album.chapters(l, p -> p.event);
        ok(new ArrayList<>(m.keySet()).equals(Arrays.asList("Geburt", "Urlaub")), "Kapitel nach erstem Tag");
        List<List<Album.Pic>> p = Album.pages(m.get("Geburt"), 2);
        ok(p.size() == 4 && p.get(0).size() == 1 && p.get(1).get(0).big && p.get(2).size() == 2 && p.get(3).get(0).day == 9, "grosse Bilder allein, Reihenfolge bleibt");
        ok(Album.pages(new ArrayList<>(), 2).isEmpty(), "ohne Bilder keine Seite");
        ok(Arrays.deepToString(Album.sheets(8)).equals("[[7, 0], [1, 6], [5, 2], [3, 4]]"), "Bogenfolge zum Falten");
        ok(Album.taken("2020:02:29 10:00:00", 30000) == java.time.LocalDate.of(2020, 2, 29).toEpochDay(), "Aufnahmetag");
        ok(Album.taken("2021:02:29 10:00:00", 7) == 7 && Album.taken(null, 7) == 7 && Album.taken("0000:00:00 00:00:00", 7) == 7 && Album.taken("2099:01:01 00:00:00", 7) == 7, "unbrauchbarer Aufnahmetag");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfBook b = new PdfBook(out);
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, 1, 2, 3};
        int one = b.image(jpeg, 10, 20), two = b.image(jpeg, 10, 20);
        b.page(842, 595, two, one);
        b.page(842, 595, one, 0);
        b.finish();
        String s = out.toString("ISO-8859-1");
        int table = Integer.parseInt(s.split("startxref\n")[1].split("\n")[0]);
        String[] rows = s.substring(table).split("\n");
        boolean fits = rows[0].equals("xref");
        int n = Integer.parseInt(rows[1].split(" ")[1]);
        for (int i = 1; i < n; i++) fits &= s.startsWith(i + " 0 obj", Integer.parseInt(rows[2 + i].substring(0, 10))) && rows[2 + i].length() == 19;
        ok(fits && s.contains("/Count 2"), "PDF-Verzeichnis zeigt auf jedes Objekt");
        System.out.println("Fehler: " + f);
    }
}
