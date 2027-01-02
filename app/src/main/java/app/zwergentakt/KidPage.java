package app.zwergentakt;

import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Die einfache Ansicht mit Kacheln für das Handy eines Kindes, siehe Role.CHILD, und für selbst angelegte Rollen. Schlaf, Tagebuch und Einstellungen fehlen. */
final class KidPage {
    private KidPage() {}

    /** Seiten, die sich hier öffnen lassen. Bei eigenen Rollen zählen zusätzlich ihre Rechte. */
    static boolean open(int tab, int role) {
        // Die Fassung für Google Play richtet sich nur an Erwachsene.
        if (!Edition.medical && role == Role.CHILD) return tab == 0;
        switch (tab) {
            case 0:
            case MainActivity.BOARD:
            case MainActivity.JOBS:
            case MainActivity.POLLS:
            case MainActivity.MEALS:
            case MainActivity.DINNER:
            case MainActivity.BINS:
            case MainActivity.HOLIDAYS:
            case MainActivity.EXAMS:
            case MainActivity.SCHOOL:
            case MainActivity.TASKS:
            case MainActivity.CHORES:
            case MainActivity.HABITS:
            case MainActivity.HOBBIES:
            case MainActivity.TRIP:
            case MainActivity.DATES:
            case MainActivity.WISHES:
            case MainActivity.EMERGENCY:
                return true;
            case MainActivity.DIARY:
            case MainActivity.CHECKUPS:
            case MainActivity.SHOP:
            case MainActivity.BUDGET:
            case MainActivity.GIFTS:
                return role != Role.CHILD;
            default:
                return false;
        }
    }

    static void draw(MainActivity a, LinearLayout page) {
        String me = a.store.me.isEmpty() ? a.babyName() : a.store.me;
        LinearLayout head = Ui.row(a);
        head.addView(Ui.head(a, T.t("Hallo {0}!", me), 28), Ui.share(a, 0));
        android.widget.ImageView bell = a.team.bell();
        if (bell != null) head.addView(bell, new LinearLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48)));
        page.addView(head);
        boolean kid = a.store.role == Role.CHILD;
        if (!Edition.medical && kid) {
            a.note(T.t("Dieses Handy hat in der Familie die Rolle „Kind“. Diese Ansicht gibt es nur in der vollständigen Fassung. Eltern können die Rolle auf ihrem Handy ändern."));
            return;
        }
        int stars = Life.stars(a.store.things), open = homework(a), todos = a.life.openHabits().size();
        tile(a, page, "Aufgabenverteilung", Edition.medical ? "Meine Aufgaben" : "Aufgabenverteilung", a.team.myJobs(), MainActivity.JOBS);
        if (todos > 0) tile(a, page, "To-do-Liste", "Heute zu tun", T.t("{0} offen", todos), MainActivity.HABITS);
        tile(a, page, "Aufgaben und Sterne", Edition.medical ? "Meine Sterne" : "Aufgaben und Sterne", "⭐ " + stars, MainActivity.CHORES);
        tile(a, page, "Stundenplan", "Stundenplan", a.life.schoolBag(), MainActivity.SCHOOL);
        tile(a, page, "Hausaufgaben und Arbeiten", "Hausaufgaben", open == 0 ? T.t("Nichts offen.") : T.t("{0} offen", open), MainActivity.TASKS);
        tile(a, page, "Klassenarbeiten und Prüfungen", "Klassenarbeiten und Prüfungen", a.school.learning(), MainActivity.EXAMS);
        tile(a, page, "Speiseplan", "Speiseplan", a.school.mealToday(), MainActivity.MEALS);
        if (a.dinner.any()) tile(a, page, DinnerPage.NAME, DinnerPage.NAME, a.dinner.today(), MainActivity.DINNER);
        if (a.bins.any()) tile(a, page, BinPage.NAME, BinPage.NAME, a.bins.next(), MainActivity.BINS);
        tile(a, page, "Schulferien", "Schulferien", a.school.next(), MainActivity.HOLIDAYS);
        tile(a, page, "Familienpinnwand", "Familienpinnwand", a.team.news(), MainActivity.BOARD);
        tile(a, page, DatesPage.NAME, kid ? "Termine" : DatesPage.NAME, a.dates.soon(), MainActivity.DATES);
        tile(a, page, "Abstimmungen", "Abstimmungen", a.team.openVotes(), MainActivity.POLLS);
        if (!kid) tile(a, page, "Einkaufslisten", "Einkaufslisten", null, MainActivity.SHOP);
        if (!kid) tile(a, page, "Ablauf", "Tagebuch", null, MainActivity.DIARY);
        if (!kid) tile(a, page, "Termine und U-Untersuchungen", "Termine", null, MainActivity.CHECKUPS);
        if (!kid) tile(a, page, BudgetPage.NAME, BudgetPage.NAME, null, MainActivity.BUDGET);
        if (trip(a)) tile(a, page, "Reise-Packlisten", "Reise-Packlisten", null, MainActivity.TRIP);
        tile(a, page, "Hobbys", "Hobbys", a.hobbies.soon(), MainActivity.HOBBIES);
        tile(a, page, "Wunschliste", "Wunschliste", null, MainActivity.WISHES);
        if (!kid) tile(a, page, GiftPage.NAME, GiftPage.NAME, null, MainActivity.GIFTS);
        tile(a, page, "Notfallkarte", "Notfallkarte", null, MainActivity.EMERGENCY);
        a.note(T.t("Eltern legen auf ihrem Handy fest, wer was sehen und ändern darf."));
    }

    private static boolean trip(MainActivity a) {
        for (int f : Homes.ids(a)) if (!Life.of(new Store(a, f).things, Thing.TRIP).isEmpty()) return true;
        return false;
    }

    /** Offene Hausaufgaben, Klassenarbeiten haben eine eigene Kachel. */
    private static int homework(MainActivity a) {
        int n = 0;
        for (Thing t : Life.open(a.store.things)) if (!Exams.is(t)) n++;
        return n;
    }

    private static void tile(MainActivity a, LinearLayout page, String look, String name, String text, int tab) {
        if (tab == MainActivity.BUDGET || tab == MainActivity.DINNER || tab == MainActivity.BINS ? !a.team.opens(tab) : !a.store.opens(tab)) return;
        String below = ParentLock.veil(a, tab, text);
        LinearLayout row = Ui.row(a), words = Ui.column(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(a, 76));
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        row.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        Look.lead(row, Look.badge(a, look, 48));
        words.addView(Ui.head(a, T.t(name), 19));
        if (below != null) {
            TextView t = Ui.text(a, below, 15, Ui.DIM);
            t.setMaxLines(3);
            words.addView(t, Ui.full(a, 2));
        }
        row.addView(words, Ui.share(a, 0));
        row.setOnClickListener(v -> a.open(tab));
        page.addView(row, Ui.full(a, 10));
    }
}
