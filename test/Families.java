package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

/** Familien mit ihren Kindern: Namen, Sicherung, Umstellung von früher und Entfernen. */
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
        check(Homes.ids(c).length == 1 && Homes.kids(c, Homes.ids(c)[0]).size() == 3, "alle Kinder in einer Familie");
        Homes.settle(c);
        int home = Homes.ids(c)[0];
        check(Homes.kids(c, home).size() == 3 && Homes.label(c, 0).isEmpty() && Homes.tint(c, 0) == 0 && Homes.name(c, home).equals("Unsere Familie"), "eine Familie, nichts zu wählen");
        Homes.name(c, home, "  Bei \n Mama ");
        int papa = Homes.add(c, "Bei Papa");
        Homes.join(c, papa, 0, "x");
        Homes.join(c, papa, 2, "y");
        Homes.part(c, home, 2);
        check(Homes.called(c, home).equals("Bei Mama") && Homes.label(c, 0).equals("Bei Mama, Bei Papa") && Homes.label(c, 2).equals("Bei Papa"), "Patchwork: ein Kind in zwei Familien");
        check(Homes.color(c, home) != Homes.color(c, papa) && Homes.tint(c, 2) == Homes.color(c, papa), "Farben");
        String emoji = String.join("", java.util.Collections.nCopies(40, "🌳")), cut = Homes.clean(emoji);
        check(cut.codePointCount(0, cut.length()) == Homes.LENGTH && !Character.isHighSurrogate(cut.charAt(cut.length() - 1)), "Länge");
        Store mama = new Store(c, home);
        Homes.self(c, mama);
        mama.things.add(Teams.make(Thing.PIN, "Elternabend", "Anna"));
        mama.things.add(Person.make("Oma", Role.CARER, ""));
        mama.things.add(Person.key("AAAA", 2));
        Person.invite(mama.things.get(3));
        mama.save();
        String codes = Person.code(mama.things.get(3));

        String all = Children.backup(c);
        check(codes.length() > 10 && !all.contains(codes) && !all.contains("AAAA") && !all.contains("handy"), "Sicherung ohne Codes und Handys");
        Context d = new Context(new SharedPreferences());
        Children.restore(d, all);
        int[] ids = Children.ids(d), homes = Homes.ids(d);
        check(ids.length == 3 && homes.length == 2 && Homes.label(d, ids[0]).equals("Bei Mama, Bei Papa") && Homes.label(d, ids[1]).equals("Bei Mama") && Homes.label(d, ids[2]).equals("Bei Papa"), "Sicherung mit Familien");
        Store back = new Store(d, homes[0]);
        check(Children.name(d, ids[2]).equals("Lea") && Team.pins(back.things, 0).size() == 1 && Person.all(back.things).size() == 2 && new Store(d, homes[1]).things.size() == 1, "Kinder, Pinnwand und Personen");
        Children.restore(d, all);
        check(Homes.ids(d).length == 2 && Children.ids(d).length == 3 && Team.pins(new Store(d, homes[0]).things, 0).size() == 1, "zweimal eingelesen");

        // Bis Version 4.1 gab es Profilnamen und die Pinnwand beim Kind.
        Context o = new Context(new SharedPreferences());
        child(o, 0, "Mia");
        o.getSharedPreferences("homes", 0).edit().clear();
        o.getSharedPreferences("children", 0).edit().putString("ids", "0,1,2").putInt("next", 3).putString("group_1", "Bei Papa");
        for (int i = 0; i < 3; i++) {
            Store k = new Store(o, i);
            k.name = "K" + i;
            k.hasBirthDay = true;
            k.settings.birthDay = 20000 + i;
            k.things.add(Teams.make(Thing.SHOP, "Milch" + i, ""));
            k.things.add(Teams.make(Thing.TASK, "Mathe", ""));
            k.write();
        }
        o.getSharedPreferences("homes", 0).edit().clear();
        o.getSharedPreferences("family", 0).edit().putString("file", "content://x").putString("code", "C").putInt("role", 1).putString("slot", "0");
        int[] f = Homes.ids(o);
        check(f.length == 3 && Homes.called(o, f[1]).equals("Bei Papa") && Homes.kids(o, f[2]).equals(java.util.Collections.singletonList(2)), "Umstellung: je Datei und Profilname eine Familie");
        android.content.SharedPreferences moved = o.getSharedPreferences("family_" + f[0], 0);
        check(moved.getString("file", "").equals("content://x") && moved.getInt("role", 0) == 1 && Homes.slot(o, f[0], 0).equals("0") && o.getSharedPreferences("family", 0).getAll().isEmpty(), "Umstellung: Datei, Code und Rolle ziehen mit");
        Store shop = new Store(o, f[0]);
        check(shop.things.size() == 1 && shop.things.get(0).title.equals("Milch0") && new Store(o, 0).things.size() == 1, "Umstellung: Einkauf zur Familie, Hausaufgaben beim Kind");
        String old = Children.backup(o).replace("\"homes\"", "\"egal\"").replace("\"K1\"", "\"Tom\"");
        Children.restore(d, old);
        check(Homes.of(d, Children.ids(d)[Children.ids(d).length - 1]).size() == 1, "ältere Sicherung: jedes Kind hat eine Familie");

        Children.select(c, 1);
        Children.remove(c, 1);
        check(Homes.ids(c).length == 2 && Children.ids(c).length == 2 && Homes.kids(c, home).size() == 1, "entfernt, die Familien bleiben");
        int next = Children.add(c);
        Homes.settle(c);
        check(Homes.of(c, next).size() == 1, "neues Kind bekommt eine Familie");
        Homes.remove(c, home);
        Homes.remove(c, papa);
        check(Homes.ids(c).length == 1 && Homes.of(c, 0).size() == 1 && Homes.of(c, next).size() == 1, "die letzte Familie bleibt, kein Kind ohne Familie");
        System.out.println("Fehler: " + bad);
    }
}
