package app.zwergentakt;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/** Impfausweis: aus erkannten Wörtern werden Impfstoff, Charge, Datum und die passende Dosis. */
public class Passes {
    static int f;
    static final LocalDate BIRTH = LocalDate.of(2025, 1, 10), TODAY = LocalDate.of(2026, 12, 27);
    static StringBuilder raw = new StringBuilder();

    static void ok(boolean b, String s) {
        System.out.println((b ? "ok   " : "FAIL ") + s);
        if (!b) f++;
    }

    static void line(int x, int y, String text) {
        boolean first = true;
        for (String w : text.split(" ")) {
            raw.append(90).append('\t').append(x).append('\t').append(y).append('\t').append(x + 20 * w.length()).append('\t').append(y + 40).append('\t').append(first ? 1 : 0).append('\t').append(w).append('\n');
            x += 20 * w.length() + 15;
            first = false;
        }
    }

    static List<PassReader.Found> read() {
        List<PassReader.Found> l = PassReader.find(PassReader.lines(raw.toString().getBytes(StandardCharsets.UTF_8)), BIRTH, TODAY);
        raw = new StringBuilder();
        return l;
    }

    static Thing shot(String key, String product) {
        Thing t = new Thing();
        t.kind = Thing.SHOT;
        t.title = key;
        t.text = product;
        return t;
    }

    static String all(List<PassReader.Found> l) {
        List<String> s = new ArrayList<>();
        for (PassReader.Found x : l) s.add(x.product + "/" + x.charge + "/" + x.day + "/" + x.key);
        return String.join(" ", s);
    }

    static String day(String s) {
        return String.valueOf(PassReader.day(s, BIRTH, TODAY));
    }

    static String product(String s) {
        String[] p = PassReader.product(s);
        return p == null ? "" : p[0];
    }

    public static void main(String[] x) {
        SleepMath.Settings s = new SleepMath.Settings();
        s.birthDay = BIRTH.toEpochDay();
        List<Vaccines.Dose> doses = Vaccines.of(s);
        ok(day("14.03.2025").equals("2025-03-14") && day("09.01.26").equals("2026-01-09") && day("9 / 1 / 2026").equals("2026-01-09"), "Schreibweisen des Datums");
        ok(day("l4.O3.2025").equals("2025-03-14") && day("14 03. 2025").equals("2025-03-14"), "verlesene Ziffern");
        ok(day("verw. bis: 05.2027").equals("null") && day("31.05.2027").equals("null") && day("01.01.2024").equals("null") && day("32.13.2025").equals("null"), "Verfall, vor der Geburt und Unsinn zählen nicht");
        ok(product("INFANRIX hexa").equals("Infanrix hexa") && product("lnfanrix hexa").equals("Infanrix hexa") && product("Priorix").equals("Priorix") && product("Priorix-Tetra").equals("Priorix-Tetra") && product("Prevenar 20").equals("Prevenar 20"), "Handelsnamen");
        ok(product("Dr. med. Muster").isEmpty() && product("Kinderarzt").isEmpty() && product("Unterschrift und Stempel").isEmpty() && product("").isEmpty(), "anderer Text ist kein Impfstoff");
        boolean self = true;
        for (String[] p : PassReader.PRODUCTS) self &= product(p[0]).equals(p[0]);
        ok(self, "jeder Name erkennt sich selbst");

        line(550, 100, "Infanrix hexa"); line(1200, 100, "Prevenar 20"); line(550, 160, "Ch.-B.: A21CD456B"); line(1200, 160, "Lot HG4711"); line(100, 180, "14.03.2025"); line(550, 210, "verw. bis: 05.2027");
        line(550, 500, "Hexyon"); line(550, 560, "Y3C891V"); line(100, 580, "16.05.2025");
        List<PassReader.Found> l = read();
        PassReader.assign(l, doses, new ArrayList<>());
        ok(all(l).equals("Infanrix hexa/A21CD456B/2025-03-14/I-six1 Prevenar 20/HG4711/2025-03-14/I-pneu1 Hexyon/Y3C891V/2025-05-16/I-six2"), "zwei Zeilen mit drei Aufklebern: " + all(l));
        PassReader.assign(l, doses, Arrays.asList(shot("I-six1", "Hexyon")));
        ok(l.get(0).key.equals("I-six2") && l.get(2).key.equals("I-six3"), "Gespeichertes wird nicht noch einmal vergeben");

        line(550, 100, "Priorix"); line(1200, 100, "Varilrix"); line(100, 120, "10.12.2025");
        l = read();
        PassReader.assign(l, doses, new ArrayList<>());
        ok(l.get(0).key.equals("I-mmrv1") && l.get(1).key.equals("I-mmrv1"), "zwei Spritzen teilen sich eine Dosis");
        PassReader.assign(l, doses, Arrays.asList(shot("I-mmrv1", "Priorix-Tetra")));
        ok(l.get(0).key.equals("I-mmrv2") && l.get(1).key.equals("I-mmrv2"), "nach der ersten Kombination kommt die zweite");
        ok(!PassReader.complete("I-mmrv1", Arrays.asList(shot("I-mmrv1", "Priorix"))) && PassReader.complete("I-mmrv1", Arrays.asList(shot("I-mmrv1", "Priorix"), shot("I-mmrv1", "Varilrix"))) && PassReader.complete("I-mmrv1", Arrays.asList(shot("I-mmrv1", ""))), "ohne Windpocken noch nicht erledigt");

        line(550, 100, "Encepur"); line(100, 120, "10.12.2026"); line(550, 500, "Bexsero"); line(100, 510, "14.03.2026");
        l = read();
        PassReader.assign(l, doses, new ArrayList<>());
        ok(l.get(0).key.isEmpty() && l.get(0).kind.startsWith("FSME") && l.get(1).key.equals("I-menb1") && l.get(1).unsure, "außerhalb des Kalenders und auffällig später Tag");
        line(550, 100, "Bexsero"); line(550, 160, "Lot ABX12C7A"); line(100, 120, "14.03.2025");
        List<PassReader.Found> one = read();
        line(550, 100, "Bexsero"); line(550, 160, "Lot ABX12C7A"); line(100, 120, "14.08.2025");
        PassReader.compare(one, read());
        ok(one.get(0).unsure, "zwei Durchgänge widersprechen sich");
        line(550, 100, "Hexyon"); line(550, 500, "Infanrix hexa"); line(100, 510, "14.03.2025");
        l = read();
        PassReader.assign(l, doses, new ArrayList<>());
        String before = l.get(0).key;
        l.get(0).day = LocalDate.of(2025, 2, 20);
        l.get(0).checked = true;
        PassReader.assign(l, doses, new ArrayList<>());
        ok(before.equals("I-six2") && l.get(0).key.equals("I-six1") && l.get(1).key.equals("I-six2"), "nachgetragenes Datum ordnet neu");
        Thing saved = shot("I-six1", "Hexyon");
        saved.at = l.get(0).day.toEpochDay();
        PassReader.assign(l, doses, Arrays.asList(saved));
        ok(l.get(0).known && l.get(0).key.equals("I-six1") && !l.get(1).known && l.get(1).key.equals("I-six2"), "zweites Lesen erkennt Gespeichertes");
        PassReader.assign(l, doses, new ArrayList<>());
        ok(!l.get(0).known && l.get(0).key.equals("I-six1"), "nach dem Löschen wieder neu");
        l.get(1).key = "I-six3";
        l.get(1).chosen = true;
        PassReader.assign(l, doses, new ArrayList<>());
        ok(l.get(1).key.equals("I-six3"), "von Hand gewählte Dosis bleibt");
        ok(PassReader.find(PassReader.lines(new byte[0]), BIRTH, TODAY).isEmpty() && PassReader.find(PassReader.lines("kaputt\n1\t2\n".getBytes()), BIRTH, TODAY).isEmpty(), "leer und kaputt");
        System.out.println("Fehler: " + f);
    }
}
