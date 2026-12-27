package app.zwergentakt;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Ideen und Rechnen für die Auszeit der Eltern. Alle Texte sind selbst geschrieben. Ohne Android-Klassen, damit es sich auf dem PC testen lässt. */
final class Me {
    static final int[] MINUTES = {5, 15, 30, 60};

    private Me() {}

    static final class Idea {
        final int minutes;
        /** Geht nur, wenn jemand anderes auf das Kind aufpasst. */
        final boolean free;
        final String emoji, title, text;

        Idea(int minutes, boolean free, String emoji, String title, String text) {
            this.minutes = minutes;
            this.free = free;
            this.emoji = emoji;
            this.title = title;
            this.text = text;
        }
    }

    static final Idea[] IDEAS = {
            new Idea(5, false, "☕", "Heißer Kaffee, wirklich heiß", "Oder Tee. Setz dich hin und trink aus, bevor du irgendetwas anderes anfasst."),
            new Idea(5, false, "🪟", "Fenster auf, Schultern runter", "Schau hinaus und such drei Dinge, die sich bewegen. Mehr ist nicht zu tun."),
            new Idea(5, false, "🎶", "Ein Lied nur für dich", "Eines ohne Tiere, Busse und Räder. Leise mitsingen ist erlaubt, tanzen auch."),
            new Idea(5, false, "🍫", "Das gute Versteck", "Hol die Schokolade, von der niemand weiß. Im Sitzen schmeckt sie doppelt."),
            new Idea(5, false, "🧴", "Handcreme mit Zeit", "Jeder Finger einzeln. Deine Hände haben heute schon genug gewickelt."),
            new Idea(5, false, "💬", "Eine Nachricht an jemanden", "Schreib einem Menschen, der dich zum Lachen bringt. Das Kind muss darin nicht vorkommen."),
            new Idea(15, false, "🛋️", "Nichts, aber mit Absicht", "Leg dich aufs Sofa. Die Wäsche läuft nicht weg, sie hatte dazu schon oft Gelegenheit."),
            new Idea(15, false, "📖", "Zehn Seiten", "Ein Buch ohne Pappseiten. Wer einschläft, hat ebenfalls gewonnen."),
            new Idea(15, false, "🤸", "Einmal lang machen", "Strecken, Schultern kreisen, Rücken rund und wieder lang. Nur so weit, wie es sich gut anfühlt."),
            new Idea(15, false, "✏️", "Kritzeln", "Nimm die Buntstifte der Kinder und mal irgendetwas. Kein Kühlschrank muss es je zeigen."),
            new Idea(15, false, "☎️", "Kurz telefonieren", "Mit jemandem, der zuhört. Leise, falls nebenan geschlafen wird."),
            new Idea(15, true, "🚿", "Duschen ohne Publikum", "Mit geschlossener Tür und so lange, bis der Spiegel beschlägt."),
            new Idea(15, true, "🚶", "Einmal um den Block", "Ohne Kinderwagen gehen fühlt sich erst seltsam und dann ziemlich leicht an."),
            new Idea(30, false, "😴", "Auch ein Nickerchen", "Das Kind in seinem Bett, du in deinem, Handy weg. Einen Wecker brauchst du nicht, du hast ja einen mit Stimme."),
            new Idea(30, false, "📺", "Eine Folge", "Deine Serie, nicht die mit den sprechenden Hunden. Eine reicht, zwei verrät niemand."),
            new Idea(30, false, "🧶", "Das angefangene Ding", "Stricken, basteln, schrauben, rätseln: Heute kommt es ein kleines Stück weiter."),
            new Idea(30, false, "🍝", "Kochen, was du magst", "Mit Gewürz und ohne Pürierstab. Du darfst es sogar warm essen."),
            new Idea(30, true, "🛁", "Badewanne", "Ohne Quietscheente. Oder mit, wenn du sie dir selbst aussuchst."),
            new Idea(30, true, "🎧", "Kopfhörer und los", "Lieblingsmusik oder ein Hörbuch und dazu ein Weg, den du nicht kennst."),
            new Idea(60, false, "🎬", "Ein halber Film", "Die zweite Hälfte ist die Verabredung für morgen."),
            new Idea(60, false, "🎲", "Verabredung auf dem Sofa", "Zu zweit ein Spiel oder ein Gespräch ohne das Wort Windel. Wer es zuerst sagt, holt die Getränke."),
            new Idea(60, false, "📷", "Alte Fotos", "Schau dir an, was du früher so gemacht hast. Davon geht manches wieder."),
            new Idea(60, true, "🥐", "Allein ins Café", "Ein Tisch, ein Stuhl, beide Hände frei. Niemand kippt etwas um, höchstens du."),
            new Idea(60, true, "🏊", "Sport, der dir Spaß macht", "Schwimmen, laufen, tanzen. Nach einer Geburt sag vorher deiner Hebamme oder Praxis Bescheid."),
            new Idea(60, true, "👯", "Freunde treffen", "Leute, die noch wissen, wie du ohne Spucktuch auf der Schulter aussiehst.")};

    /** Die Stufe, die in diese Zeit sicher hineinpasst, als Stelle in MINUTES. */
    static int fits(long minutes) {
        int n = 0;
        for (int i = 0; i < MINUTES.length; i++) if (MINUTES[i] <= minutes) n = i;
        return n;
    }

    /** Eigene Ideen zuerst, dann die mitgelieferten. Eigene ohne Zeit passen immer. */
    static List<Idea> offer(int minutes, boolean free, List<Thing> things) {
        List<Idea> l = new ArrayList<>();
        for (Thing t : Life.of(things, Thing.TREAT)) if (t.count == 0 || t.count == minutes) l.add(new Idea(t.count, false, "💛", t.title, ""));
        for (Idea i : IDEAS) if (i.minutes == minutes && (free || !i.free)) l.add(i);
        return l;
    }

    /** Minuten je Person seit Montag, nach Namen. */
    static Map<String, Integer> week(List<Thing> things, long today) {
        long monday = LocalDate.ofEpochDay(today).with(DayOfWeek.MONDAY).toEpochDay();
        Map<String, Integer> m = new TreeMap<>();
        for (Thing t : Life.of(things, Thing.PAUSE)) if (t.at >= monday && t.at <= today) m.merge(t.title, t.count, Integer::sum);
        return m;
    }
}
