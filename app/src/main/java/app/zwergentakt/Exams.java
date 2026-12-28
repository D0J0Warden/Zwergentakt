package app.zwergentakt;

import java.util.ArrayList;
import java.util.List;

/** Klassenarbeiten und Prüfungen mit Lernplan. Sie sind Einträge der Art TASK, dieselben wie bis 3.15 unter „Hausaufgaben und Arbeiten“. */
final class Exams {
    /** Thing.state, 0 ist die Hausaufgabe. Handys vor 4.0 zeigen alles ab 2 als Hausaufgabe. */
    static final String[] NAMES = {"Klassenarbeit", "Test", "Referat", "Mündliche Prüfung", "Abschlussprüfung"};
    private static final String DONE = "✓";

    private Exams() {}

    static boolean is(Thing t) {
        return t.kind.equals(Thing.TASK) && t.state > 0;
    }

    static String type(Thing t) {
        return NAMES[Math.max(1, Math.min(NAMES.length, t.state)) - 1];
    }

    /** Ein Thema zum Lernen. Erledigte stehen als „✓Tag Thema“ in Thing.log. */
    static final class Topic {
        final String name;
        /** Tag, an dem es gelernt wurde, 0 = noch offen. */
        final long done;

        Topic(String name, long done) {
            this.name = name;
            this.done = done;
        }
    }

    static List<Topic> topics(Thing t) {
        List<Topic> out = new ArrayList<>();
        for (String s : Life.lines(t.log)) {
            boolean done = s.matches(DONE + "\\d{1,7} .+");
            int gap = s.indexOf(' ');
            out.add(done ? new Topic(s.substring(gap + 1), Long.parseLong(s.substring(1, gap))) : new Topic(s, 0));
        }
        return out;
    }

    private static void save(Thing t, List<Topic> list) {
        List<String> l = new ArrayList<>();
        for (Topic x : list) l.add(x.done == 0 ? x.name : DONE + x.done + " " + x.name);
        t.log = String.join("\n", l);
    }

    static void toggle(Thing t, String name, long day) {
        List<Topic> list = topics(t);
        for (int i = 0; i < list.size(); i++) {
            if (!list.get(i).name.equals(name)) continue;
            list.set(i, new Topic(name, list.get(i).done == 0 ? day : 0));
            break;
        }
        save(t, list);
    }

    /** Neue Liste, gelernte Themen mit gleichem Namen bleiben abgehakt. */
    static void topics(Thing t, List<String> names) {
        List<Topic> old = topics(t), list = new ArrayList<>();
        for (String n : new java.util.LinkedHashSet<>(names)) {
            long done = 0;
            for (Topic x : old) if (x.name.equals(n)) done = x.done;
            list.add(new Topic(n, done));
        }
        save(t, list);
    }

    /**
     * Was an diesem Tag zu lernen ist: Die offenen Themen verteilen sich gleichmäßig auf die Tage bis zur Arbeit.
     * Bleibt etwas liegen, rückt es von selbst auf die übrigen Tage.
     */
    static List<String> today(Thing t, long day) {
        List<String> out = new ArrayList<>();
        if (!is(t) || t.count != 0 || t.at <= day) return out;
        int open = 0, now = 0;
        List<Topic> all = topics(t);
        for (Topic x : all) {
            if (x.done == 0) open++;
            else if (x.done == day) now++;
        }
        long left = t.at - day, share = (open + now + left - 1) / left - now;
        for (Topic x : all) if (x.done == 0 && out.size() < share) out.add(x.name);
        return out;
    }

    /** Offene Arbeiten nach Tag. */
    static List<Thing> open(List<Thing> all) {
        List<Thing> l = Life.open(all);
        l.removeIf(t -> !is(t));
        return l;
    }

    /** Noten wie „2“, „2,5“ oder „2-“ in Zehnteln, 0 = keine, -1 = unverständlich. Notenpunkte bis 15 gehen auch. */
    static int grade(String s) {
        String x = s.trim().replace(',', '.').replace('–', '-').replace('−', '-');
        if (x.isEmpty()) return 0;
        if (x.matches("[1-6]\\+")) return Math.max(7, Integer.parseInt(x.substring(0, 1)) * 10 - 3);
        if (x.matches("[1-6]-")) return Integer.parseInt(x.substring(0, 1)) * 10 + 3;
        if (!x.matches("\\d{1,2}(\\.\\d{1,2})?")) return -1;
        double v = Double.parseDouble(x);
        return v <= 0 || v > 15 ? -1 : (int) Math.round(v * 10);
    }
}
