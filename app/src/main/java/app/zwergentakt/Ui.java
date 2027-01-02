package app.zwergentakt;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.ImageView;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.TextView;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Farben, Bausteine und Zeitformate für alle Bildschirme. */
final class Ui {
    static final int BG = 0xFF0D1932, SURFACE = 0xFF182647, RAISED = 0xFF273861, TEXT = 0xFFEEF2FA,
            DIM = 0xFFA7B4CF, ACCENT = 0xFFFF9B7A, ON_ACCENT = 0xFF2B120A, SLEEP = 0xFF1FA890, LIGHT_SLEEP = 0xFF9BDDD0, NAP = 0xFFD9713F, TODO = 0xFF17594F, NOTE = 0xFF4A3E1F, NOTE_TITLE = 0xFFFFD166, FEAST = 0xFF6E2947;
    /** Eckenradius für alle Flächen. */
    static final int ROUND = 18;
    /** Rundliche Schrift Nunito für Text, Knöpfe und Überschriften. Bis zum Laden gilt die Schrift des Handys. */
    static Typeface BODY = Typeface.DEFAULT, STRONG = Typeface.DEFAULT_BOLD, HEAD = Typeface.DEFAULT_BOLD;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    /** Android legt hinter seine drei Tasten sonst einen grauen Schleier. Den Platz dafür lässt jede Seite selbst frei. */
    static void edges(android.app.Activity a) {
        if (android.os.Build.VERSION.SDK_INT >= 29) a.getWindow().setNavigationBarContrastEnforced(false);
    }

    interface IntCallback {
        void set(int value);
    }

    private Ui() {}

    static void fonts(Context c) {
        BODY = Typeface.createFromAsset(c.getAssets(), "fonts/nunito-body.ttf");
        STRONG = Typeface.createFromAsset(c.getAssets(), "fonts/nunito-strong.ttf");
        HEAD = Typeface.createFromAsset(c.getAssets(), "fonts/nunito-head.ttf");
    }

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static String clock(long t) {
        return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(CLOCK);
    }

    private static java.time.LocalDate date(long t) {
        return Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    /** Kurzes Datum: „25.12.“. */
    static String day(java.time.LocalDate d) {
        return d.format(T.date("d.M."));
    }

    static boolean today(long t) {
        return date(t).equals(java.time.LocalDate.now());
    }

    /** Uhrzeit, bei einem anderen Tag als heute mit Datum: „25.12., 20:10“. */
    static String since(long t) {
        return today(t) ? clock(t) : day(date(t)) + ", " + clock(t);
    }

    /** Das Ende eines Schlafs, über Mitternacht hinweg mit Datum. */
    static String until(long start, long end) {
        return date(start).equals(date(end)) ? clock(end) : day(date(end)) + ", " + clock(end);
    }

    /** „13:10 bis 14:00“, über Mitternacht „25.12., 20:10 bis 26.12., 06:30“. */
    static String range(long start, long end) {
        return (date(start).equals(date(end)) ? "" : day(date(start)) + ", ") + T.t("{0} bis {1}", clock(start), until(start, end));
    }

    static String clockOf(int minutes) {
        return LocalTime.of(minutes / 60, minutes % 60).format(CLOCK);
    }

    static String span(long ms) {
        long m = Math.max(0, ms / SleepMath.MIN);
        return m < 60 ? T.t("{0} Min", m) : String.format(T.locale(), T.t("%d:%02d Std"), m / 60, m % 60);
    }

    /** Geschlafene Zeit. Ohne Eintrag steht dort nicht 0, denn das hieße, das Kind hätte gar nicht geschlafen. */
    static String slept(long ms) {
        return ms < SleepMath.MIN ? T.t("Keine Daten") : span(ms);
    }

    static String countdown(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        return s >= 3600 ? String.format(T.locale(), "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
                : String.format(T.locale(), "%d:%02d", s / 60, s % 60);
    }

    static RippleDrawable box(Context c, int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radius));
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), d, d);
    }

    /** Fläche mit Farbverlauf von links nach rechts, gleichmäßig verteilt. */
    static RippleDrawable box(Context c, int[] colors, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        d.setColors(colors);
        d.setCornerRadius(dp(c, radius));
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), d, d);
    }

    /** part = 0 nur a, 1 nur b. */
    static int mix(int a, int b, float part) {
        int out = 0xFF;
        for (int s = 16; s >= 0; s -= 8) out = out << 8 | Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * part);
        return out;
    }

    /** Schriftgröße dieses Handys: 0 normal, 1 groß, 2 sehr groß. */
    static final String LETTERS = "letters";
    private static final float[] SCALE = {1, 1.15f, 1.3f};

    private static android.content.SharedPreferences device(Context c) {
        return c.getSharedPreferences(Children.file("zwergentakt", 0), Context.MODE_PRIVATE);
    }

    static int letters(Context c) {
        return Math.max(0, Math.min(SCALE.length - 1, device(c).getInt(LETTERS, 0)));
    }

    static void letters(Context c, int size) {
        device(c).edit().putInt(LETTERS, size).apply();
    }

    /** In attachBaseContext aufrufen. Kommt zur Schriftgröße von Android dazu und gilt auch für Dialoge. */
    static void enlarge(android.app.Activity a, Context base) {
        android.content.res.Configuration c = new android.content.res.Configuration();
        c.setLocale(T.locale());
        c.fontScale = base.getResources().getConfiguration().fontScale * SCALE[letters(base)];
        a.applyOverrideConfiguration(c);
    }

    /** Für gezeichnete Texte in Karten und Büchern. */
    static android.text.TextDirectionHeuristic direction() {
        return T.rtl() ? android.text.TextDirectionHeuristics.RTL : android.text.TextDirectionHeuristics.FIRSTSTRONG_LTR;
    }

    static TextView text(Context c, String s, float size, int color) {
        return text(new TextView(c), c, s, size, color);
    }

    private static TextView text(TextView v, Context c, String s, float size, int color) {
        v.setText(T.t(s));
        v.setTextSize(size);
        v.setTextColor(color);
        v.setTypeface(BODY);
        return v;
    }

    /** Seitenname oder große Zahl in der Schrift der Überschriften. */
    static TextView head(Context c, String s, float size) {
        TextView v = text(c, s, size, TEXT);
        v.setTypeface(HEAD);
        return v;
    }

    static TextView title(Context c, String s) {
        TextView v = text(c, s, 20, TEXT);
        v.setTypeface(HEAD);
        v.setPadding(0, dp(c, 24), 0, dp(c, 10));
        if (android.os.Build.VERSION.SDK_INT >= 28) v.setAccessibilityHeading(true);
        return v;
    }

    static TextView button(Context c, String s, boolean primary, View.OnClickListener l) {
        TextView v = text(primary ? new TextView(c) : new Wide(c), c, s, primary ? 18 : 15, primary ? ON_ACCENT : TEXT);
        v.setTypeface(STRONG);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(c, primary ? 64 : 48));
        v.setPadding(dp(c, 16), dp(c, 8), dp(c, 16), dp(c, 8));
        v.setBackground(box(c, primary ? ACCENT : RAISED, primary ? 28 : ROUND));
        v.setOnClickListener(l);
        return v;
    }

    /** So viele kleine Knöpfe stehen höchstens nebeneinander. */
    private static final int TOOLS = 3;

    /** Ein Knopf über die ganze Breite, kein farbiger. Nur an der Klasse zu erkennen. */
    private static final class Wide extends TextView {
        Wide(Context c) {
            super(c);
        }
    }

    private static boolean tool(View v) {
        return v instanceof Wide && v.getVisibility() == View.VISIBLE;
    }

    /** Macht aus den großen Knöpfen, die ganz unten auf der Seite stehen, kleine nebeneinander. last kommt schmal ans Ende, null = ohne. */
    static void tools(Context c, LinearLayout page, TextView last) {
        int end = page.getChildCount(), from = end;
        // Unter den Knöpfen steht manchmal noch eine Erklärung.
        while (from > 0 && page.getChildAt(from - 1) instanceof TextView && !tool(page.getChildAt(from - 1))) from--;
        boolean note = from < end;
        end = from;
        while (from > 0 && tool(page.getChildAt(from - 1))) from--;
        java.util.List<TextView> all = new java.util.ArrayList<>();
        // Ein einzelner mitten auf der Seite bleibt, wie er ist, und „Zurück“ ganz oben auch.
        if (from > 0 && (!note || end - from > 1)) for (int i = from; i < end; i++) {
            all.add((TextView) page.getChildAt(from));
            page.removeViewAt(from);
        }
        if (note && last != null) {
            line(c, page, from, all, null);
            line(c, page, page.getChildCount(), java.util.Collections.singletonList(last), last);
            return;
        }
        if (last != null) all.add(last);
        line(c, page, from, all, last);
    }

    private static void line(Context c, LinearLayout page, int at, java.util.List<TextView> all, TextView last) {
        LinearLayout row = null;
        for (int k = 0; k < all.size(); k++) {
            TextView v = all.get(k);
            if (k % TOOLS == 0) {
                row = row(c);
                row.setGravity(Gravity.CENTER);
                page.addView(row, at++, full(c, k == 0 ? 20 : 6));
            }
            v.setTextSize(13);
            v.setMinHeight(dp(c, 44));
            v.setPadding(dp(c, 8), dp(c, 6), dp(c, 8), dp(c, 6));
            LinearLayout.LayoutParams p = v == last ? new LinearLayout.LayoutParams(dp(c, 56), LinearLayout.LayoutParams.WRAP_CONTENT) : share(c, 0);
            if (k % TOOLS > 0) p.setMarginStart(dp(c, 6));
            row.addView(v, p);
        }
    }

    /** Eine Zeile mit Stern zum Merken. */
    static LinearLayout starred(Context c, String name, String text, boolean on, Runnable star, Runnable action) {
        LinearLayout row = row(c), box = column(c);
        row.setBackground(box(c, SURFACE, ROUND));
        View badge = Look.badge(c, name, 40);
        row.setPaddingRelative(dp(c, badge == null ? 16 : 12), 0, 0, 0);
        Look.lead(row, badge);
        box.setPadding(0, dp(c, 13), 0, dp(c, 13));
        TextView title = text(c, Beta.name(name), 16, TEXT);
        title.setTypeface(STRONG);
        box.addView(title);
        if (!text.isEmpty()) box.addView(text(c, text, 14, DIM));
        row.addView(box, share(c, 0));
        ImageView i = icon(c, on ? R.drawable.ic_star : R.drawable.ic_star_empty, on ? T.t("{0} aus den Favoriten nehmen", name) : T.t("{0} zu den Favoriten", name), star);
        i.setImageTintList(ColorStateList.valueOf(on ? ACCENT : DIM));
        row.addView(i, new LinearLayout.LayoutParams(dp(c, 56), dp(c, 56)));
        row.setOnClickListener(v -> action.run());
        return row;
    }

    static ImageView icon(Context c, int image, String name, Runnable action) {
        ImageView i = new ImageView(c);
        i.setImageResource(image);
        i.setImageTintList(ColorStateList.valueOf(TEXT));
        i.setScaleType(ImageView.ScaleType.CENTER);
        i.setContentDescription(T.t(name));
        i.setOnClickListener(v -> action.run());
        return i;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams full(Context c, float top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(c, top);
        return p;
    }

    static LinearLayout.LayoutParams share(Context c, float start) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        p.setMarginStart(dp(c, start));
        return p;
    }

    static void select(TextView v, boolean on) {
        v.setBackground(box(v.getContext(), on ? ACCENT : RAISED, ROUND));
        v.setTextColor(on ? ON_ACCENT : TEXT);
        v.setSelected(on);
    }

    /** Eine Zeile, in der immer genau eines gewählt ist. */
    static LinearLayout choice(Context c, String[] names, int current, IntCallback done) {
        LinearLayout row = row(c);
        TextView[] all = new TextView[names.length];
        for (int i = 0; i < names.length; i++) {
            int k = i;
            all[i] = button(c, names[i], false, v -> {
                for (int j = 0; j < all.length; j++) select(all[j], j == k);
                done.set(k);
            });
            int side = dp(c, names.length == 4 ? 2 : 4);
            all[i].setPadding(side, dp(c, 4), side, dp(c, 4));
            // Vier lange Wörter nebeneinander passen sonst nicht, etwa „Wöchentlich“.
            all[i].setTextSize(names.length > 4 ? 13 : names.length == 4 && names[i].length() > 9 ? 12 : 14);
            // Was in eine Zeile nicht passt, bekommt eine zweite, und alle Felder werden gleich hoch.
            all[i].setMaxLines(2);
            select(all[i], i == current);
            LinearLayout.LayoutParams p = share(c, i == 0 ? 0 : 6);
            p.height = ViewGroup.LayoutParams.MATCH_PARENT;
            row.addView(all[i], p);
        }
        return row;
    }

    /** Wie choice, aber zwei je Zeile für längere Namen. */
    static LinearLayout grid(Context c, String[] names, int current, IntCallback done) {
        LinearLayout box = column(c);
        TextView[] all = new TextView[names.length];
        LinearLayout row = null;
        for (int i = 0; i < names.length; i++) {
            int k = i;
            all[i] = button(c, names[i], false, v -> {
                for (int j = 0; j < all.length; j++) select(all[j], j == k);
                done.set(k);
            });
            select(all[i], i == current);
            if (i % 2 == 0) {
                row = row(c);
                box.addView(row, full(c, i == 0 ? 0 : 6));
            }
            row.addView(all[i], share(c, i % 2 == 0 ? 0 : 6));
        }
        return box;
    }

    /** Vier Stimmungen nebeneinander. Nochmal antippen nimmt die Auswahl zurück. */
    static LinearLayout moodRow(Context c, int current, IntCallback done) {
        LinearLayout row = row(c);
        for (int i = 1; i < Mood.NAMES.length; i++) {
            int mood = i;
            boolean on = i == current;
            LinearLayout b = column(c);
            b.setGravity(Gravity.CENTER);
            b.setPadding(0, dp(c, 8), 0, dp(c, 8));
            b.setBackground(box(c, on ? ACCENT : RAISED, ROUND));
            TextView face = text(c, Mood.EMOJI[i], 28, TEXT), name = text(c, Mood.NAMES[i], 12, on ? ON_ACCENT : TEXT);
            face.setGravity(Gravity.CENTER);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(1);
            b.addView(face);
            b.addView(name);
            b.setSelected(on);
            b.setContentDescription(T.t("Stimmung: {0}", Mood.NAMES[i]));
            b.setOnClickListener(v -> done.set(on ? 0 : mood));
            row.addView(b, share(c, i == 1 ? 0 : 6));
        }
        return row;
    }

    /** Eine Zeile mit Timer-Auswahl: aus, feste Zeiten und eine eigene Zeit. */
    static LinearLayout timerRow(Context c, int current, IntCallback done) {
        int[] fixed = {0, 15, 30, 60};
        LinearLayout row = row(c);
        boolean custom = true;
        for (int m : fixed) {
            TextView b = button(c, m == 0 ? T.t("Aus") : m + "", false, v -> done.set(m));
            b.setContentDescription(m == 0 ? T.t("Timer aus") : T.t("{0} Minuten", m));
            b.setPadding(0, 0, 0, 0);
            select(b, m == current);
            custom &= m != current;
            row.addView(b, share(c, m == 0 ? 0 : 8));
        }
        TextView b = button(c, custom ? T.t("{0} Min", current) : T.t("Eigene"), false, v -> pickMinutes(c, current, done));
        b.setPadding(0, 0, 0, 0);
        select(b, custom);
        LinearLayout.LayoutParams p = share(c, 8);
        p.weight = 1.5f;
        row.addView(b, p);
        return row;
    }

    private static void pickMinutes(Context c, int current, IntCallback done) {
        LinearLayout box = row(c);
        box.setGravity(Gravity.CENTER);
        box.setPadding(0, dp(c, 16), 0, 0);
        NumberPicker h = new NumberPicker(c), m = new NumberPicker(c);
        h.setMaxValue(11);
        m.setMaxValue(59);
        h.setValue(current / 60);
        m.setValue(current % 60);
        box.addView(h);
        box.addView(text(c, T.t("Std"), 16, DIM));
        box.addView(m);
        box.addView(text(c, T.t("Min"), 16, DIM));
        new Popup(c).setTitle(T.t("Ausschalten nach")).setView(box)
                .setNegativeButton(T.t("Abbrechen"), null)
                .setPositiveButton(T.t("Übernehmen"), (d, w) -> {
                    h.clearFocus();
                    m.clearFocus();
                    done.set(h.getValue() * 60 + m.getValue());
                }).show();
    }
}
