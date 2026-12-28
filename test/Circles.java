package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;

import java.util.List;
import java.util.TreeMap;

/** Mehrere Kinder in einer gemeinsamen Datei und Sicherungen mit mehreren Kindern. */
public class Circles {
    static int bad;

    static void check(boolean ok, String name) {
        if (!ok) bad++;
        System.out.println((ok ? "ok " : "FEHLER ") + name);
    }

    static String share(Context c, int id) {
        return new Store(c, id).share();
    }

    static boolean fails(String file, String message) {
        try {
            Circle.read(file);
            return false;
        } catch (JSONException e) {
            return message == null || message.equals(e.getMessage());
        }
    }

    static void sleep(Context c, int id, long start) {
        Store s = new Store(c, id);
        s.sleeps.add(new SleepMath.Sleep(start, start + 3600_000));
        s.save();
    }

    public static void main(String[] a) throws Exception {
        Context c = new Context(new SharedPreferences());
        Families.child(c, 0, "Mia");
        Families.child(c, Children.append(c), "Ben");
        Families.child(c, Children.append(c), "Lea");
        check(Children.active(c) == 0 && Children.ids(c).length == 3, "neue Kinder wechseln nicht die Anzeige");
        sleep(c, 0, 1_000_000);
        sleep(c, 1, 2_000_000);

        // Ein Kind: genau wie bisher, damit ältere Handys weiter mitmachen.
        TreeMap<String, String> one = new TreeMap<>();
        one.put(Circle.FIRST, share(c, 0));
        String old = Circle.write(one);
        check(old.equals(share(c, 0)), "ein Kind wie bis Version 3.14");
        Phones phones = new Phones();
        phones.me("x", "Mama", 45, "3.15", 0);
        String withPhones = phones.attach(old);
        TreeMap<String, String> back = Circle.read(withPhones);
        check(back.size() == 1 && !back.get(Circle.FIRST).contains("phones"), "alte Datei lesbar, Handys gehören zur Datei");
        check(Circle.read("  ").isEmpty(), "leere Datei");

        // Zwei Kinder.
        TreeMap<String, String> two = new TreeMap<>(one);
        two.put("ab", share(c, 1));
        String file = phones.attach(Circle.write(two));
        back = Circle.read(file);
        check(back.size() == 2 && Circle.name(back.get(Circle.FIRST)).equals("Mia") && Circle.name(back.get("ab")).equals("Ben"), "zwei Kinder");
        check(!file.contains("Lea"), "nicht geteilte Kinder stehen nicht in der Datei");
        Phones read = new Phones();
        read.read(file, 0);
        check(read.people("y").equals(java.util.Collections.singletonList("Mama")) && read.people("x").isEmpty() && !read.older("y", 45) && read.older("y", 46), "Personen und ältere Versionen");
        try {
            new Store(new Context(new SharedPreferences())).merge(file);
            check(false, "ältere Handys überschreiben das zweite Kind nicht");
        } catch (JSONException e) {
            check("Neuere Version".equals(e.getMessage()), "ältere Handys überschreiben das zweite Kind nicht");
        }
        check(fails(file.replace("\"version\":6", "\"version\":7"), "Neuere Version") && fails(file.replace("Zwergentakt-Familie\",\"version\":6", "Fremd\",\"version\":6"), "Fremde Datei") && fails("kaputt", null), "fremde und neuere Dateien");

        // Zweites Handy übernimmt beide und ändert eines.
        Context d = new Context(new SharedPreferences());
        int mia = 0, ben = Children.append(d);
        new Store(d, mia).yieldProfile();
        new Store(d, ben).yieldProfile();
        Store m = new Store(d, mia), b = new Store(d, ben);
        check(m.merge(back.get(Circle.FIRST)) && b.merge(back.get("ab")), "übernommen");
        check(new Store(d, mia).name.equals("Mia") && new Store(d, ben).name.equals("Ben") && new Store(d, mia).sleeps.size() == 1 && new Store(d, mia).sleeps.get(0).start == 1_000_000 && new Store(d, ben).sleeps.get(0).start == 2_000_000, "nichts vermischt");
        sleep(d, ben, 9_000_000);
        TreeMap<String, String> theirs = new TreeMap<>();
        theirs.put(Circle.FIRST, share(d, mia));
        theirs.put("ab", share(d, ben));
        back = Circle.read(Circle.write(theirs));
        check(!new Store(c, 0).merge(back.get(Circle.FIRST)) && new Store(c, 1).merge(back.get("ab")) && new Store(c, 1).sleeps.size() == 2 && new Store(c, 0).sleeps.size() == 1, "Änderung kommt nur beim richtigen Kind an");
        two.put(Circle.FIRST, share(c, 0));
        two.put("ab", share(c, 1));
        check(Circle.write(two).equals(Circle.write(theirs)), "danach haben beide dieselbe Datei");
        TreeMap<String, String> kept = Circle.read(Circle.write(two));
        check(Circle.write(Circle.read(Circle.write(kept))).equals(Circle.write(kept)), "Durchreichen ändert nichts");

        // Dasselbe Kind erkennen.
        Context e = new Context(new SharedPreferences());
        check(Circle.match(e, share(c, 0)) == -1, "leeres Handy");
        Families.child(e, 0, "Emil");
        check(Circle.match(e, share(c, 0)) == 0, "gleicher Geburtstag");
        Families.child(e, Children.append(e), "mia ");
        check(Circle.match(e, share(c, 0)) == 1, "gleicher Name zählt mehr");
        Sync.on.add(1);
        check(Circle.match(e, share(c, 0)) == 0, "geteilte Kinder zählen nicht");
        Sync.on.clear();
        check(Circle.match(e, share(c, 2)) == -1, "anderes Kind");

        backups(c);
        System.out.println("Fehler: " + bad);
    }

    private static void backups(Context c) throws Exception {
        Children.group(c, 1, "Bei Papa");
        c.getSharedPreferences("ritual", 0).edit().putString("steps", "Baden").apply();
        String all = Children.backup(c), ben = Children.single(c, 1);
        check(ben.contains("Ben") && !ben.contains("Mia") && !ben.contains("Lea") && !ben.contains("Bei Papa") && !ben.contains("Baden"), "ein Kind ohne Geschwister und Einstellungen");

        // Neues Handy: der leere Platz wird benutzt.
        Context n = new Context(new SharedPreferences());
        Children.restore(n, all);
        check(Children.ids(n).length == 3 && Children.name(n, 0).equals("Mia") && Children.active(n) == 0 && Children.group(n, 1).equals("Bei Papa"), "alle auf ein neues Handy");

        // Zweimal einlesen verdoppelt nichts.
        Children.restore(n, all);
        check(Children.ids(n).length == 3 && new Store(n, 1).sleeps.size() == 2, "zweimal eingelesen");

        // Ein Kind, das nicht in der Sicherung steht, bleibt.
        Context p = new Context(new SharedPreferences());
        Families.child(p, 0, "Tom");
        Families.child(p, Children.append(p), "Ben");
        sleep(p, 0, 5_000_000);
        List<Children.Saved> kids = Children.read(p, all);
        check(kids.size() == 3 && kids.get(0).id == -1 && kids.get(1).id == 1 && kids.get(2).id == -1, "Mia und Lea neu, Ben ersetzt");
        Children.restore(p, all, kids.subList(1, 2), false);
        check(Children.ids(p).length == 2 && new Store(p, 1).sleeps.size() == 2 && new Store(p, 0).sleeps.size() == 1 && Children.active(p) == 1, "nur Ben eingelesen");
        check(p.getSharedPreferences("ritual", 0).getString("steps", "").isEmpty(), "Einstellungen nur bei allen");
        Children.restore(p, ben);
        check(Children.ids(p).length == 2 && Children.name(p, 0).equals("Tom"), "Sicherung mit einem Kind ersetzt nur dieses");
        Children.restore(p, all);
        check(Children.ids(p).length == 4 && Children.name(p, 0).equals("Tom") && new Store(p, 0).sleeps.size() == 1, "Tom bleibt");

        // Zwillinge haben denselben Geburtstag.
        Context z = new Context(new SharedPreferences());
        Families.child(z, 0, "Ada");
        Families.child(z, Children.append(z), "Ida");
        Store ida = new Store(z, 1);
        ida.settings.birthDay = 20000;
        ida.save();
        String twins = Children.backup(z);
        List<Children.Saved> t = Children.read(z, twins);
        check(t.get(0).id == 0 && t.get(1).id == 1, "Zwillinge am Namen erkannt");
        ida.name = "Ina";
        ida.save();
        t = Children.read(z, twins);
        check(t.get(0).id == 0 && t.get(1).id == -1, "umbenannter Zwilling ersetzt nie den anderen");
        String before = Children.backup(z);
        try {
            Children.restore(z, twins.replace("\"birthDay\": 20000", "\"birthDay\": \"x\""));
            check(false, "kaputt");
        } catch (JSONException x) {
            check(before.equals(Children.backup(z)), "kaputte Sicherung ändert nichts");
        }
    }
}
