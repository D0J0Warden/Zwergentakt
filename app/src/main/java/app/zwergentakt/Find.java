package app.zwergentakt;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Sucht in allen Einträgen eines Kindes oder einer Familie und beschreibt sie in Worten. Auch der Papierkorb nutzt das. */
final class Find {
    /** Wo eine Art von Einträgen steht: Name wie in Menus, danach die Seite. */
    private static final Map<String, Object[]> PLACES = new HashMap<>();

    private static void put(String name, int tab, String... kinds) {
        for (String k : kinds) PLACES.put(k, new Object[] {name, tab});
    }

    static {
        put("To-do-Liste", MainActivity.HABITS, Thing.HABIT);
        put("Töpfchen", MainActivity.POTTY, Thing.POTTY);
        put("Bildkarten", MainActivity.CARDS, Thing.ROUTINE);
        put("Wörter und Sprüche", MainActivity.WORDS, Thing.WORD, Thing.QUOTE);
        put("Kita", MainActivity.DAYCARE, Thing.PACK, Thing.CLOSED, Thing.PICKUP, Thing.PAPER);
        put("Stundenplan", MainActivity.SCHOOL, Thing.SCHOOL);
        put("Hausaufgaben und Arbeiten", MainActivity.TASKS, Thing.TASK);
        put("Aufgaben und Sterne", MainActivity.CHORES, Thing.CHORE, Thing.REWARD);
        put("Taschengeld", MainActivity.MONEY, Thing.MONEY, Thing.ALLOWANCE);
        put("Medienzeit", MainActivity.MEDIA, Thing.MEDIA, Thing.LIMIT);
        put("Wunschliste", MainActivity.WISHES, Thing.WISH);
        put("Hobbys", MainActivity.HOBBIES, Thing.HOBBY);
        put("Album", MainActivity.ALBUM, Thing.MEMORY);
        put("Zeit für mich", MainActivity.ME, Thing.TREAT, Thing.PAUSE);
        put("Impfausweis", MainActivity.PASS, Thing.SHOT, Thing.PASS);
        put("Hebamme", MainActivity.MIDWIFE, Thing.MIDWIFE, Thing.QUESTION, Thing.ADVICE);
        put("Eigene Kacheln", MainActivity.TILES, Thing.TILE);
        put("Familienpinnwand", MainActivity.BOARD, Thing.PIN);
        put("Aufgabenverteilung", MainActivity.JOBS, Thing.JOB);
        put("Abstimmungen", MainActivity.POLLS, Thing.POLL);
        put("Elternabende und Fristen", MainActivity.EVENINGS, Thing.EVENING, Thing.DUE);
        put("Einkaufslisten", MainActivity.SHOP, Thing.SHOP);
        put(DinnerPage.NAME, MainActivity.DINNER, Thing.DINNER, Thing.RECIPE);
        put(BinPage.NAME, MainActivity.BINS, Thing.BIN);
        put("Speiseplan", MainActivity.MEALS, Thing.MEAL);
        put("Schulferien", MainActivity.HOLIDAYS, Thing.OFF);
        put(AboutPage.NAME, MainActivity.ABOUT, Thing.LIKES, Thing.TRAIT);
        put("Notfallkarte", MainActivity.EMERGENCY, Thing.INFO);
        put("Alle Termine", MainActivity.DATES, Thing.DATE, Thing.BIRTH);
        put(GiftPage.NAME, MainActivity.GIFTS, Thing.GIFT);
        put("Budgetplaner", MainActivity.BUDGET, Thing.BUDGET, Thing.COST, Thing.FIXED);
        put(Place.FAMILY, MainActivity.LINKS, Thing.LETTER);
        put("Reise-Packlisten", MainActivity.TRIP, Thing.TRIP, Thing.GEAR);
    }

    static final class Hit {
        final Store store;
        final Item item;
        /** Bereich, wie er im Menü heißt. */
        final String place;
        final String title, below;
        /** Zeitpunkt zum Sortieren, 0 = ohne Tag. */
        final long at;
        /** Seite, -1 = Eintrag direkt öffnen. */
        final int tab;

        Hit(Store store, Item item, String place, String title, String below, long at, int tab) {
            this.store = store;
            this.item = item;
            this.place = place;
            this.title = title;
            this.below = below;
            this.at = at;
            this.tab = tab;
        }
    }

    private Find() {}

    /** Alles, was dieses Handy sehen darf. */
    static List<Hit> all(Store s, ZoneId z) {
        List<Hit> l = new ArrayList<>();
        if (s.sees(Rights.SLEEP)) for (SleepMath.Sleep x : s.sleeps) add(l, of(s, x, z));
        // Das To-do selbst ist zu finden, jedes Häkchen einzeln wäre zu viel.
        for (Event x : s.seenEvents()) if (!Done.is(x)) add(l, of(s, x, z));
        for (Appointment x : s.seenAppointments()) add(l, of(s, x, z));
        if (s.sees(Rights.STOCK)) for (Stock x : s.stock) add(l, of(s, x, z));
        for (Thing x : s.things) if (s.sees(Rights.area(x))) add(l, of(s, x, z));
        return l;
    }

    private static void add(List<Hit> l, Hit h) {
        if (h != null) l.add(h);
    }

    /** null = nichts, was jemand eingetragen hat. */
    static Hit of(Store s, Item i, ZoneId z) {
        if (i instanceof SleepMath.Sleep) {
            SleepMath.Sleep x = (SleepMath.Sleep) i;
            return new Hit(s, i, "Schlaf", T.t("Schlaf"), T.t("{0} bis {1}", Ui.clock(x.start), x.end == 0 ? "…" : Ui.clock(x.end)) + (x.mood == 0 ? "" : ", " + T.t(Mood.NAMES[x.mood])), x.start, -1);
        }
        if (i instanceof Event) {
            Event x = (Event) i;
            return !Edition.has(Event.NAMES[x.type]) ? null : new Hit(s, i, "Tagebuch", x.name(), x.detail(), x.at, -1);
        }
        if (i instanceof Appointment) {
            Appointment x = (Appointment) i;
            if (Dates.veiled(x, System.currentTimeMillis())) return new Hit(s, i, "Termine", T.t(Dates.PRIVATE), "", x.at, -1);
            return new Hit(s, i, "Termine", Visit.label(x.title), join(Visit.detail(x.title), x.note), x.at, -1);
        }
        if (i instanceof Stock) {
            Stock x = (Stock) i;
            return x.kind == Stock.USE ? null : new Hit(s, i, "Vorrat und Inventar", x.title.isEmpty() ? T.t(Stock.KINDS[x.kind]) : x.title, Event.number(x.amount), x.at, MainActivity.STOCK);
        }
        Thing x = (Thing) i;
        Object[] p = PLACES.get(x.kind);
        if (p == null || !Edition.has((String) p[0])) return null;
        String title = T.t(x.title), below = x.text;
        switch (x.kind) {
            case Thing.TASK:
                if (Exams.is(x)) p = new Object[] {"Klassenarbeiten und Prüfungen", MainActivity.EXAMS};
                List<String> topics = new ArrayList<>();
                for (Exams.Topic t : Exams.topics(x)) topics.add(t.name);
                below = join(x.text, Exams.is(x) ? String.join(", ", topics) : "");
                break;
            case Thing.SCHOOL:
                title = LifePage.shortDay(x.state - 1);
                below = join(x.text.replace("\n", ", "), x.log.replace("\n", ", "));
                break;
            case Thing.EVENING:
                below = join(x.text.trim(), x.log);
                break;
            case Thing.POTTY:
                title = T.t("Töpfchen");
                break;
            case Thing.SHOP:
                below = T.t(x.log);
                break;
            case Thing.RECIPE:
                title = T.t("Rezept: {0}", x.title);
                below = join(x.log.replace("\n", ", "), x.text);
                break;
            case Thing.BIN:
                title = Bins.name(x);
                below = "";
                break;
            case Thing.DINNER:
                below = join(x.text, x.log.replace("\n", ", "));
                break;
            case Thing.POLL:
                below = x.text.replace("\n", ", ");
                break;
            case Thing.SHOT:
                title = T.t("Impfung");
                below = join(x.text, x.log);
                break;
            case Thing.PASS:
                title = T.t("Impfausweis");
                break;
            case Thing.MONEY:
                below = join(x.text, LifePage.euro((long) x.value));
                break;
            case Thing.DATE:
                // Was ein Kinderhandy nicht zeigt, findet dort auch die Suche nicht.
                if (!Dates.sees(x, s.me, s.role)) return null;
                if (Dates.veiled(x, System.currentTimeMillis())) title = T.t(Dates.PRIVATE);
                else below = join(x.text.replace("\n", ", "), Dates.note(x));
                break;
            case Thing.BIRTH:
                title = T.t("Geburtstag: {0}", x.title);
                below = join(LocalDate.ofEpochDay(x.at).format(T.date(Birthdays.year(x) ? "d. MMMM yyyy" : "d. MMMM")), s.role == Role.CHILD ? "" : Birthdays.note(x));
                break;
            case Thing.TRAIT:
                Thing who = null;
                for (Thing t : s.things) if (t.kind.equals(Thing.PERSON) && t.id.equals(x.log)) who = t;
                if (who == null) return null;
                title = T.t("{0}: {1}", who.title, title);
                break;
            case Thing.GIFT:
                below = join(T.t(x.text), x.log.trim().replace("\n", ", "));
                break;
            case Thing.BUDGET:
                below = x.count > 0 ? T.t("{0} im Monat", LifePage.euro(x.count)) : "";
                break;
            case Thing.COST:
            case Thing.FIXED:
                // In text steht nur das Ende als Zahl.
                if (title.isEmpty()) title = T.t(x.state == Budget.IN ? "Einnahme" : "Ausgabe");
                below = LifePage.euro(x.count);
                break;
            case Thing.TRIP:
                below = x.count > 0 ? T.t("{0} Tage", x.count) : "";
                break;
            case Thing.GEAR:
                below = T.t(x.text);
                break;
            case Thing.HABIT:
            case Thing.CHORE:
            case Thing.JOB:
            case Thing.HOBBY:
            case Thing.TILE:
            case Thing.LIMIT:
            case Thing.ALLOWANCE:
                // Darin stehen Angaben für die App, keine Worte.
                below = "";
                break;
            default:
        }
        if (title.trim().isEmpty()) title = T.t((String) p[0]);
        return new Hit(s, i, (String) p[0], title, below, time(x, z), (Integer) p[1]);
    }

    /** Things kennen je nach Art Tage oder Zeitpunkte. */
    static long time(Thing x, ZoneId z) {
        if (x.kind.equals(Thing.HABIT) || x.at <= 0) return 0;
        return x.at < 1_000_000 ? LocalDate.ofEpochDay(x.at).atTime(12, 0).atZone(z).toInstant().toEpochMilli() : x.at;
    }

    private static String join(String a, String b) {
        return a.isEmpty() ? b : b.isEmpty() ? a : a + "\n" + b;
    }

    static String day(Hit h, ZoneId z) {
        return h.at == 0 ? "" : Instant.ofEpochMilli(h.at).atZone(z).format(T.date("d. MMMM yyyy"));
    }

    /** Alle Wörter müssen vorkommen, egal wo. Auch Tage wie „12. März“ und Bereiche lassen sich suchen. */
    static List<Hit> search(List<Hit> all, String query, ZoneId z) {
        String[] words = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        List<Hit> out = new ArrayList<>();
        if (query.trim().isEmpty()) return out;
        for (Hit h : all) {
            String s = (h.title + " " + h.below + " " + T.t(h.place) + " " + h.item.by).toLowerCase(Locale.ROOT);
            boolean fits = true, asked = false;
            for (String w : words) {
                if (s.contains(w)) continue;
                // Den Tag erst ausschreiben, wenn der Rest nicht genügt, das ist bei Tausenden Einträgen spürbar.
                if (!asked) {
                    asked = true;
                    s += " " + day(h, z).toLowerCase(Locale.ROOT) + (h.at == 0 ? "" : " " + Instant.ofEpochMilli(h.at).atZone(z).format(T.date("d.M.yyyy")));
                }
                if (s.contains(w)) continue;
                fits = false;
                break;
            }
            if (fits) out.add(h);
        }
        out.sort((a, b) -> Long.compare(b.at, a.at));
        return out;
    }
}
