package app.zwergentakt;

import android.widget.LinearLayout;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Zeigt, welche amtlichen Quellen die App nutzt und ob sie sich geändert haben. */
final class SourcesPage {
    private static final DateTimeFormatter DATE = T.date("d.M.yyyy");
    private final MainActivity a;
    private boolean checking, failed;

    SourcesPage(MainActivity a) {
        this.a = a;
    }

    private String date(long t) {
        return Instant.ofEpochMilli(t).atZone(a.zone).format(DATE);
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Quellen"), 26), Ui.full(a, 16));
        page.addView(Ui.text(a, T.t("Die App prüft einmal in der Woche im WLAN, ob sich diese Seiten geändert haben. Angaben zu Gesetzen, Impfungen oder Fieber ändert sie nie von allein. Du bekommst einen Hinweis, und die Inhalte kommen mit der nächsten Version. Inhalte zuletzt verglichen am {0}.", LocalDate.parse(Sources.CHECKED).format(DATE)), 14, Ui.DIM), Ui.full(a, 4));
        long last = Sources.last(a);
        page.addView(Ui.text(a, checking ? T.t("Prüfung läuft …") : failed ? T.t("Keine Quelle war erreichbar. Bist du online?") : last == 0 ? T.t("Noch nicht geprüft") : T.t("Zuletzt geprüft am {0}", date(last)), 15, Ui.TEXT), Ui.full(a, 14));
        page.addView(Ui.button(a, T.t("Jetzt prüfen"), true, v -> check()), Ui.full(a, 8));
        page.addView(Ui.choice(a, new String[] {T.t("Wöchentlich prüfen"), T.t("Aus")}, Sources.on(a) ? 0 : 1, i -> Sources.turn(a, i == 0)), Ui.full(a, 8));
        String group = "";
        for (Sources.Source s : Sources.ALL) {
            String now = s.key.startsWith("law_") ? T.t("Gesetze und Fristen") : T.t("Gesundheit und Alltag");
            if (!now.equals(group)) page.addView(Ui.title(a, now));
            group = now;
            long changed = Sources.changed(a, s);
            LinearLayout box = Ui.column(a);
            box.setPadding(Ui.dp(a, 16), Ui.dp(a, 13), Ui.dp(a, 16), Ui.dp(a, 13));
            box.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
            box.addView(Ui.text(a, s.name, 16, Ui.TEXT));
            box.addView(Ui.text(a, changed != 0 ? T.t("Geändert, bemerkt am {0}. Tippe, um die Quelle anzusehen.", date(changed)) : Sources.reached(a, s) ? T.t("Unverändert") : last == 0 ? T.t("Noch nicht geprüft") : T.t("War nicht erreichbar"),
                    14, changed != 0 ? Ui.ACCENT : Ui.DIM));
            box.setOnClickListener(v -> {
                Sources.seen(a, s);
                a.browse(s.url);
            });
            page.addView(box, Ui.full(a, 6));
        }
    }

    private void check() {
        long before = Sources.last(a);
        checking = Sources.check(a, () -> {
            checking = false;
            failed = Sources.last(a) == before;
            a.render();
        }) || checking;
        a.render();
    }

    /** Steht oben auf Seiten, deren Quelle sich geändert hat. */
    void warn(LinearLayout page, int id) {
        for (Sources.Source s : Sources.ALL) {
            if (s.page == id && Sources.changed(a, s) != 0) {
                a.card(T.t("Quelle geändert"), T.t("{0} wurde seit dem Stand dieser App geändert. Im Zweifel gilt die Quelle. Tippe, um sie zu öffnen.", s.name), () -> {
                    Sources.seen(a, s);
                    a.browse(s.url);
                });
            }
        }
    }
}
