package app.zwergentakt;

import java.nio.file.*;
import java.nio.file.Files;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

/** Sprachen: jeder Text übersetzt, Platzhalter und Datumsmuster gültig, gespeicherte Daten bleiben deutsch. */
public class L {
    static int bad;

    static void check(boolean ok, String what) {
        if (ok) return;
        bad++;
        System.out.println("FEHLER " + what);
    }

    static List<String> marks(String s) {
        List<String> l = new ArrayList<>();
        Matcher m = Pattern.compile("\\{\\d\\}|%0?\\d?[ds]|%\\.1f").matcher(s);
        while (m.find()) l.add(m.group());
        Collections.sort(l);
        return l;
    }

    public static void main(String[] a) throws Exception {
        Path root = Paths.get(a.length > 0 ? a[0] : System.getProperty("user.home") + "/sz");
        Set<String> used = new TreeSet<>();
        Pattern call = Pattern.compile("(?:T\\.(?:t|date)\\(|Ui\\.icon\\(a, [\\w.]+, )\"((?:[^\"\\\\]|\\\\.)*)\"");
        for (Path p : java.util.stream.Stream.concat(Files.walk(root.resolve("app/src/main/java")), java.util.stream.Stream.concat(Files.walk(root.resolve("app/src/github/java")), Files.walk(root.resolve("desktop/app")))).filter(f -> f.toString().endsWith(".java")).collect(Collectors.toList())) {
            Matcher m = call.matcher(new String(Files.readAllBytes(p), "UTF-8"));
            while (m.find()) used.add(m.group(1).replace("\\\"", "\"").replace("\\n", "\n"));
            // Namen und Beschreibungen von Zeilen übersetzt erst die Zeile selbst.
            String text = new String(Files.readAllBytes(p), "UTF-8");
            if (p.endsWith("Spots.java")) {
                m = Pattern.compile("\\b(?:look|act|go)\\([\\w.]+, \"([^\"]*)\"").matcher(text);
                int found = 0;
                while (m.find()) {
                    used.add(m.group(1));
                    found++;
                }
                check(found > 30, "Texte der geführten Erklärung gefunden: " + found);
            }
            // Zwei gleiche Nummern ließen „Einlesen“ einmal die gewählte Datei überschreiben.
            if (p.endsWith("MainActivity.java") && !p.toString().contains("desktop")) {
                m = Pattern.compile("= (\\d+)").matcher(text.substring(text.indexOf("SAVE_BACKUP = "), text.indexOf("interface TimeCallback")));
                Set<String> codes = new HashSet<>();
                int n = 0;
                for (; m.find(); n++) codes.add(m.group(1));
                check(n > 20 && codes.size() == n, "jede Dateiauswahl hat ihre eigene Nummer: " + codes.size() + " von " + n);
            }
            if (p.endsWith("SettingsPage.java")) {
                m = Pattern.compile("\"([^\"]*)\"").matcher(text.substring(text.indexOf("TOPICS = {"), text.indexOf("}};")));
                while (m.find()) used.add(m.group(1));
            }
            if (p.endsWith("Updates.java") || p.endsWith("Rescue.java")) {
                m = Pattern.compile("ABOUT = \"([^\"]*)\"").matcher(text);
                while (m.find()) used.add(m.group(1));
            }
            // Hier steht vieles in Listen, die erst die Zeile oder das Fenster übersetzt.
            if (Pattern.matches("(BuyPage|Theater|BinPage|Budget|BudgetPage|Dates|DatesPage|Trip|TripPage|Take|Capture|Attach|Switches|FindPage|Film|Cal|Find|Place|PlacePage|LinkPage|Handover|ShieldPage)\\.java", p.getFileName().toString()) && !p.toString().contains("desktop")) {
                m = Pattern.compile("(?<!T\\.t\\()\"((?=[A-ZÄÖÜ„])[^\"\\\\]*[a-zäöü][^\"\\\\]*)\"").matcher(text);
                while (m.find()) if (!m.group(1).matches("PRODID.*|KEY.*|HH:mm|Zwergentakt-.*")) used.add(m.group(1));
            }
            if (p.endsWith("StartPage.java")) {
                m = Pattern.compile("String [A-Z]+ = \"([^\"]*)\"").matcher(text);
                while (m.find()) used.add(m.group(1).replace("\\n", "\n"));
            }
            if (p.endsWith("Fresh.java")) {
                m = Pattern.compile("\\{\"[0-9.]+\", \"\\w?\", \"[^\"]+\", \"([^\"]*)\", \"([^\"]*)\"\\}").matcher(text);
                int found = 0;
                while (m.find()) {
                    used.add(m.group(1));
                    used.add(m.group(2));
                    found++;
                }
                check(found > 0, "Texte des Fensters nach einem Update gefunden: " + found);
            }
            if (p.endsWith("Sources.java")) {
                m = Pattern.compile("new Source\\(\"\\w+\", \"([^\"]*)\"").matcher(text);
                while (m.find()) used.add(m.group(1));
            }
            if (p.endsWith("MorePage.java") || p.endsWith("TodayPage.java") || p.endsWith("LifePage.java") || p.endsWith("ParentLock.java") || p.endsWith("Notes.java") || p.endsWith("HobbyPage.java")) {
                m = Pattern.compile("(?:entry|r\\.add|Group|page|Entry|head|plain|event)\\((?:page, )?((?:\"[^\"]*\"(?:, )?)+)|String\\[\\](?: \\w+ =)? \\{([^}]*)\\}").matcher(text);
                while (m.find()) {
                    Matcher q = Pattern.compile("\"([^\"]*)\"").matcher(m.group(1) != null ? m.group(1) : m.group(2));
                    while (q.find()) {
                        // Bildkarten beginnen mit einem Emoji.
                        String x = q.group(1).replaceFirst("^[^\\p{L}\\p{N}]+ ", "");
                        if (x.matches(".*\\p{L}.*")) used.add(x);
                    }
                }
            }
        }
        for (String[] s : new String[][] {Event.NAMES, Event.SYMPTOMS, Event.MEASURES, Stock.KINDS, Stock.PLACES, Synth.NAMES, Alarm.REPEATS, Mood.NAMES})
            for (String x : s) if (!x.isEmpty()) used.add(x);
        Collections.addAll(used, DinnerPage.SLOTS);
        Collections.addAll(used, Bins.KINDS);
        used.add(Bins.HOME);
        Collections.addAll(used, Theater.MODES);
        Collections.addAll(used, World.SEASONS);
        Collections.addAll(used, Shade.NAMES);
        Collections.addAll(used, HandView.NAMES);
        Collections.addAll(used, HandView.HOW);
        for (World x : World.ALL) used.add(x.name);
        for (Tales.Tale x : Tales.ALL) {
            Collections.addAll(used, x.title, x.about);
            for (Tales.Page y : x.pages) used.add(y.text);
        }
        Collections.addAll(used, Album.EVENTS);
        Collections.addAll(used, Hand.NAMES);
        for (String[][] l : new String[][][] {AboutPage.KIDS, AboutPage.ADULTS}) for (String[] x : l) used.add(x[0]);
        for (Rights.Area x : Rights.AREAS) Collections.addAll(used, x.name, x.group);
        Collections.addAll(used, Role.NAMES);
        Collections.addAll(used, Role.TEXTS);
        Collections.addAll(used, Menus.STAGES);
        Collections.addAll(used, Menus.TODAY);
        Collections.addAll(used, Track.NAMES);
        Collections.addAll(used, Track.TEXTS);
        Collections.addAll(used, Need.NAMES);
        Collections.addAll(used, Need.TEXTS);
        for (Limits.Row r : Limits.ROWS) used.addAll(Arrays.asList(r.title, r.text));
        used.addAll(Arrays.asList(Limits.GROUPS));
        used.addAll(Arrays.asList("Idee", "Besorgt", "Verschenkt", "EEEE, d. MMMM yyyy"));
        for (String[] s : Album.IDEAS) used.add(s[0]);
        Collections.addAll(used, PassReader.OTHER);
        Collections.addAll(used, Learn.REASONS);
        Collections.addAll(used, Where.ALWAYS, Where.SMALL);
        for (Where.Topic x : Where.TOPICS) Collections.addAll(used, x.name, x.now, x.doctor, x.home);
        for (Weeks.Task x : Weeks.TASKS) Collections.addAll(used, x.name, x.text);
        for (Weeks.Fact[] l : new Weeks.Fact[][] {Weeks.FACTS, Weeks.ALARMS}) for (Weeks.Fact x : l) Collections.addAll(used, x.name, x.text);
        for (String[] p : PassReader.PRODUCTS) if (PassReader.series(p[1]) == null) used.add(p[1]);
        for (Me.Idea x : Me.IDEAS) Collections.addAll(used, x.title, x.text);
        for (int early : new int[] {0, 60}) {
            SleepMath.Settings s = new SleepMath.Settings();
            for (int month : new int[] {1, 6}) {
                s.birthDay = LocalDate.of(2026, month, 5).toEpochDay();
                s.dueDay = s.birthDay + early;
                for (Vaccines.Dose d : Vaccines.of(s)) {
                    used.add(d.name);
                    if (!d.note.isEmpty()) used.add(d.note);
                }
            }
        }
        check(T.t("{0} Tage", 3).equals("3 Tage") && T.t("Fieber").equals("Fieber") && T.list("links 5 Min").equals("links 5 Min"), "Deutsch bleibt unverändert");
        List<String> dates = Arrays.asList("EE d.M.", "EEEE, d. MMMM", "d. MMMM yyyy", "d.M.yyyy", "d.M.", "EEEE, d.M.", "EE d.M.yyyy, HH:mm", "EE d.M., HH:mm", "d.M. HH:mm");
        for (int i = 1; i < T.CODES.length; i++) {
            String code = T.CODES[i], file = new String(Files.readAllBytes(root.resolve("app/src/main/assets/lang/" + code + ".tsv")), "UTF-8");
            Map<String, String> words = new HashMap<>();
            for (String line : file.split("\n")) {
                String[] p = line.split("\t", -1);
                check(p.length == 2, code + " Zeile " + line);
                check(words.put(p[0].replace("\\n", "\n"), p[1].replace("\\n", "\n")) == null, code + " doppelt " + p[0]);
            }
            for (String k : used) check(words.containsKey(k), code + " fehlt: " + k.replace("\n", "\\n"));
            for (Map.Entry<String, String> e : words.entrySet())
                for (String form : e.getValue().split("¦", -1)) check(marks(form).equals(marks(e.getKey())), code + " Platzhalter: " + e.getKey() + " = " + form);
            T.load(code, file);
            for (String d : dates) System.out.println(code + "  " + LocalDateTime.of(2026, 3, 7, 14, 5).format(T.date(d)));
            StringBuilder n = new StringBuilder();
            for (int k : new int[] {1, 2, 5, 12, 22, 25}) n.append(T.t("{0} Windeln", k)).append(", ");
            System.out.println(code + "  " + n + T.t("{0} Jahre{1}", "1,5", "") + "; " + T.t("{0} vorher", "30 Min") + "; " + T.list("links 5 Min, rechts 10 Min") + "; "
                    + T.list("Fieber, Husten, Eigenes") + "; " + T.t("Impfung: Pneumokokken, 2. Dosis") + "; " + T.t("Geholfen hat: Tragen, Singen"));
            check(!T.t("Impfung: Pneumokokken, 2. Dosis").contains("Dosis") || code.equals("x"), code + " Impfung");
            check(T.t("Anna").equals("Anna"), code + " fremder Text bleibt");
            for (String k : words.keySet()) if (!k.contains("{") && !k.contains("%")) check(T.t(T.t(k)).equals(T.t(k)), code + " doppelt übersetzt: " + k + " = " + T.t(k) + " = " + T.t(T.t(k)));
            for (String k : words.keySet()) if (k.contains("%") && !k.contains("{")) {
                List<Object> args = new ArrayList<>();
                Matcher m = Pattern.compile("%[^ ]*?([dsf])").matcher(k);
                while (m.find()) args.add(m.group(1).equals("d") ? (Object) 5 : m.group(1).equals("f") ? (Object) 1.5 : "x");
                String.format(T.locale(), T.t(k), args.toArray());
            }
            // Schreiben und Lesen in dieser Sprache darf Gespeichertes nicht übersetzen.
            Event e = new Event();
            e.type = Event.SICK;
            e.value = 38.5;
            e.text = "Fieber, Husten";
            check(e.text.equals("Fieber, Husten") && !e.detail().contains("Husten"), code + " Eintrag: " + e.detail());
        }
        T.load("ar", new String(Files.readAllBytes(root.resolve("app/src/main/assets/lang/ar.tsv")), "UTF-8"));
        check(T.t("Ärztlicher Bereitschaftsdienst 116 117").contains("\u200E116 117\u200E"), "ar Rufnummer 116 117");
        for (String n : new String[] {"0800 111 0 550", "+49 (170) 123-45", "38,5 °C", "-18", "§ 18 PStG"}) check(T.t(n).equals("\u200E" + n + "\u200E") && T.t(T.t(n)).equals(T.t(n)), "ar Zahlengruppe " + n);
        check(T.t("20:10").equals("20:10") && T.t("d.M.").equals("d/M"), "ar Uhrzeit und Datum");
        T.load("de", "");
        System.out.println("Texte im Quelltext: " + used.size() + "\nFehler: " + bad);
    }
}
