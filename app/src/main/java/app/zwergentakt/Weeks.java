package app.zwergentakt;

import java.time.LocalDate;
import java.util.List;

/** Inhalte und Rechnungen für die ersten Wochen nach der Geburt. Ohne Android-Klassen, damit es sich auf dem PC testen lässt. Texte selbst geschrieben, jede Angabe mit Quelle. */
final class Weeks {
    private static final String GOV = "familienportal.de", LIST = "https://familienportal.de/resource/blob/197878/0404940b5d1f219416f0705e0ac74671/pdf-checkliste-nach-der-geburt-data.pdf";
    private static final String HEALTH = "gesund.bund.de", REST = "https://gesund.bund.de/wege-im-gesundheitswesen/nach-der-geburt/wochenbett";
    private static final String MSD = "https://www.msdmanuals.com/de/heim/gesundheitsprobleme-von-frauen/versorgung-nach-der-geburt/%C3%BCbersicht-%C3%BCber-die-versorgung-nach-der-geburt";
    static final String MIDWIFE_URL = "https://gesund.bund.de/unterstuetzung-fuer-familien-nach-der-geburt", OFFICE_URL = LIST;

    /** Behördengang oder Termin: Kennung ist der deutsche Name. weeks und months = Frist ab Geburt, beide 0 = keine feste. */
    static final class Task {
        final String name, text;
        final int weeks, months;

        Task(String name, String text, int weeks, int months) {
            this.name = name;
            this.text = text;
            this.weeks = weeks;
            this.months = months;
        }

        /** Letzter Tag der Frist oder null. */
        LocalDate due(LocalDate born) {
            return weeks > 0 ? born.plusWeeks(weeks) : months > 0 ? born.plusMonths(months) : null;
        }
    }

    static final Task[] TASKS = {
            new Task("Geburt beim Standesamt melden", "Nach einer Geburt in Klinik oder Geburtshaus erledigt das meist die Einrichtung, ihr nennt nur den Namen. Nach einer Hausgeburt geht ihr selbst hin.", 1, 0),
            new Task("Krankenkasse Bescheid geben", "Dein Baby ist dann rückwirkend ab der Geburt versichert.", 0, 2),
            new Task("Elterngeld beantragen", "Es wird höchstens drei Monate rückwirkend gezahlt.", 0, 3),
            new Task("Kindergeld beantragen", "Oft kommt vorher ein Schreiben der Familienkasse. Darauf könnt ihr warten.", 0, 6),
            new Task("Elternzeit anmelden", "Beim Arbeitgeber, spätestens sieben Wochen vor dem Beginn.", 0, 0),
            new Task("Kinderarztpraxis suchen", "Die U2 ist am 3. bis 10. Lebenstag, die U3 in der 4. bis 5. Woche.", 0, 0),
            new Task("Nachsorge in der Frauenarztpraxis", "Üblich ist sie etwa drei bis acht Wochen nach der Geburt.", 8, 0),
            new Task("Rückbildungskurs suchen", "Beginn etwa acht Wochen nach der Geburt. Frag die Hebamme, wann es für dich passt.", 0, 0),
            new Task("Vaterschaft und Sorge klären", "Nur wenn ihr nicht verheiratet seid. Hilfe gibt es kostenlos beim Jugendamt.", 0, 0)};

    /** Was in dieser Fassung zu erledigen ist: ohne medizinische Teile bleiben Ämter und Anträge. */
    static List<Task> tasks() {
        List<Task> l = new java.util.ArrayList<>(java.util.Arrays.asList(TASKS));
        if (!Edition.medical) l.removeIf(t -> t.name.contains("praxis") || t.name.startsWith("Rückbildung"));
        return l;
    }

    /** Wissenswertes für die Lebenstage from bis to. */
    static final class Fact {
        final String emoji, name, text, source, url;
        final int from, to;

        Fact(String emoji, String name, String text, int from, int to, String source, String url) {
            this.emoji = emoji;
            this.name = name;
            this.text = text;
            this.from = from;
            this.to = to;
            this.source = source;
            this.url = url;
        }
    }

    private static final String CHILD = "kindergesundheit-info.de", WEIGHT = "https://www.kindergesundheit-info.de/themen/ernaehrung/0-12-monate/gewichtsentwicklung/";
    static final Fact[] FACTS = {
            new Fact("⚖️", "Erst leichter, dann schwerer", "In den ersten Tagen nehmen Babys etwas ab. Nach etwa einer Woche, spätestens um den zehnten Tag, ist das Geburtsgewicht meist wieder erreicht.", 0, 14, CHILD, WEIGHT),
            new Fact("📈", "So viel Zunahme ist üblich", "In den ersten beiden Monaten sind es etwa 170 bis 330 Gramm pro Woche.", 10, 61, CHILD, WEIGHT),
            new Fact("🧷", "Trinkt dein Baby genug?", "Fünf oder mehr nasse Windeln am Tag und heller Urin sind ein gutes Zeichen, sobald genug Milch fließt.", 4, 120, "gesund-ins-leben.de", "https://www.gesund-ins-leben.de/fuer-familien/das-1-lebensjahr/habe-ich-genug-milch-beim-stillen/"),
            new Fact("🌱", "Der Nabel", "Der Rest der Nabelschnur trocknet ein und fällt nach etwa zwei Wochen ab. Halte ihn sauber und trocken und klappe die Windel darunter um.", 0, 21, CHILD, "https://www.kindergesundheit-info.de/themen/entwicklung/0-12-monate/babys-pflege/nabelpflege/"),
            new Fact("💧", "Tränen ohne Grund", "Der Babyblues in den ersten Tagen ist häufig und geht von allein vorbei. Bleibt die Traurigkeit länger als zwei Wochen, sprich mit der Hebamme oder einer Praxis.", 0, 42, HEALTH, REST),
            new Fact("🛌", "Wochenbett heißt ausruhen", "Der Körper braucht etwa sechs bis acht Wochen. Der Abwasch zählt nicht zur Rückbildung, den darf der Besuch machen.", 0, 56, HEALTH, REST),
            new Fact("🤝", "Frühe Hilfen", "Kostenlose Unterstützung für Familien von der Schwangerschaft bis zum dritten Geburtstag. Niemand muss dafür ein Problem beweisen.", 0, 1095, HEALTH, MIDWIFE_URL)};

    /** Wann Hilfe nötig ist. */
    static final Fact[] ALARMS = {
            new Fact("🚑", "Sofort die 112", "Brustschmerzen, Atemnot, eine sehr starke Blutung, das Baby atmet schlecht oder jemand ist nicht ansprechbar. Auch wenn du Angst hast, dir oder dem Baby etwas anzutun.", 0, 1095, HEALTH, REST),
            new Fact("👶", "Beim Baby gleich in die Praxis", "Fieber ab 38 Grad, dein Baby trinkt nicht, ist schlapp oder kaum zu wecken, hat einen Ausschlag oder kaum nasse Windeln. Ist die Praxis zu: 116 117.", 0, 91, HEALTH, "https://gesund.bund.de/fieber-bei-kindern"),
            new Fact("🌱", "Beim Nabel nachfragen", "Er ist gerötet oder geschwollen oder es tritt Flüssigkeit aus. Zeig ihn der Hebamme oder der Praxis.", 0, 42, CHILD, "https://www.kindergesundheit-info.de/themen/entwicklung/0-12-monate/babys-pflege/nabelpflege/"),
            new Fact("🩺", "Bei der Mutter gleich in die Praxis", "Länger als zwei Stunden jede Stunde eine volle Binde, große Blutklumpen, übel riechender Ausfluss, Fieber ab 38 Grad, Schmerzen beim Wasserlassen oder im Bauch, ein geschwollenes schmerzendes Bein, eine rote schmerzende Brust oder eine veränderte Kaiserschnittnarbe.", 0, 84, "MSD Manual", MSD)};

    private Weeks() {}

    /** Lebenstag, der Tag der Geburt ist der erste. */
    static int day(LocalDate born, LocalDate today) {
        return (int) (today.toEpochDay() - born.toEpochDay()) + 1;
    }

    static boolean done(List<Thing> all, Task t) {
        return entry(all, t) != null;
    }

    private static Thing entry(List<Thing> all, Task t) {
        for (Thing x : Life.of(all, Thing.FIRST)) if (x.title.equals(t.name)) return x;
        return null;
    }

    static void toggle(List<Thing> all, Task t, long now) {
        if (all.removeIf(x -> x.kind.equals(Thing.FIRST) && x.title.equals(t.name))) return;
        Thing x = new Thing();
        x.kind = Thing.FIRST;
        x.title = t.name;
        x.at = now;
        all.add(x);
    }

    /** Die erste offene Aufgabe, deren Frist in den nächsten sieben Tagen endet, sonst null. */
    static Task urgent(List<Thing> all, LocalDate born, LocalDate today) {
        Task best = null;
        for (Task t : tasks()) {
            LocalDate due = t.due(born);
            if (due == null || done(all, t) || today.isAfter(due) || today.plusDays(7).isBefore(due)) continue;
            if (best == null || due.isBefore(best.due(born))) best = t;
        }
        return best;
    }

    /** Geburtsgewicht in Kilogramm: der erste Eintrag bis zum zweiten Lebenstag, sonst 0. */
    static double born(List<Event> events, LocalDate born, java.time.ZoneId z) {
        long end = born.plusDays(2).atStartOfDay(z).toInstant().toEpochMilli(), first = Long.MAX_VALUE;
        double kilo = 0;
        for (Event e : events) {
            if (e.type != Event.WEIGHT || e.at >= end || e.at >= first) continue;
            first = e.at;
            kilo = e.value;
        }
        return kilo;
    }
}
