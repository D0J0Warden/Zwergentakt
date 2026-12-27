package app.zwergentakt;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Seite „Wohin bei Beschwerden?“: Ein Tipp auf die Beschwerde zeigt drei Stufen. */
final class WherePage {
    private static final int RED = 0xFFE05A5A, YELLOW = 0xFFFFD166, GREEN = 0xFF4CC9A6;
    private final MainActivity a;
    /** Die aufgeklappte Beschwerde, -1 = keine. */
    private int open = -1;

    WherePage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        a.life.head(page, "Wohin bei Beschwerden?", T.t("Nur grobe Richtwerte, keine Diagnose. Wirkt dein Kind schwer krank oder bist du unsicher, hol immer Hilfe."));
        LinearLayout calls = Ui.row(a);
        calls.addView(Ui.button(a, "112", true, v -> a.more.dial("112")), Ui.share(a, 0));
        calls.addView(Ui.button(a, "116 117", false, v -> a.more.dial("116117")), Ui.share(a, 8));
        page.addView(calls, Ui.full(a, 14));
        level(page, RED, T.t("Immer sofort die 112"), Where.ALWAYS);
        if (a.store.hasBirthDay && SleepMath.months(a.store.settings.birthDay, System.currentTimeMillis(), a.zone) < 3) level(page, YELLOW, T.t("Für euer junges Baby"), Where.SMALL);

        page.addView(Ui.title(a, T.t("Was hat dein Kind?")));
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
            level(page, RED, T.t("112 oder Notaufnahme"), t.now);
            level(page, YELLOW, T.t("Kinderarztpraxis, wenn zu: 116 117"), t.doctor);
            level(page, GREEN, T.t("Selbst helfen"), t.home);
            TextView source = Ui.text(a, T.t("Quelle: {0}", t.source), 14, Ui.ACCENT);
            source.setMinHeight(Ui.dp(a, 48));
            source.setGravity(android.view.Gravity.CENTER_VERTICAL);
            source.setOnClickListener(v -> a.browse(t.url));
            page.addView(source, Ui.full(a, 0));
        }
        a.life.hint(page, T.t("Die 116 117 ist der ärztliche Bereitschaftsdienst, wenn Praxen geschlossen sind. Die Texte fassen Empfehlungen öffentlicher Stellen zusammen und ersetzen keinen ärztlichen Rat."));
        page.addView(Ui.button(a, T.t("Quelle: {0}", Where.SOURCE), false, v -> a.browse(Where.URL)), Ui.full(a, 8));
    }

    /** Eine Stufe mit farbigem Streifen. Die Überschrift sagt dasselbe wie die Farbe. */
    private void level(LinearLayout page, int color, String title, String text) {
        LinearLayout row = Ui.row(a), words = Ui.column(a);
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        row.setPaddingRelative(Ui.dp(a, 12), Ui.dp(a, 12), Ui.dp(a, 16), Ui.dp(a, 12));
        View stripe = new View(a);
        stripe.setBackground(Ui.box(a, color, 3));
        row.addView(stripe, new LinearLayout.LayoutParams(Ui.dp(a, 6), LinearLayout.LayoutParams.MATCH_PARENT));
        TextView name = Ui.text(a, title, 16, color);
        name.setTypeface(Ui.STRONG);
        words.addView(name);
        words.addView(Ui.text(a, text, 15, Ui.TEXT), Ui.full(a, 2));
        row.addView(words, Ui.share(a, 12));
        page.addView(row, Ui.full(a, 6));
    }
}
