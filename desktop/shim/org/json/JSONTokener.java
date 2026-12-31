package org.json;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;

/**
 * Ersetzt die gleichnamige Klasse der Bibliothek, die jedes Zeichen einzeln über einen Reader holt. Im Browser war das die größte Bremse der App.
 * Hier steht der ganze Text schon da, gesucht und geschnitten wird mit den Mitteln des Browsers.
 */
public class JSONTokener {
    private static final String END = ",:]}/\\\"[{;=#";
    private final String s;
    private int at;
    private boolean eof;
    /** Der nächste Schrägstrich und das nächste Zeilenende ab at, damit nicht jeder Text neu gesucht wird. */
    private int slash = -1, line = -1, feed = -1, zero = -1;

    public JSONTokener(String s) {
        this.s = s;
    }

    public JSONTokener(Reader r) {
        this(all(r));
    }

    public JSONTokener(InputStream in) {
        this(new InputStreamReader(in));
    }

    private static String all(Reader r) {
        StringBuilder b = new StringBuilder();
        char[] c = new char[8192];
        try (Reader in = new BufferedReader(r)) {
            for (int n; (n = in.read(c)) > 0; ) b.append(c, 0, n);
        } catch (IOException e) {
            throw new JSONException(e);
        }
        return b.toString();
    }

    public void back() {
        if (eof) eof = false;
        else if (at > 0) at--;
        else throw new JSONException("Stepping back two steps is not supported");
    }

    public static int dehexchar(char c) {
        return c >= '0' && c <= '9' ? c - '0' : c >= 'A' && c <= 'F' ? c - 'A' + 10 : c >= 'a' && c <= 'f' ? c - 'a' + 10 : -1;
    }

    public boolean end() {
        return eof;
    }

    public boolean more() {
        return at < s.length();
    }

    public char next() {
        if (at < s.length()) return s.charAt(at++);
        eof = true;
        return 0;
    }

    public char next(char c) {
        char n = next();
        if (n != c) throw syntaxError("Expected '" + c + "' and instead saw '" + n + "'");
        return n;
    }

    public String next(int n) {
        if (at + n > s.length()) throw syntaxError("Substring bounds error");
        at += n;
        return s.substring(at - n, at);
    }

    public char nextClean() {
        for (;;) {
            char c = next();
            if (c == 0 || c > ' ') return c;
        }
    }

    private int find(String what, int known) {
        if (known >= at) return known;
        int i = web.Js.find(s, what, at);
        return i < 0 ? Integer.MAX_VALUE : i;
    }

    public String nextString(char quote) {
        StringBuilder b = null;
        for (;;) {
            int end = web.Js.find(s, quote == '"' ? "\"" : "'", at);
            slash = find("\\", slash);
            line = find("\n", line);
            feed = find("\r", feed);
            zero = find("\0", zero);
            int stop = Math.min(end < 0 ? Integer.MAX_VALUE : end, slash);
            if (stop == Integer.MAX_VALUE || Math.min(line, Math.min(feed, zero)) < stop) throw syntaxError("Unterminated string");
            String part = s.substring(at, stop);
            at = stop + 1;
            if (stop == end) return b == null ? part : b.append(part).toString();
            if (b == null) b = new StringBuilder();
            b.append(part);
            char c = next();
            switch (c) {
                case 'b': b.append('\b'); break;
                case 't': b.append('\t'); break;
                case 'n': b.append('\n'); break;
                case 'f': b.append('\f'); break;
                case 'r': b.append('\r'); break;
                case 'u':
                    try {
                        b.append((char) Integer.parseInt(next(4), 16));
                    } catch (NumberFormatException e) {
                        throw syntaxError("Illegal escape.", e);
                    }
                    break;
                case '"':
                case '\'':
                case '\\':
                case '/': b.append(c); break;
                default: throw syntaxError("Illegal escape.");
            }
        }
    }

    public String nextTo(char d) {
        return nextTo(String.valueOf(d));
    }

    public String nextTo(String d) {
        int from = at;
        for (;;) {
            char c = next();
            if (d.indexOf(c) >= 0 || c == 0 || c == '\n' || c == '\r') {
                if (c != 0) back();
                return s.substring(from, at).trim();
            }
        }
    }

    public Object nextValue() {
        char c = nextClean();
        switch (c) {
            case '{':
                back();
                return new JSONObject(this);
            case '[':
                back();
                return new JSONArray(this);
            default:
                return nextSimpleValue(c);
        }
    }

    Object nextSimpleValue(char c) {
        if (c == '"' || c == '\'') return nextString(c);
        int from = eof ? at : at - 1;
        boolean whole = c == '-' || c >= '0' && c <= '9';
        while (c >= ' ' && END.indexOf(c) < 0) {
            whole &= c >= '0' && c <= '9' || c == '-' && at - 1 == from;
            c = next();
        }
        if (!eof) back();
        String t = s.substring(from, at).trim();
        if (t.isEmpty()) throw syntaxError("Missing value");
        int n = t.length();
        // Ganze Zahlen ohne Umweg über BigInteger, alles andere wie in der Bibliothek.
        if (whole && n < 16 && n == at - from && t.charAt(0) != '0' && !(t.charAt(0) == '-' && (n == 1 || t.charAt(1) == '0')) || t.equals("0")) {
            double v = web.Js.number(t);
            if (v == (int) v) return (int) v;
            return (long) v;
        }
        return JSONObject.stringToValue(t);
    }

    public char skipTo(char to) {
        int i = web.Js.find(s, String.valueOf(to), at);
        if (i < 0) return 0;
        at = i;
        return to;
    }

    public JSONException syntaxError(String message) {
        return new JSONException(message + this);
    }

    public JSONException syntaxError(String message, Throwable e) {
        return new JSONException(message + this, e);
    }

    @Override
    public String toString() {
        return " at " + at;
    }

    public void close() {}
}
