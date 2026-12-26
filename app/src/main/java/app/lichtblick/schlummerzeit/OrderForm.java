package app.lichtblick.schlummerzeit;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Collections;
import java.util.List;
import java.util.function.Function;

/** Zeilen mit Pfeilen und Kreuz, um eine Liste zu ordnen. */
final class OrderForm {
    private OrderForm() {}

    /** @param least so viele Einträge müssen bleiben */
    static void rows(Context c, LinearLayout box, List<String> items, Function<String, String> names, int least, Runnable redraw) {
        for (int i = 0; i < items.size(); i++) {
            int k = i;
            String name = names.apply(items.get(i));
            LinearLayout row = Ui.row(c);
            row.addView(Ui.text(c, name, 16, Ui.TEXT), Ui.share(c, 0));
            tool(c, row, "↑", T.t("{0} nach oben", name), i > 0, () -> {
                Collections.swap(items, k, k - 1);
                redraw.run();
            });
            tool(c, row, "↓", T.t("{0} nach unten", name), i < items.size() - 1, () -> {
                Collections.swap(items, k, k + 1);
                redraw.run();
            });
            tool(c, row, "×", T.t("{0} entfernen", name), items.size() > least, () -> {
                items.remove(k);
                redraw.run();
            });
            box.addView(row, Ui.full(c, 8));
        }
    }

    private static void tool(Context c, LinearLayout row, String sign, String name, boolean on, Runnable action) {
        TextView b = Ui.button(c, sign, false, v -> action.run());
        b.setContentDescription(T.t(name));
        b.setPadding(0, 0, 0, 0);
        b.setEnabled(on);
        b.setAlpha(on ? 1 : 0.3f);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(c, 44), LinearLayout.LayoutParams.WRAP_CONTENT);
        p.setMarginStart(Ui.dp(c, 6));
        row.addView(b, p);
    }
}
