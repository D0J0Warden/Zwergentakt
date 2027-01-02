package app.zwergentakt;

import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/** Die Suche in „Alle Termine“: jeder Treffer mit seinem Tag, auch Müllabfuhr, Essensplan und Ferien. */
final class DateFind {
    /** So weit sucht sie in beide Richtungen, in Tagen. */
    private static final int AHEAD = 730, BACK = 366, PAGE = 40;

    static final class Hit {
        final long day;
        /** Was sich durchsuchen lässt, ohne den Tag. */
        final String text;
        final Consumer<LinearLayout> row;

        Hit(long day, String text, Consumer<LinearLayout> row) {
            this.day = day;
            this.text = text.toLowerCase(Locale.ROOT);
            this.row = row;
        }
    }

    private final MainActivity a;
    private final DatesPage dates;
    private EditText field;
    private String query = "";
    private List<Hit> all;
    private Runnable again = () -> {};

    DateFind(MainActivity a, DatesPage dates) {
        this.a = a;
        this.dates = dates;
    }

    boolean typing() {
        return field != null && field.isAttachedToWindow() && field.hasFocus();
    }

    void close() {
        if (typing()) a.getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(), 0);
        query = "";
        field = null;
        all = null;
    }

    /** Alle Wörter müssen vorkommen, auch der Tag zählt. Erst was kommt, dann Vergangenes, das neueste zuerst. */
    static List<Hit> search(List<Hit> all, String query, long today) {
        List<Hit> next = new ArrayList<>(), past = new ArrayList<>();
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return next;
        String[] words = q.split("\\s+");
        Map<Long, String> days = new LinkedHashMap<>();
        for (Hit h : all) {
            boolean fits = true;
            for (String w : words) if (fits && !h.text.contains(w)) fits = days.computeIfAbsent(h.day, d -> LocalDate.ofEpochDay(d).format(T.date("EEEE, d. MMMM yyyy")).toLowerCase(Locale.ROOT) + " " + LocalDate.ofEpochDay(d).format(T.date("d.M.yyyy"))).contains(w);
            if (fits) (h.day < today ? past : next).add(h);
        }
        next.sort((x, y) -> Long.compare(x.day, y.day));
        past.sort((x, y) -> Long.compare(y.day, x.day));
        next.addAll(past);
        return next;
    }

    /** Das Suchfeld. Solange etwas darin steht, ist statt body die Liste der Treffer zu sehen. */
    void draw(LinearLayout page, LinearLayout body) {
        all = null;
        LinearLayout list = Ui.column(a);
        field = a.field(T.t("Termine suchen, zum Beispiel Müllabfuhr"), query);
        field.setSingleLine();
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(android.text.Editable s) {
                if (query.equals(s.toString())) return;
                query = s.toString();
                        list.removeCallbacks(again);
                // Beim schnellen Tippen erst suchen, wenn kurz Ruhe ist.
                list.postDelayed(again = () -> show(list, body), 200);
            }
        });
        page.addView(Speech.field(a, field, false), Ui.full(a, 8));
        page.addView(list);
        page.addView(body);
        show(list, body);
    }

    /** Was nicht in Zeilen mit Uhrzeit passt, als Liste ab heute: Ferien oder Müllabfuhr. */
    void list(LinearLayout page, String none) {
        long today = LocalDate.now(a.zone).toEpochDay();
        List<Hit> l = dates.hits(today, today + AHEAD);
        l.sort((x, y) -> Long.compare(x.day, y.day));
        if (l.isEmpty()) a.life.hint(page, none);
        LinearLayout list = Ui.column(a);
        page.addView(list);
        rows(list, l, PAGE, today);
    }

    private void rows(LinearLayout list, List<Hit> l, int most, long today) {
        list.removeAllViews();
        long last = Long.MIN_VALUE;
        for (Hit h : l.subList(0, Math.min(most, l.size()))) {
            if (h.day != last) list.addView(Ui.title(a, title(h.day, today)));
            last = h.day;
            h.row.accept(list);
        }
        if (most < l.size()) list.addView(Ui.button(a, T.t("Weitere anzeigen ({0})", l.size() - most), false, v -> rows(list, l, most + PAGE, today)), Ui.full(a, 12));
    }

    private void show(LinearLayout list, LinearLayout body) {
        list.removeAllViews();
        boolean on = !query.trim().isEmpty();
        body.setVisibility(on ? android.view.View.GONE : android.view.View.VISIBLE);
        if (!on) return;
        long today = LocalDate.now(a.zone).toEpochDay();
        if (all == null) all = dates.hits(today - BACK, today + AHEAD);
        List<Hit> l = search(all, query, today);
        list.addView(Ui.text(a, l.isEmpty() ? T.t("Nichts gefunden.") : l.size() == 1 ? T.t("1 Treffer") : T.t("{0} Treffer", l.size()), 14, Ui.DIM), Ui.full(a, 10));
        LinearLayout hits = Ui.column(a);
        list.addView(hits);
        rows(hits, l, PAGE, today);
        a.life.hint(list, T.t("Gesucht wird ein Jahr zurück und zwei Jahre voraus. Der Filter darüber gilt auch hier."));
    }

    /** Immer mit Jahr, denn die Treffer reichen weit. */
    private String title(long day, long today) {
        String s = LocalDate.ofEpochDay(day).format(T.date("EEEE, d. MMMM yyyy"));
        return day == today ? T.t("Heute") + ", " + s : day == today + 1 ? T.t("Morgen") + ", " + s : s;
    }
}
