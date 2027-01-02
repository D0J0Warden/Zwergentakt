package app.zwergentakt;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Seite „Infos zu Krankheit und Unfall“: ein Nachschlagewerk, für jedes Kind gleich.
 * Bewusst ohne Alter, Einträge, Fragen und Ampelfarben, denn die App soll nichts beurteilen.
 */
final class WherePage {
    private final MainActivity a;
    /** Das aufgeklappte Thema, -1 = keins. */
    private int open = -1;

    WherePage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        a.life.head(page, "Infos zu Krankheit und Unfall", T.t("Allgemeine Informationen öffentlicher Stellen zum Nachlesen. Die App beurteilt nicht, was dein Kind hat. Wirkt dein Kind schwer krank oder bist du unsicher, hol immer Hilfe."));
        LinearLayout calls = Ui.row(a);
        calls.addView(Ui.button(a, "112", true, v -> a.more.dial("112")), Ui.share(a, 0));
        calls.addView(Ui.button(a, "116 117", false, v -> a.more.dial("116117")), Ui.share(a, 8));
        page.addView(calls, Ui.full(a, 14));
        part(page, T.t("Warnzeichen für den Notruf 112"), Where.ALWAYS);
        part(page, T.t("Babys unter drei Monaten"), Where.SMALL);

        page.addView(Ui.title(a, T.t("Themen zum Nachlesen")));
        for (int i = 0; i < Where.TOPICS.length; i++) {
            int index = i;
            Where.Topic t = Where.TOPICS[i];
            boolean on = i == open;
            LinearLayout row = Ui.row(a);
            row.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
            row.setBackground(Ui.box(a, on ? Ui.RAISED : Ui.SURFACE, Ui.ROUND));
            TextView picture = Ui.text(a, t.emoji, 24, Ui.TEXT);
            picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.addView(picture, new LinearLayout.LayoutParams(Ui.dp(a, 46), LinearLayout.LayoutParams.WRAP_CONTENT));
            row.addView(Ui.text(a, t.name, 17, Ui.TEXT), Ui.share(a, 0));
            row.addView(Ui.text(a, on ? "−" : "+", 20, Ui.ACCENT));
            row.setContentDescription(T.t(t.name) + (on ? T.t(", aufgeklappt") : T.t(", zugeklappt")));
            row.setOnClickListener(v -> {
                open = on ? -1 : index;
                a.render();
            });
            page.addView(row, Ui.full(a, 8));
            if (!on) continue;
            TextView source = Ui.text(a, T.t("Zusammengefasst nach: {0}", t.source), 14, Ui.ACCENT);
            source.setMinHeight(Ui.dp(a, 48));
            source.setGravity(android.view.Gravity.CENTER_VERTICAL);
            source.setOnClickListener(v -> a.browse(t.url));
            page.addView(source, Ui.full(a, 0));
            part(page, T.t("Notruf 112 und Notaufnahme"), t.now);
            part(page, T.t("Kinderarztpraxis oder 116 117"), t.doctor);
            part(page, T.t("Zu Hause"), t.home);
        }
        a.life.hint(page, T.t("Reine Informationssammlung, keine Diagnose und keine Empfehlung für den Einzelfall. Die App ist kein Medizinprodukt und ersetzt keinen ärztlichen Rat. Die 116 117 ist der ärztliche Bereitschaftsdienst, wenn Praxen geschlossen sind."));
        page.addView(Ui.button(a, T.t("Quelle: {0}", Where.SOURCE), false, v -> a.browse(Where.URL)), Ui.full(a, 8));
    }

    /** Ein Abschnitt mit Überschrift. */
    private void part(LinearLayout page, String title, String text) {
        LinearLayout words = Ui.column(a);
        words.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        words.setPadding(Ui.dp(a, 16), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        TextView name = Ui.text(a, title, 16, Ui.ACCENT);
        name.setTypeface(Ui.STRONG);
        words.addView(name);
        words.addView(Ui.text(a, text, 15, Ui.TEXT), Ui.full(a, 2));
        page.addView(words, Ui.full(a, 6));
    }
}
