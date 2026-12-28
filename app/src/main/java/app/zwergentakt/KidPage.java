package app.zwergentakt;

import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Die einfache Ansicht für das eigene Handy oder Tablet eines Kindes, siehe Role.CHILD. Schlaf, Tagebuch und Einstellungen fehlen. */
final class KidPage {
    private KidPage() {}

    /** Seiten, die ein Kind öffnen kann. */
    static boolean open(int tab) {
        // Die Fassung für Google Play richtet sich nur an Erwachsene.
        if (!Edition.medical) return tab == 0;
        switch (tab) {
            case 0:
            case MainActivity.BOARD:
            case MainActivity.JOBS:
            case MainActivity.POLLS:
            case MainActivity.MEALS:
            case MainActivity.HOLIDAYS:
            case MainActivity.EXAMS:
            case MainActivity.SCHOOL:
            case MainActivity.TASKS:
            case MainActivity.CHORES:
            case MainActivity.HABITS:
            case MainActivity.HOBBIES:
            case MainActivity.WISHES:
            case MainActivity.EMERGENCY:
                return true;
            default:
                return false;
        }
    }

    static void draw(MainActivity a, LinearLayout page) {
        String me = a.store.me.isEmpty() ? a.babyName() : a.store.me;
        page.addView(Ui.head(a, T.t("Hallo {0}!", me), 28));
        if (!Edition.medical) {
            a.note(T.t("Dieses Handy hat im gemeinsamen Profil die Rolle „Kind“. Diese Ansicht gibt es nur in der vollständigen Fassung. Eltern können die Rolle auf ihrem Handy ändern."));
            return;
        }
        int stars = Life.stars(a.store.things), open = homework(a), todos = a.life.openHabits().size();
        tile(a, page, "Aufgabenverteilung", "Meine Aufgaben", a.team.myJobs(), MainActivity.JOBS);
        if (todos > 0) tile(a, page, "To-do-Liste", "Heute zu tun", T.t("{0} offen", todos), MainActivity.HABITS);
        tile(a, page, "Aufgaben und Sterne", "Meine Sterne", "⭐ " + stars, MainActivity.CHORES);
        tile(a, page, "Stundenplan", "Stundenplan", a.life.schoolBag(), MainActivity.SCHOOL);
        tile(a, page, "Hausaufgaben und Arbeiten", "Hausaufgaben", open == 0 ? T.t("Nichts offen.") : T.t("{0} offen", open), MainActivity.TASKS);
        tile(a, page, "Klassenarbeiten und Prüfungen", "Klassenarbeiten und Prüfungen", a.school.learning(), MainActivity.EXAMS);
        tile(a, page, "Speiseplan", "Speiseplan", a.school.mealToday(), MainActivity.MEALS);
        tile(a, page, "Schulferien", "Schulferien", a.school.next(), MainActivity.HOLIDAYS);
        tile(a, page, "Familienpinnwand", "Familienpinnwand", a.team.news(), MainActivity.BOARD);
        tile(a, page, "Abstimmungen", "Abstimmungen", a.team.openVotes(), MainActivity.POLLS);
        tile(a, page, "Hobbys", "Hobbys", a.hobbies.soon(), MainActivity.HOBBIES);
        tile(a, page, "Wunschliste", "Wunschliste", null, MainActivity.WISHES);
        tile(a, page, "Notfallkarte", "Notfallkarte", null, MainActivity.EMERGENCY);
        a.note(T.t("Eltern legen auf ihrem Handy fest, wer was sehen und ändern darf."));
    }

    /** Offene Hausaufgaben, Klassenarbeiten haben eine eigene Kachel. */
    private static int homework(MainActivity a) {
        int n = 0;
        for (Thing t : Life.open(a.store.things)) if (!Exams.is(t)) n++;
        return n;
    }

    private static void tile(MainActivity a, LinearLayout page, String look, String name, String text, int tab) {
        LinearLayout row = Ui.row(a), words = Ui.column(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(a, 76));
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        row.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        Look.lead(row, Look.badge(a, look, 48));
        words.addView(Ui.head(a, T.t(name), 19));
        if (text != null) {
            TextView t = Ui.text(a, text, 15, Ui.DIM);
            t.setMaxLines(3);
            words.addView(t, Ui.full(a, 2));
        }
        row.addView(words, Ui.share(a, 0));
        row.setOnClickListener(v -> a.open(tab));
        page.addView(row, Ui.full(a, 10));
    }
}
