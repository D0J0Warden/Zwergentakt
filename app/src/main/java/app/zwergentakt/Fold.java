package app.zwergentakt;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Set;

/** Ein Thema zum Aufklappen. Zugeklappt steht darunter, was darin steckt. */
final class Fold {
    /** Kennzeichnet den Kopf für den Guide. */
    static final String HEAD = "fold";
    final LinearLayout body;
    private final String name, inside;
    private final Set<String> open;
    private final LinearLayout head;
    private final TextView text;

    /** @param open Namen der aufgeklappten Themen, bleibt über das Neuzeichnen hinweg erhalten */
    Fold(MainActivity a, LinearLayout page, Set<String> open, String name, String inside) {
        this.open = open;
        this.name = name;
        this.inside = inside;
        head = Ui.row(a);
        body = Ui.column(a);
        head.setTag(HEAD);
        head.setPadding(Ui.dp(a, 16), Ui.dp(a, 14), Ui.dp(a, 16), Ui.dp(a, 14));
        head.setBackground(Ui.box(a, Ui.RAISED, Ui.ROUND));
        Look.lead(head, Look.badge(a, name, 44));
        LinearLayout words = Ui.column(a);
        TextView title = Ui.text(a, T.t(name), 18, Ui.TEXT);
        title.setTypeface(Ui.STRONG);
        words.addView(title);
        text = Ui.text(a, "", 14, Ui.DIM);
        text.setMaxLines(1);
        text.setEllipsize(android.text.TextUtils.TruncateAt.END);
        words.addView(text);
        head.addView(words, Ui.share(a, 0));
        head.setOnClickListener(v -> {
            if (!open.remove(name)) open.add(name);
            show();
        });
        page.addView(head, Ui.full(a, 10));
        page.addView(body);
        show();
    }

    void open() {
        open.add(name);
        show();
    }

    private void show() {
        boolean on = open.contains(name);
        body.setVisibility(on ? View.VISIBLE : View.GONE);
        text.setText(on ? T.t("Tippen zum Zuklappen") : inside);
        head.setContentDescription(T.t(name) + (on ? T.t(", aufgeklappt") : T.t(", zugeklappt")));
    }
}
