package app.zwergentakt;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Knopf für den Vollbildmodus, nur im Browser und unter Windows. Am breiten Fenster steht er mit Text unten in der Leiste, sonst rund in der Ecke, siehe app.css. */
final class WideCorner {
    private WideCorner() {}

    static void add(MainActivity a, FrameLayout over) {
        if (!web.Js.wide()) return;
        LinearLayout knob = Ui.row(a);
        knob.setGravity(Gravity.CENTER);
        knob.setBackground(Ui.box(a, Ui.RAISED, 24));
        ImageView icon = new ImageView(a);
        icon.setImageTintList(ColorStateList.valueOf(Ui.ACCENT));
        knob.addView(icon, new LinearLayout.LayoutParams(Ui.dp(a, 24), Ui.dp(a, 24)));
        TextView text = Ui.text(a, "", 15, Ui.TEXT);
        knob.addView(text);
        web.Js.mark(knob.el, "wide", true);
        web.Js.onWide(on -> {
            String name = T.t(on > 0 ? "Vollbild beenden" : "Vollbild");
            icon.setImageResource(on > 0 ? R.drawable.ic_full_off : R.drawable.ic_full);
            text.setText(name);
            knob.setContentDescription(name);
            web.Js.attr(knob.el, "title", name + " (F11)");
        });
        knob.setOnClickListener((View v) -> web.Js.turnWide());
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Ui.dp(a, 48), Ui.dp(a, 48), Gravity.BOTTOM | Gravity.START);
        p.setMargins(Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16), Ui.dp(a, 16));
        over.addView(knob, p);
    }
}
