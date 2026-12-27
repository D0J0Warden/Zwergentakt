package app.zwergentakt;

import android.app.AlertDialog;
import android.widget.LinearLayout;

/** Ab und zu eine kurze Frage zum Schlaf auf der Seite Heute und was die App daraus gelernt hat. */
final class AskCard {
    private AskCard() {}

    static void draw(MainActivity a, LinearLayout page) {
        Store s = a.store;
        if (!s.tracks(Track.SLEEP)) return;
        long now = System.currentTimeMillis();
        String topic = !s.asks || now < s.asksOff ? null : Learn.ask(s.things, s.sleeps, s.settings, s.phases, now, a.zone);
        if (topic == null) {
            // Immer nur eine Frage auf einmal.
            if (s.moodAsks) mood(a, page, now);
            return;
        }
        String question, below;
        String[] answers;
        switch (topic) {
            case Learn.DEEP:
                question = T.t("Wie schläft es gerade?");
                below = T.t("Nur hinschauen, bitte nicht wecken.");
                answers = new String[] {T.t("Tief: liegt still, atmet gleichmäßig"), T.t("Leicht: zuckt, Augen oder Gesicht bewegen sich")};
                break;
            case Learn.WOKE:
                question = T.t("Von allein aufgewacht?");
                below = T.t("Geweckte Schlafzeiten verfälschen sonst die übliche Dauer.");
                answers = new String[] {T.t("Von allein"), T.t("Wurde geweckt")};
                break;
            default:
                question = T.t("Wie lief das Einschlafen davor?");
                below = T.t("So findet die App den passenden Zeitpunkt.");
                answers = new String[] {T.t("Ging leicht"), T.t("Hat gedauert"), T.t("War schon überdreht")};
        }
        LinearLayout box = box(a, page, question, below);
        for (int i = 0; i < answers.length; i++) {
            int answer = i;
            box.addView(Ui.button(a, answers[i], false, v -> {
                s.things.add(Learn.answer(topic, answer, s.last(), s.settings, System.currentTimeMillis(), a.zone));
                a.toast(T.t("Danke, das fließt in die Vorhersage ein."));
                a.changed();
            }), Ui.full(a, 8));
        }
        box.addView(Ui.button(a, T.t("Jetzt nicht"), false, v -> {
            s.asksOff = System.currentTimeMillis() + 12 * 60 * SleepMath.MIN;
            a.changed();
        }), Ui.full(a, 8));
    }

    private static LinearLayout box(MainActivity a, LinearLayout page, String question, String below) {
        LinearLayout box = Ui.column(a);
        box.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        box.addView(Ui.head(a, question, 18));
        box.addView(Ui.text(a, below, 14, Ui.DIM), Ui.full(a, 2));
        page.addView(box, Ui.full(a, 12));
        return box;
    }

    /** Einmal am Tag, wenn der Schlaf der letzten 24 Stunden nicht zur Empfehlung passt. */
    private static void mood(MainActivity a, LinearLayout page, long now) {
        Store s = a.store;
        Thing open = Learn.open(s.things, now);
        if (open != null) {
            LinearLayout box = box(a, page, T.t("Was war heute los?"), T.t("Freiwillig, ein Tipp genügt."));
            box.addView(Ui.grid(a, T.all(Learn.REASONS), -1, i -> {
                open.log = Learn.REASONS[i];
                a.changed();
            }), Ui.full(a, 8));
            return;
        }
        long slept = now < s.moodOff ? 0 : Learn.unusual(s.things, s.sleeps, s.settings, now, a.zone);
        if (slept == 0) return;
        int[] need = SleepMath.dailySleep(SleepMath.age(s.settings, now, a.zone));
        String below = T.t("In den letzten 24 Stunden waren es {0} Schlaf, empfohlen sind {1} bis {2} Stunden.", Ui.span(slept), need[0], need[1]);
        // So wenig ist fast immer ein vergessener Eintrag.
        if (slept < need[0] * 36 * SleepMath.MIN) below += " " + T.t("Vielleicht fehlt ein Eintrag im Tagebuch.");
        LinearLayout box = box(a, page, T.t("Wie ist die Stimmung heute?"), below);
        box.addView(Ui.moodRow(a, 0, m -> {
            s.things.add(Learn.mood(m, slept, s.settings, System.currentTimeMillis(), a.zone));
            a.changed();
        }), Ui.full(a, 10));
        box.addView(Ui.button(a, T.t("Jetzt nicht"), false, v -> {
            s.moodOff = System.currentTimeMillis() + 12 * 60 * SleepMath.MIN;
            a.changed();
        }), Ui.full(a, 8));
    }

    /** Welche Stimmung und welcher Grund nach ungewöhnlichen Tagen überwog, leer ohne Antworten. */
    static String moods(MainActivity a, int kind, long from) {
        int[] n = Learn.moods(a.store.things, kind, from);
        if (n[0] == 0) return "";
        StringBuilder t = new StringBuilder();
        for (int m = 1; m < Mood.NAMES.length; m++) if (n[m] > 0) t.append(t.length() == 0 ? "" : ", ").append(n[m]).append(" × ").append(T.t(Mood.NAMES[m]));
        int best = -1;
        for (int i = 0; i < Learn.REASONS.length; i++) if (n[Mood.NAMES.length + i] > (best < 0 ? 0 : n[Mood.NAMES.length + best])) best = i;
        return t + (best < 0 ? "" : "\n" + T.t("Am häufigsten: {0}", T.t(Learn.REASONS[best])));
    }

    /** Wie nah die Vorhersagen zuletzt lagen und was die Antworten verändert haben. */
    static void review(MainActivity a) {
        Store s = a.store;
        long now = System.currentTimeMillis();
        double[] r = Learn.review(s.sleeps, s.settings, now, a.zone);
        StringBuilder t = new StringBuilder(T.t("Die App hat eure letzten zwei Wochen nachgerechnet, jeweils nur mit dem, was sie zu dem Zeitpunkt wusste."));
        t.append("\n\n").append(r[1] < 3 ? T.t("Einschlafen: noch zu wenige Einträge.") : T.t("Einschlafen: im Schnitt {0} Minuten daneben, aus {1} Vorhersagen.", Math.round(r[0]), (int) r[1]));
        t.append('\n').append(r[3] < 3 ? T.t("Aufwachen: noch zu wenige Einträge.") : T.t("Aufwachen: im Schnitt {0} Minuten daneben, aus {1} Vorhersagen.", Math.round(r[2]), (int) r[3]));
        if (s.phases) {
            int[] hits = Learn.hits(s.things, now);
            t.append('\n').append(hits[1] == 0 ? T.t("Tiefschlaf: noch keine Antwort von euch.") : T.t("Tiefschlaf: {0} von {1} Antworten passten zur Schätzung.", hits[0], hits[1]));
            double months = SleepMath.age(s.settings, now, a.zone);
            Phases own = new Phases(months, true, s.settings), all = new Phases(months, true);
            if (hits[1] < Learn.ENOUGH) t.append(' ').append(T.t("Ab {0} Antworten passt die App sie an euer Kind an.", Learn.ENOUGH));
            else t.append(' ').append(T.t("Bei eurem Kind rechnet die App nachts mit dem ersten Tiefschlaf nach etwa {0} Minuten, im Durchschnitt wären es {1}.", Math.round(own.from / (double) SleepMath.MIN), Math.round(all.from / (double) SleepMath.MIN)));
        }
        t.append("\n\n").append(T.t("Genauer wird es, wenn ihr Einschlafen und Aufwachen gleich antippt, vergessene Zeiten nachtragt und die kurzen Fragen beantwortet. Alles bleibt auf euren Handys. Wie stark eine Antwort zählt, ist eine eigene Annahme der App."));
        new AlertDialog.Builder(a).setTitle(T.t("Wie genau ist die Vorhersage?")).setMessage(t).setPositiveButton(T.t("Gut"), null)
                .setNeutralButton(T.t("Schlafzeichen"), (d, w) -> a.browse(Learn.URL)).show();
    }
}
