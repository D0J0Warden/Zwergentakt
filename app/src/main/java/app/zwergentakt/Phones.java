package app.zwergentakt;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Welche Handys das gemeinsame Profil benutzen und mit welcher Version der App. Steht als „phones“ in der gemeinsamen Datei. */
final class Phones {
    /** So lange zählt ein Handy, das sich nicht mehr meldet. */
    private static final long KEEP = 3 * SleepMath.DAY;
    /** Bis Version 1.10 kannten die Handys diese Liste nicht und schreiben die Datei ohne sie. */
    private static final int FIRST = 12;
    /** Ab dieser Version nennt jedes Handy seine letzte Sicherung. Ältere lassen die Angabe beim Schreiben weg. */
    static final int BACKUPS = 38;

    static final class Phone {
        String name = "", version = "";
        /** Versionsnummer, 0 = von Hand entfernt. */
        int code;
        /** Beginn des Tages, an dem es zuletzt abgeglichen hat. Genauer würde die Datei ständig neu geschrieben. */
        long at;
        /** Tag der letzten Sicherung dieses Handys als epochDay, 0 = keine, -1 = unbekannt. */
        long backup = -1;
    }

    final Map<String, Phone> all = new TreeMap<>();
    /** Seit wann bekannt ist, dass ein Handy mit einer Version ohne diese Liste mitschreibt, 0 = keines. */
    long old;
    /** Zuletzt selbst mit Liste geschrieben. */
    long wrote;

    /** Aus den Einstellungen. */
    static Phones load(String s) {
        Phones p = new Phones();
        try {
            JSONObject o = new JSONObject(s);
            p.old = o.optLong("old");
            p.wrote = o.optLong("wrote");
            p.add(o.optJSONObject("phones"));
        } catch (JSONException e) {
            // Noch nichts gespeichert.
        }
        return p;
    }

    String save() {
        return "{\"old\":" + old + ",\"wrote\":" + wrote + ",\"phones\":" + json() + "}";
    }

    /** true, wenn ein anderes Handy neu dabei ist oder eine andere Version hat. */
    private boolean add(JSONObject o) throws JSONException {
        boolean news = false;
        if (o == null) return false;
        for (Iterator<String> i = o.keys(); i.hasNext(); ) {
            String id = i.next();
            JSONObject x = o.getJSONObject(id);
            Phone p = new Phone(), known = all.get(id);
            p.name = x.optString("name");
            p.version = x.optString("version");
            p.code = x.optInt("code");
            p.at = x.optLong("at");
            p.backup = x.optLong("backup", -1);
            if (known != null && (known.at > p.at || known.at == p.at && known.code >= p.code && known.name.equals(p.name) && known.backup >= p.backup)) continue;
            // Ein älteres Handy hat die Angabe weggelassen, dann gilt die letzte bekannte.
            if (p.backup < 0 && known != null) p.backup = known.backup;
            news |= p.code != 0 && (known == null || known.code != p.code);
            all.put(id, p);
        }
        return news;
    }

    /** Liest die gemeinsame Datei. */
    void read(String file, long now) {
        if (file.trim().isEmpty()) return;
        try {
            JSONObject o = new JSONObject(file).optJSONObject("phones");
            // Wir hatten die Liste geschrieben, jetzt fehlt sie: Das war eine ältere Version.
            if (o == null && wrote != 0) old = now;
            else if (add(o)) old = 0;
        } catch (JSONException e) {
            // Mit einer kaputten Datei befasst sich der Abgleich selbst.
        }
    }

    /** Trägt dieses Handy ein und vergisst lange nicht gesehene. */
    void me(String id, String name, int code, String version, long day) {
        me(id, name, code, version, day, -1);
    }

    void me(String id, String name, int code, String version, long day, long backup) {
        Phone p = new Phone(), known = all.get(id);
        p.name = name;
        p.code = code;
        p.version = version;
        p.at = day;
        p.backup = backup;
        // Von einem anderen Handy entfernt, aber noch da: Der neuere Stand gewinnt, sonst schrieben beide abwechselnd.
        if (known != null && known.at > day && known.at < day + SleepMath.DAY) p.at = known.code == 0 ? known.at + 1 : known.at;
        all.put(id, p);
        all.values().removeIf(x -> x.at < day - KEEP);
    }

    /**
     * Entfernt Handys von Hand. Der Eintrag bleibt als Vermerk stehen, sonst brächten ihn die anderen Handys zurück.
     * Er ist eine Millisekunde neuer als der alte: Meldet sich das Handy an einem späteren Tag selbst, ist es wieder da.
     */
    void remove(List<String> ids) {
        for (String id : ids) {
            if (id.isEmpty()) {
                old = 0;
                continue;
            }
            Phone p = all.get(id);
            if (p == null || p.code == 0) continue;
            Phone gone = new Phone();
            // Version 2.0 kennt den Vermerk nicht und zeigt diesen Text.
            gone.version = "(entfernt)";
            gone.at = p.at + 1;
            all.put(id, gone);
        }
    }

    /** Kennung und Text aller anderen Handys. Die leere Kennung steht für Handys, die diese Liste nicht kennen. */
    Map<String, String> others(String id, long now) {
        Map<String, String> out = new TreeMap<>();
        for (Map.Entry<String, Phone> e : all.entrySet()) if (!e.getKey().equals(id) && e.getValue().code != 0) out.put(e.getKey(), text(e.getValue()));
        if (old != 0 && now - old < KEEP) out.put("", T.t("Anderes Handy: Version 1.10 oder älter"));
        return out;
    }

    /** Kennung und Name der anderen Handys, für die Rollen. */
    Map<String, String> names(String id) {
        Map<String, String> out = new TreeMap<>();
        for (Map.Entry<String, Phone> e : all.entrySet()) if (!e.getKey().equals(id) && e.getValue().code != 0) out.put(e.getKey(), e.getValue().name.isEmpty() ? T.t("Anderes Handy") : e.getValue().name);
        return out;
    }

    /** Namen der Personen an den anderen Handys. */
    List<String> people(String id) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Phone> e : all.entrySet()) {
            Phone p = e.getValue();
            String who = p.name.isEmpty() ? T.t("Anderes Handy") : p.name;
            if (!e.getKey().equals(id) && p.code != 0 && !out.contains(who)) out.add(who);
        }
        java.util.Collections.sort(out);
        return out;
    }

    /** Ob ein anderes Handy eine Version vor code hat. */
    boolean older(String id, int code) {
        if (old != 0) return true;
        for (Map.Entry<String, Phone> e : all.entrySet()) if (!e.getKey().equals(id) && e.getValue().code != 0 && e.getValue().code < code) return true;
        return false;
    }

    private static String text(Phone p) {
        // at ist der Beginn eines Tages nach Weltzeit.
        String day = java.time.LocalDate.ofEpochDay(p.at / SleepMath.DAY).format(T.date("d.M."));
        return T.t("{0}: Version {1}, zuletzt am {2}", p.name.isEmpty() ? T.t("Anderes Handy") : p.name, p.version, day)
                + (p.backup > 0 ? ", " + T.t("Sicherung vom {0}", date(p.backup)) : p.backup == 0 ? ", " + T.t("ohne Sicherung") : "");
    }

    private static String date(long day) {
        return java.time.LocalDate.ofEpochDay(day).format(T.date("d.M.yyyy"));
    }

    /** Ob andere Handys im Profil eine Sicherung haben, leer ohne andere Handys. */
    String backups(String id) {
        List<String> have = new ArrayList<>(), unknown = new ArrayList<>();
        boolean any = old != 0;
        for (Map.Entry<String, Phone> e : all.entrySet()) {
            Phone p = e.getValue();
            if (e.getKey().equals(id) || p.code == 0) continue;
            any = true;
            String who = p.name.isEmpty() ? T.t("Anderes Handy") : p.name;
            if (p.backup > 0) have.add(T.t("{0}: Sicherung vom {1}", who, date(p.backup)) + ".");
            else if (p.backup < 0) unknown.add(who);
        }
        if (!any) return "";
        if (!have.isEmpty()) return String.join(" ", have);
        if (!unknown.isEmpty()) return T.t("Noch unbekannt, ob es dort eine Sicherung gibt: {0}. Dafür braucht das Handy dort Version 3.8.1 oder neuer.", String.join(", ", unknown));
        return old != 0 ? T.t("Ob ein anderes Handy eine Sicherung hat, ist nicht bekannt.") : T.t("Auch die anderen Handys in eurer Familie haben noch keine Sicherung.");
    }

    /**
     * Ob die Datei schon passt. Fehlt nur die Angabe zur Sicherung, hat ein Handy mit älterer Version sie weggelassen.
     * Sie dann neu zu schreiben, ginge endlos hin und her.
     */
    boolean same(String id, String share, String file) {
        if (attach(share).equals(file)) return true;
        boolean older = false;
        for (Map.Entry<String, Phone> e : all.entrySet()) older |= !e.getKey().equals(id) && e.getValue().code != 0 && e.getValue().code < BACKUPS;
        return older && attach(share).replaceAll(BACKUP, "").equals(file);
    }

    private static final String BACKUP = ",\"backup\":\\d+(?=\\})";

    /** Hängt die Liste an den Stand des Profils an. */
    String attach(String share) {
        return share.substring(0, share.length() - 1) + ",\"phones\":" + json() + "}";
    }

    private String json() {
        StringBuilder b = new StringBuilder("{");
        for (Map.Entry<String, Phone> e : all.entrySet()) {
            Phone p = e.getValue();
            if (b.length() > 1) b.append(',');
            b.append(JSONObject.quote(e.getKey())).append(":{\"name\":").append(JSONObject.quote(p.name)).append(",\"version\":").append(JSONObject.quote(p.version))
                    .append(",\"code\":").append(p.code).append(",\"at\":").append(p.at);
            if (p.backup >= 0) b.append(",\"backup\":").append(p.backup);
            b.append('}');
        }
        return b.append('}').toString();
    }

    /** Ein Satz je Handy mit anderer Version, leer = alle gleich. */
    List<String> different(String id, int code, String version, long now) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Phone> e : all.entrySet()) {
            Phone p = e.getValue();
            // Zwei Stände von 6.0 (57 und 58) heißen gleich, ein Hinweis darauf würde nur verwirren.
            if (e.getKey().equals(id) || p.code == code || p.code == 0 || p.version.equals(version)) continue;
            String who = p.name.isEmpty() ? T.t("Ein anderes Handy") : p.name;
            out.add(p.code > code ? T.t("{0} hat schon Version {1}, hier läuft noch {2}. Bitte aktualisiere dieses Handy.", who, p.version, version)
                    : T.t("{0} hat noch Version {1}, hier läuft {2}. Bitte dort aktualisieren.", who, p.version, version));
        }
        if (old != 0 && now - old < KEEP && code >= FIRST) out.add(T.t("Ein anderes Handy hat noch Version 1.10 oder älter, hier läuft {0}. Bitte dort aktualisieren.", version));
        return out;
    }

    /** Alle Handys für die Übersicht. */
    List<String> list(String id) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Phone> e : all.entrySet()) {
            Phone p = e.getValue();
            if (p.code == 0) continue;
            out.add(e.getKey().equals(id) ? T.t("{0}: Version {1}", T.t("Dieses Handy"), p.version) : text(p));
        }
        return out;
    }
}
