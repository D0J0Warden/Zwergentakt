package app.zwergentakt;
import java.util.*;
import android.content.*;
import org.json.*;
/** Gemeinsam mit einer App 5.8: Die lässt im Profil und in den Rechten weg, was sie nicht kennt, behält aber unbekannte Arten. */
class Olds {
    static int bad;
    static void ok(boolean b, String s) { if (!b) { bad++; System.out.println("FEHLER " + s); } }
    static Context last;
    static Context first() { return last; }
    static Store fresh() { return new Store(last = new Context(new SharedPreferences())); }
    static Thing of(Store s, String kind) { for (Thing t : s.things) if (t.kind.equals(kind)) return t; return null; }
    public static void main(String[] x) throws Exception {
        Store a = fresh();
        a.name = "Mia"; a.hasBirthDay = true; a.settings.birthDay = java.time.LocalDate.now().toEpochDay() - 400;
        long day = java.time.LocalDate.now().toEpochDay() + 9;
        a.shift.day = day; a.shift.jump = 360; a.shift.step = 30; a.shift.plan(day - 9); a.shift.readBack(day + 14);
        Rights r = Rights.standard(Role.CARER); r.set(Rights.BUDGET, Rights.EDIT); r.set(Rights.TRIPS, Rights.HIDE); r.set(Rights.SHOP, Rights.SEE);
        Thing t = new Thing(); t.kind = Thing.RIGHTS; t.id = "tante"; t.title = "Tante"; t.text = r.text(); a.things.add(t);
        a.save();
        String first = a.share();
        ok(!first.contains("shiftBack"), "nichts Unbekanntes im Profil");
        ok(new Store(first(), 0).shift.back == day + 14, "gespeichert");
        // 5.8 liest, ändert eine Rolle und den Namen des Kindes
        JSONObject o = new JSONObject(first);
        JSONArray l = o.getJSONArray("things");
        for (int i = 0; i < l.length(); i++) if (l.getJSONObject(i).getString("kind").equals(Thing.RIGHTS)) {
            String text = l.getJSONObject(i).getString("text").replaceAll("\n(trips|familydates|budget|gifts)=\\d", "").replace("shop=1", "shop=3");
            l.getJSONObject(i).put("text", text).put("mod", l.getJSONObject(i).getLong("mod") + 50);
        }
        o.getJSONObject("profile").put("name", "Mia Sophie").put("mod", o.getJSONObject("profile").getLong("mod") + 50);
        Store c = fresh(); c.merge(first);
        ok(c.shift.back == day + 14, "zweites Handy kennt die Rückreise");
        a.merge(o.toString()); c.merge(o.toString());
        Rights n = Rights.read(of(a, Thing.RIGHTS).text);
        ok(n.levels[Rights.BUDGET] == Rights.EDIT && n.levels[Rights.TRIPS] == Rights.HIDE && n.levels[Rights.SHOP] == Rights.EDIT, "Rechte bleiben, Änderung kommt an");
        ok(a.name.equals("Mia Sophie") && a.shift.back == day + 14, "Rückreise bleibt");
        ok(a.share().equals(c.share()), "beide Handys gleich");
        String calm = a.share(); a.merge(o.toString()); a.merge(c.share());
        ok(a.share().equals(calm), "kein Hin und Her");
        // 5.8 plant um: Die Rückreise gehört nicht mehr dazu
        JSONObject p = new JSONObject(calm);
        p.getJSONObject("profile").put("shift", (day + 3) + "|60|15|4").put("mod", p.getJSONObject("profile").getLong("mod") + 50);
        a.merge(p.toString());
        ok(a.shift.day == day + 3 && !a.shift.returns() && of(a, Thing.RETURN) == null, "anderer Plan ohne Rückreise");
        // Neu planen, sichern, löschen
        a.shift.readBack(day + 20); a.save();
        Store b = fresh(); b.restore(a.backup());
        ok(b.shift.back == day + 20, "Sicherung");
        c.merge(a.share()); ok(c.shift.back == day + 20, "neue Rückreise kommt an");
        c.shift.read(""); c.save(); a.merge(c.share());
        ok(a.shift.day == SleepMath.NO_DAY && of(a, Thing.RETURN) == null, "Löschen kommt an");
        ok(Rights.keep("a=1\nb=2", "a=3").equals("a=3\nb=2") && Rights.keep("a=1", "a=0\nc=1").equals("a=0\nc=1"), "keep");
        System.out.println("Fehler: " + bad);
    }
}
