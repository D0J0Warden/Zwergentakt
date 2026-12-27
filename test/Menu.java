package app.zwergentakt;

import java.nio.file.*;
import java.util.*;
import java.util.regex.*;

/** Menüs nach Alter: jeder empfohlene Punkt gibt es auf der Seite, und die eigene Auswahl geht vor. */
public class Menu {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static Set<String> names(String text, String regex) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = Pattern.compile(regex).matcher(text);
        while (m.find()) out.add(m.group(1));
        return out;
    }

    public static void main(String[] a) throws Exception {
        Path src = Paths.get(System.getProperty("user.home") + "/sz/app/src/main/java/app/zwergentakt");
        String today = new String(Files.readAllBytes(src.resolve("TodayPage.java")), "UTF-8"), more = new String(Files.readAllBytes(src.resolve("MorePage.java")), "UTF-8");
        Set<String> entries = names(today, "l\\.add\\((?:new Entry|page|plain)\\(\"([^\"]+)\"");
        check(entries.equals(new HashSet<>(Arrays.asList(Menus.TODAY))), "Heute: " + entries);
        Set<String> orga = names(more.substring(more.indexOf("void orga("), more.indexOf("void favorites(")), "entry\\(\"([^\"]+)\"");
        check(new ArrayList<>(orga).equals(Arrays.asList(Menus.ORGA)), "Orga: " + orga);
        for (String n : Menus.DIARY) check(Arrays.asList(Event.NAMES).contains(n) || n.equals("Weinen") || orga.contains(n), "Tagebuch: " + n);

        check(Menus.stage(0) == 0 && Menus.stage(11.9) == 0 && Menus.stage(12) == 1 && Menus.stage(36) == 2 && Menus.stage(71.9) == 2 && Menus.stage(72) == 3 && Menus.stage(200) == 3, "Stufen");
        List<String> none = new ArrayList<>();
        for (int s = 0; s < 4; s++) {
            check(Arrays.asList(Menus.TODAY).containsAll(Menus.today(s)) && Arrays.asList(Menus.DIARY).containsAll(Menus.diary(s)), "Stufe " + s + " unbekannter Punkt");
            check(new HashSet<>(Menus.today(s)).size() == Menus.today(s).size(), "doppelt");
        }
        // In jedem Alter bleibt genug übrig, und nichts Empfohlenes ist nie zu sehen.
        Set<String> seen = new HashSet<>();
        for (int m = 0; m < 200; m++) {
            int s = Menus.stage(m), n = 0, d = 0;
            for (String x : Menus.today(s)) if (Menus.fits(x, m, none)) {
                n++;
                seen.add(s + x);
            }
            for (String x : Menus.diary(s)) if (Menus.fits(x, m, none)) {
                d++;
                seen.add(s + x);
            }
            check(n >= 5 && d >= 4, m + " Monate: " + n + " und " + d);
        }
        for (int s = 0; s < 4; s++) for (List<String> l : Arrays.asList(Menus.today(s), Menus.diary(s))) for (String x : l) check(seen.contains(s + x), "nie zu sehen: " + s + " " + x);

        // Wer schon „Heute“ eingerichtet hat, behält Auswahl und Reihenfolge.
        List<String> home = new ArrayList<>(Arrays.asList("Hinweise", "Fremd", "Windel nass", "Flasche", "Musik"));
        Menus.sort(home);
        check(home.equals(Arrays.asList("Flasche", "Windel nass", "Musik", "Hinweise", "Fremd")), "Reihenfolge " + home);

        // Empfehlung passend zum Alter braucht keine Ausnahmen, eine andere schon.
        List<String> diary = new ArrayList<>(), shown = new ArrayList<>(Arrays.asList("x")), hidden = new ArrayList<>(Arrays.asList("y"));
        Menus.apply(3, 100, home, diary, shown, hidden);
        check(home.equals(Menus.today(3)) && diary.equals(Menus.diary(3)) && shown.isEmpty() && hidden.isEmpty(), "eigene Stufe");
        Menus.apply(3, 40, home, diary, shown, hidden);
        for (String x : home) check(Menus.fits(x, 40, shown), "nicht sichtbar " + x);
        check(shown.contains("Stundenplan") && hidden.contains("Töpfchen") && !hidden.contains("Hobbys"), "andere Stufe " + shown + hidden);
        Menus.apply(0, -1, home, diary, shown, hidden);
        check(shown.isEmpty() && hidden.contains("Stundenplan") && !hidden.contains("Hebamme"), "ohne Geburtstag " + hidden);
        check(Menus.fits("Flasche", 100, Arrays.asList("Flasche")) && !Menus.fits("Flasche", 100, none), "selbst eingeschaltet");
        System.out.println("Fehler: " + bad);
    }
}
