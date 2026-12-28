package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

/** Mehrere Kinder mit eigenen Profilnamen: Farbe, Sicherung und Entfernen. */
public class Families {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static void child(Context c, int id, String name) {
        Store s = new Store(c, id);
        s.name = name;
        s.hasBirthDay = true;
        s.settings.birthDay = 20000 + id;
        s.save();
    }

    public static void main(String[] a) throws Exception {
        Context c = new Context(new SharedPreferences());
        child(c, 0, "Mia");
        child(c, Children.add(c), "Ben");
        child(c, Children.add(c), "Lea");
        check(Children.color(c, 0) == 0 && Children.groups(c).isEmpty() && !Children.backup(c).contains("group"), "ohne Profilnamen wie bisher");
        Children.group(c, 0, "  Bei \n Papa ");
        Children.group(c, 1, "Bei Papa");
        Children.group(c, 2, "Familie Neu");
        check(Children.group(c, 0).equals("Bei Papa") && Children.groups(c).size() == 2, "Namen");
        check(Children.color(c, 0) == Children.color(c, 1) && Children.color(c, 0) != Children.color(c, 2) && Children.color(c, 2) != 0, "Farben");
        String emoji = String.join("", java.util.Collections.nCopies(40, "🌳"));
        Children.group(c, 2, emoji);
        String cut = Children.group(c, 2);
        check(cut.codePointCount(0, cut.length()) == Children.LENGTH && !Character.isHighSurrogate(cut.charAt(cut.length() - 1)), "Länge");
        Children.group(c, 2, "Familie Neu");
        int color = Children.color(c, 2);
        Children.group(c, 0, "");
        Children.group(c, 1, "");
        check(Children.color(c, 2) == color && Children.color(c, 0) == 0, "Farbe bleibt, wenn andere Namen wegfallen");
        Children.group(c, 0, "Bei Papa");
        Children.group(c, 1, "Bei Papa");
        check(Children.color(c, 0) == Children.color(c, 1) && Children.color(c, 0) != color, "Farbe wieder gemeinsam und frei");

        String all = Children.backup(c);
        Context d = new Context(new SharedPreferences());
        Children.restore(d, all);
        int[] ids = Children.ids(d);
        check(ids.length == 3 && Children.group(d, ids[0]).equals("Bei Papa") && Children.group(d, ids[1]).equals("Bei Papa") && Children.group(d, ids[2]).equals("Familie Neu"), "Sicherung mit Profilnamen");
        check(Children.name(d, ids[2]).equals("Lea"), "Kinder in der Sicherung");

        // Eine Sicherung aus älteren Versionen kennt keine Profilnamen.
        Children.restore(d, all.replaceAll("\"group\"", "\"egal\""));
        check(Children.groups(d).isEmpty(), "ältere Sicherung mit allen Kindern");
        Children.select(c, 1);
        Children.remove(c, 1);
        check(Children.groups(c).size() == 2 && Children.ids(c).length == 2, "entfernt, das andere Kind behält den Namen");
        int next = Children.add(c);
        check(Children.group(c, next).isEmpty(), "neues Kind ohne Namen");
        System.out.println("Fehler: " + bad);
    }
}
