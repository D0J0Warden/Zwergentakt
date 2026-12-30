package app.zwergentakt;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import java.text.DecimalFormatSymbols;

/** Beträge lesen und schon beim Tippen ordnen: Tausenderpunkte, ein Komma, zwei Stellen dahinter. In der Schreibweise der Sprache. */
final class Money {
    /** Höchstens so viele Stellen vor dem Komma. */
    private static final int LONGEST = 5;

    private Money() {}

    static char point() {
        return DecimalFormatSymbols.getInstance(T.locale()).getDecimalSeparator() == ',' ? ',' : '.';
    }

    static char group() {
        char c = DecimalFormatSymbols.getInstance(T.locale()).getGroupingSeparator();
        return Character.isWhitespace(c) || Character.isSpaceChar(c) ? '\u00a0' : point() == ',' ? '.' : ',';
    }

    /** Ein Betrag fürs Eingabefeld, 0 = leer. */
    static String text(long cents) {
        return cents <= 0 ? "" : grouped(cents / 100 + "") + point() + (cents % 100 < 10 ? "0" : "") + cents % 100;
    }

    /** Cent aus „2“, „2,50“, „1.5“ oder „1.250,00 €“, -1 = unverständlich. */
    static int read(String s) {
        String x = s.replaceAll("[^0-9.,]", "");
        int at = Math.max(x.lastIndexOf(','), x.lastIndexOf('.'));
        String whole = x, part = "";
        if (at >= 0) {
            char c = x.charAt(at);
            boolean both = x.indexOf(c == ',' ? '.' : ',') >= 0, once = x.indexOf(c) == at;
            // „1.250“ ist auf Deutsch ein Tausender, „1.25“ ein Komma auf der falschen Taste.
            if (once && (both || c != group() || x.length() - at != 4)) {
                whole = x.substring(0, at);
                part = x.substring(at + 1);
            }
        }
        if (!whole.matches("\\d+|\\d{1,3}([.,])\\d{3}(\\1\\d{3})*") || !part.matches("\\d{0,2}")) return -1;
        whole = whole.replaceAll("[.,]", "").replaceFirst("^0+(?=\\d)", "");
        if (whole.length() > LONGEST) return -1;
        return Integer.parseInt(whole) * 100 + Integer.parseInt((part + "00").substring(0, 2));
    }

    private static String grouped(String digits) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) b.append(group());
            b.append(digits.charAt(i));
        }
        return b.toString();
    }

    /** Was nach einer Änderung im Feld steht. Was nicht passt, etwa eine dritte Stelle hinter dem Komma, bleibt weg. */
    static String typed(String before, String now) {
        int from = 0, end = 0, most = Math.min(before.length(), now.length());
        while (from < most && before.charAt(from) == now.charAt(from)) from++;
        while (end < most - from && before.charAt(before.length() - 1 - end) == now.charAt(now.length() - 1 - end)) end++;
        String left = now.substring(0, from), fresh = now.substring(from, now.length() - end), right = now.substring(now.length() - end);
        if (left.isEmpty() && right.isEmpty() && fresh.length() > 1) {
            // Eingefügt oder vom Programm gesetzt.
            int c = read(fresh);
            return c < 0 ? before : text(c);
        }
        // Wer einen Tausenderpunkt löscht, meint die Ziffer davor.
        if (fresh.isEmpty() && before.length() - now.length() == 1 && before.charAt(from) == group() && from > 0) left = left.substring(0, from - 1);
        String g = group() + "", p = point() + "";
        left = left.replace(g, "");
        right = right.replace(g, "");
        if (fresh.length() == 1 && ".,".contains(fresh)) fresh = p;
        fresh = fresh.replaceAll("[^0-9" + p + "]", "");
        if (left.contains(p) || right.contains(p)) fresh = fresh.replace(p, "");
        String x = left + fresh + right;
        int at = x.indexOf(p);
        String whole = (at < 0 ? x : x.substring(0, at)).replaceFirst("^0+(?=\\d)", ""), part = at < 0 ? "" : x.substring(at + 1).replace(p, "");
        if (whole.length() > LONGEST) return before;
        // Ein Komma mitten in der Zahl schneidet den Rest ab, eine Ziffer zu viel bleibt weg.
        if (part.length() > 2) {
            if (!fresh.equals(p)) return before;
            part = part.substring(0, 2);
        }
        if (at < 0) return grouped(whole);
        return (whole.isEmpty() ? "0" : grouped(whole)) + p + part;
    }

    /** Lässt ein Feld seinen Betrag selbst ordnen. */
    static void watch(EditText e) {
        e.addTextChangedListener(new TextWatcher() {
            private String last = e.getText().toString();
            private boolean own;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                String now = s.toString();
                if (own || now.equals(last)) return;
                last = typed(last, now);
                if (last.equals(now)) return;
                // Der Cursor bleibt vor denselben Ziffern stehen.
                int behind = signs(now.substring(Math.min(now.length(), Math.max(0, e.getSelectionEnd())))), at = last.length();
                while (at > 0 && signs(last.substring(at)) < behind) at--;
                own = true;
                e.setText(last);
                e.setSelection(at);
                own = false;
            }
        });
        e.setOnFocusChangeListener((v, on) -> {
            int c = on ? -1 : read(e.getText().toString());
            if (c > 0) e.setText(text(c));
        });
    }

    private static int signs(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (Character.isDigit(s.charAt(i)) || s.charAt(i) == point()) n++;
        return n;
    }
}
