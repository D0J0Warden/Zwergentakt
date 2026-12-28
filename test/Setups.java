package app.zwergentakt;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Seiten so einrichten wie jemand anderes. */
public class Setups {
    static int f;

    static void ok(boolean b, String what) {
        if (!b) {
            f++;
            System.out.println("FEHLER " + what);
        }
    }

    public static void main(String[] a) throws Exception {
        Store one = new Store(new android.content.Context(new android.content.SharedPreferences())), two = new Store(new android.content.Context(new android.content.SharedPreferences()));
        one.autoMenu = false;
        one.simple = true;
        one.home.clear();
        one.home.addAll(Arrays.asList("Windel", "Tipp des Tages"));
        one.diary.clear();
        one.hidden.add("Album");
        two.shown.add("Töpfchen");
        two.simple = false;
        Map<String, Integer> sleep = new TreeMap<>();
        sleep.put("k1", Track.SLEEP_OFF);
        String log = Setup.pack(one, sleep), old = Setup.pack(two, Collections.emptyMap());
        ok(Setup.apply(two, log), "übernommen");
        ok(two.home.equals(one.home) && two.diary.isEmpty() && two.shown.isEmpty() && two.hidden.equals(one.hidden) && two.simple && !two.autoMenu, "alles gleich");
        ok(Setup.pack(two, sleep).equals(log), "hin und zurück");
        ok(Setup.apply(two, old) && Setup.pack(two, Collections.emptyMap()).equals(old), "vorherige zurück");
        ok(Setup.sleep(log, "k1") == Track.SLEEP_OFF && Setup.sleep(log, "k2") == -1 && Setup.sleep(log, "") == -1, "Schlaf je Kind");
        ok(!Setup.apply(two, "") && !Setup.apply(two, "quatsch") && Setup.pack(two, Collections.emptyMap()).equals(old), "Unlesbares ändert nichts");

        List<Thing> things = new ArrayList<>();
        Setup.publish(things, "p1", log);
        Setup.publish(things, "p1", log);
        ok(things.size() == 1, "ein Eintrag je Handy");
        String before = things.get(0).content();
        Setup.publish(things, "p1", log);
        ok(things.get(0).content().equals(before), "ohne Änderung gleich");
        ok(Thing.read(Thing.json(things)).get(0).log.equals(log), "in der Datei");
        Map<String, String> phones = new TreeMap<>();
        phones.put("p1", "Mama");
        phones.put("p2", "Papa");
        ok(Setup.others(things, phones).equals(Collections.singletonMap("Mama", log)), "nur wer etwas abgelegt hat");
        Setup.publish(things, "p2", log);
        phones.put("p2", "Mama");
        ok(Setup.others(things, phones).keySet().equals(new java.util.HashSet<>(Arrays.asList("Mama", "Mama 2"))), "gleicher Name");
        phones.remove("p1");
        ok(Setup.others(things, phones).size() == 1, "entferntes Handy fehlt");
        for (int r : new int[] {Role.PARENT, Role.VIEWER}) ok(Role.may(r, null, "x", null, things.get(0)), "jede Rolle legt ihre ab");
        System.out.println("Fehler: " + f);
    }
}
