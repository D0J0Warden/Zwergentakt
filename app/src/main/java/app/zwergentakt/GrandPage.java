package app.zwergentakt;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Tipps für Großeltern. Alle Texte sind selbst geschrieben, die Sicherheitshinweise nennen ihre Quelle. */
final class GrandPage {
    private static final String ACCIDENTS = "https://gesund.bund.de/vermeidung-von-kinderunfaellen";
    private final MainActivity a;
    /** Sammelt beim Zeichnen den Text zum Teilen. */
    private final StringBuilder all = new StringBuilder();

    GrandPage(MainActivity a) {
        this.a = a;
    }

    void draw(LinearLayout page) {
        page.addView(Ui.button(a, T.t("Zurück"), false, v -> a.back()));
        page.addView(Ui.head(a, T.t("Für Oma und Opa"), 26), Ui.full(a, 16));
        page.addView(Ui.text(a, T.t("Mit einem Augenzwinkern geschrieben. Nur der letzte Teil ist ganz ernst gemeint."), 14, Ui.DIM), Ui.full(a, 4));
        LifePage.heart(a, page);
        all.append(T.t("Für Oma und Opa")).append('\n');
        page.addView(Ui.button(a, T.t("An Oma und Opa schicken"), true, v -> a.share(all.toString().trim(), T.t("Für Oma und Opa"))), Ui.full(a, 14));

        title(page, T.t("Tricks für das Enkelkind"));
        tip(page, "🧦", T.t("Sockentheater"), T.t("Zwei Socken, zwei Hände, eine alberne Stimme: Fertig ist das Theater. Der Eintritt kostet ein Lächeln."));
        tip(page, "🥁", T.t("Küchenorchester"), T.t("Kochlöffel und Topf schlagen jedes teure Spielzeug. Dein Gehör verzeiht dir das bestimmt."));
        tip(page, "🙈", T.t("Kuckuck"), T.t("Hände vors Gesicht, Hände weg. Das ist beim hundertsten Mal noch genauso lustig, zumindest für einen von euch."));
        tip(page, "🎵", T.t("Singen, egal wie"), T.t("Schiefe Töne zählen auch. Dein Publikum kennt das Original noch nicht."));
        tip(page, "🚜", T.t("Baggerkino"), T.t("Eine Baustelle ist die beste Vorstellung der Stadt, ohne Eintritt und mit Überlänge. Ein Opa mit Fachwissen ist unbezahlbar."));
        tip(page, "🐌", T.t("Im Schneckentempo"), T.t("Plane für hundert Meter eine halbe Stunde ein. Jeder Stein möchte persönlich begrüßt werden."));
        tip(page, "📖", T.t("Geschichten von früher"), T.t("Erzähl, was Mama oder Papa als Kind angestellt haben. Das Enkelkind liebt es, und die Eltern überstehen es."));

        title(page, T.t("Frieden mit den Eltern"));
        tip(page, "🤐", T.t("Der goldene Satz"), T.t("„Früher haben wir das anders gemacht“ stimmt immer und hilft selten. „Wie macht ihr das?“ wirkt Wunder."));
        tip(page, "🍪", T.t("Naschen mit Absprache"), T.t("Erst die Eltern fragen, dann den Keks geben. Kinder sind miserable Geheimagenten, die Krümel verraten alles."));
        tip(page, "🎁", T.t("Vorsicht, Trommel"), T.t("Wer laute Geschenke macht, bekommt sie zum Übernachten wieder mit. Frag nach der Wunschliste, dort stehen leisere Ideen."));
        tip(page, "🍲", T.t("Der perfekte Besuch"), T.t("Er bringt Essen mit, übersieht den Wäscheberg und weckt niemanden, nur um die Augenfarbe zu prüfen."));
        tip(page, "📸", T.t("Fotos vom Star"), T.t("Du hast das schönste Enkelkind der Welt, das ist bekannt. Frag trotzdem die Eltern, bevor du Bilder verschickst."));
        tip(page, "🦸", T.t("Oma und Opa dürfen müde sein"), T.t("Sag ruhig, wenn es genug ist. Superhelden legen den Umhang auch mal ab, meistens aufs Sofa."));

        title(page, T.t("Hier hört der Spaß auf"));
        serious(page, "🛏️", T.t("Zum Schlafen auf den Rücken"), T.t("Früher hieß es oft anders. Heute gilt im ersten Jahr: immer auf den Rücken, im Schlafsack, ohne Kissen und Decke."), "LGL Bayern", Guide.SAFE);
        serious(page, "🍯", T.t("Kein Honig im ersten Jahr"), T.t("Auch kein kleiner Klecks auf dem Schnuller. Honig kann Sporen enthalten, die Babys schwer krank machen."), "BfR", "https://www.bfr.bund.de/de/faq/botulism-128993.html");
        serious(page, "☕", T.t("Kaffee oder Kind"), T.t("Kein heißes Getränk trinken, während das Kind auf deinem Arm ist, und keine Tasse an den Tischrand stellen."), "gesund.bund.de", ACCIDENTS);
        serious(page, "💊", T.t("Tabletten außer Reichweite"), T.t("Räume Medikamente hoch oder abschließbar weg, auch die aus der Handtasche und den Wochenvorrat auf dem Tisch."), "aponet.de", "https://www.aponet.de/artikel/medikamente-kindersicher-verstauen-20564");
        serious(page, "🔋", T.t("Knopfzellen und Kleinteile"), T.t("Was in den Mund passt, landet im Mund. Hat ein Kind eine Knopfzelle verschluckt, ruf sofort die 112."), "gesund.bund.de", ACCIDENTS);
        serious(page, "💛", T.t("Niemals schütteln"), T.t("Schütteln ist für Babys lebensgefährlich. Wird das Schreien zu viel, lege das Baby sicher ins Bett, atme durch und ruf die Eltern an."), "LGL Bayern", "https://www.lgl.bayern.de/gesundheit/praevention/kindergesundheit/schuetteltrauma/index.htm");
    }

    private void title(LinearLayout page, String name) {
        page.addView(Ui.title(a, name));
        all.append('\n').append(name.toUpperCase(java.util.Locale.getDefault())).append('\n');
    }

    private LinearLayout tip(LinearLayout page, String emoji, String title, String text) {
        LinearLayout row = Ui.row(a), words = Ui.column(a);
        row.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        row.setBackground(Ui.box(a, Ui.SURFACE, Ui.ROUND));
        TextView picture = Ui.text(a, emoji, 28, Ui.TEXT), name = Ui.text(a, title, 17, Ui.TEXT);
        picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(picture, new LinearLayout.LayoutParams(Ui.dp(a, 48), LinearLayout.LayoutParams.WRAP_CONTENT));
        name.setTypeface(Ui.STRONG);
        words.addView(name);
        words.addView(Ui.text(a, text, 15, Ui.DIM));
        row.addView(words, Ui.share(a, 0));
        page.addView(row, Ui.full(a, 8));
        all.append(emoji).append(' ').append(title).append(": ").append(text).append('\n');
        return words;
    }

    private void serious(LinearLayout page, String emoji, String title, String text, String source, String url) {
        LinearLayout words = tip(page, emoji, title, text);
        words.addView(Ui.text(a, T.t("Quelle: {0}", source), 13, Ui.ACCENT), Ui.full(a, 6));
        ((View) words.getParent()).setOnClickListener(v -> a.browse(url));
    }
}
