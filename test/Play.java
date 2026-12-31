package app.zwergentakt;

import java.nio.file.*;
import java.nio.file.Files;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/** Die Fassung für Google Play: nichts Medizinisches zu sehen, aber alles bleibt gespeichert. */
public class Play {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static Event event(int type, long at, String text) {
        Event e = new Event();
        e.type = type;
        e.at = at;
        e.text = text;
        return e;
    }

    public static void main(String[] a) throws Exception {
        check(Edition.medical && Edition.has("Impfkalender") && Edition.shows(Event.MEDICINE) && Edition.text("Gesundheit und Alltag").equals("Gesundheit und Alltag"), "GitHub bleibt vollständig");
        check(Weeks.tasks().size() == Weeks.TASKS.length && Track.areas(5).contains(Track.HEALTH), "GitHub Aufgaben und Bereiche");
        // Vor dem ersten Zugriff auf Guide, dessen Tipps die Fassung einmal festlegt.
        Edition.medical = false;
        List<String> none = new ArrayList<>();
        for (String n : new String[] {"Krankheit", "Medikament", "Temperatur", "Impfkalender", "Impfausweis", "Hebamme"}) check(!Track.has(n, none, 5), n);
        check(Track.has("Notfallkarte", none, 5) && Track.has("Termine und U-Untersuchungen", none, 5) && Track.has("Flasche", none, 5), "Übriges bleibt");
        check(!Track.areas(5).contains(Track.HEALTH) && !Track.areas(-1).contains(Track.HEALTH) && Track.chosen(Arrays.asList(Track.HEALTH), 5).isEmpty(), "Bereich Gesundheit");
        check(!Track.fill(new ArrayList<>(Menus.diary(3)), Menus.DIARY, Arrays.asList(Track.HEALTH, Track.FOOD), 90).contains("Temperatur"), "Knöpfe");
        for (Guide.Tip t : Guide.TIPS) check(!t.title.contains("Fieber"), t.title);
        check(Guide.TIPS.size() == 13, "Tipps " + Guide.TIPS.size());
        for (Weeks.Task t : Weeks.tasks()) check(!t.text.contains("Hebamme") && !t.text.contains("U2") && !t.name.contains("praxis"), t.name);

        long now = System.currentTimeMillis();
        List<Event> all = new ArrayList<>(Arrays.asList(event(Event.BOTTLE, now - 5000, ""), event(Event.MEDICINE, now - 4000, "Saft"), event(Event.SICK, now - 3000, "Fieber"), event(Event.TEMPERATURE, now - 2000, "")));
        all.get(1).again = 6;
        check(Edition.visible(all).size() == 1 && all.size() == 4, "Einträge ausgeblendet, nicht gelöscht");
        check(Alarm.upcoming(new ArrayList<>(), all, now, ZoneId.of("Europe/Berlin")).isEmpty(), "keine Erinnerung an Medikamente");
        Edition.medical = true;
        check(Alarm.upcoming(new ArrayList<>(), all, now, ZoneId.of("Europe/Berlin")).size() == 1, "GitHub erinnert an Medikamente");
        Edition.medical = false;

        // Jeder ersetzte Text kommt im Quelltext vor, und jeder Ersatz ist übersetzt.
        Path src = Paths.get(System.getProperty("user.home") + "/sz/app/src/main");
        String edition = new String(Files.readAllBytes(src.resolve("java/app/zwergentakt/Edition.java")), "UTF-8"), code = "";
        for (Path p : Files.walk(src.resolve("java")).filter(f -> f.toString().endsWith(".java") && !f.endsWith("Edition.java")).collect(Collectors.toList())) code += new String(Files.readAllBytes(p), "UTF-8");
        String words = new String(Files.readAllBytes(src.resolve("assets/lang/en.tsv")), "UTF-8");
        Matcher m = Pattern.compile("\"([^\"]+)\"").matcher(edition.substring(edition.indexOf("TEXTS = {"), edition.indexOf("OTHER = new")));
        for (int i = 0; m.find(); i++) {
            String s = m.group(1);
            if (i % 2 == 0) check(code.contains("\"" + s + "\"") && !T.t(s.replace("\\n", "\n")).equals(s.replace("\\n", "\n")), "nicht im Quelltext: " + s);
            else {
                check(("\n" + words).contains("\n" + s + "\t"), "nicht übersetzt: " + s);
                check(!Pattern.compile("Krank|Medi[zk]|Fieber|Impf|Untersuch|Allerg|Arzt|Vitamin|Gesundheit").matcher(s).find(), "medizinisch: " + s);
            }
        }
        System.out.println("Fehler: " + bad);
    }
}
