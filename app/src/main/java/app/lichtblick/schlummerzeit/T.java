package app.lichtblick.schlummerzeit;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Übersetzung. Im Quelltext stehen die deutschen Texte, sie sind zugleich der Schlüssel in assets/lang/&lt;Sprache&gt;.tsv.
 * Fehlt eine Übersetzung, bleibt der Text deutsch. Gespeichert wird immer Deutsch, übersetzt wird erst beim Anzeigen,
 * damit sich Handys mit verschiedenen Sprachen ein Profil teilen können.
 */
final class T {
    static final String[] CODES = {"de", "en", "fr", "es", "pl", "cs"}, NAMES = {"Deutsch", "English", "Français", "Español", "Polski", "Čeština"};
    /** Trennt in der Übersetzung die Formen für 1, 2 bis 4 und mehr; bestimmend ist die erste Zahl im Text. */
    private static final String FORMS = "¦";
    private static final String[] PREFIXES = {"Impfung: ", "Geholfen hat: ", "Nicht geholfen hat: "};
    private static Map<String, String> words = new HashMap<>();
    static String lang = "de";

    private T() {}

    /** Je Zeile deutscher Text, Tabulator, Übersetzung; Zeilenumbrüche stehen als \n. */
    static void load(String code, String file) {
        Map<String, String> m = new HashMap<>();
        for (String line : file.split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0) m.put(line.substring(0, tab).replace("\\n", "\n"), line.substring(tab + 1).replace("\\n", "\n"));
        }
        words = m;
        lang = code;
    }

    static Locale locale() {
        return lang.equals("de") ? Locale.GERMANY : lang.equals("en") ? Locale.UK : new Locale(lang);
    }

    static DateTimeFormatter date(String pattern) {
        return DateTimeFormatter.ofPattern(t(pattern), locale());
    }

    static String t(String s) {
        if (s == null || words.isEmpty()) return s;
        String w = words.get(s);
        if (w != null) return w;
        for (String p : PREFIXES) if (s.startsWith(p)) {
            String rest = s.substring(p.length());
            return words.getOrDefault(p, p) + (words.containsKey(rest) ? words.get(rest) : list(rest));
        }
        return s;
    }

    /** Text mit Platzhaltern {0}, {1} und so weiter. Auch die eingesetzten Texte werden übersetzt. */
    static String t(String s, Object... args) {
        String w = t(s);
        if (w.contains(FORMS)) w = form(w.split(FORMS), args);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < w.length(); i++) {
            char c = w.charAt(i);
            int end = c == '{' ? w.indexOf('}', i) : -1;
            if (end < 0 || end - i > 3) b.append(c);
            else {
                Object a = args[Integer.parseInt(w.substring(i + 1, end))];
                b.append(a instanceof String ? t((String) a) : String.valueOf(a));
                i = end;
            }
        }
        return b.toString();
    }

    private static String form(String[] forms, Object[] args) {
        for (Object a : args) {
            String s = String.valueOf(a);
            if (!s.matches("-?\\d+([.,]\\d+)?")) continue;
            boolean whole = s.matches("-?\\d+");
            long n = whole ? Math.abs(Long.parseLong(s)) : 0;
            int i = !whole ? (forms.length > 2 ? 1 : lang.equals("fr") && s.matches("[01][.,].*") ? 0 : 1) : n == 1 || n == 0 && lang.equals("fr") ? 0
                    : forms.length < 3 ? 1 : lang.equals("pl") ? n % 10 >= 2 && n % 10 <= 4 && (n % 100 < 12 || n % 100 > 14) ? 1 : 2 : n >= 2 && n <= 4 ? 1 : 2;
            return forms[Math.min(i, forms.length - 1)];
        }
        return forms[forms.length - 1];
    }

    static String[] all(String[] s) {
        String[] out = new String[s.length];
        for (int i = 0; i < s.length; i++) out[i] = t(s[i]);
        return out;
    }

    /** Eine gespeicherte Aufzählung, zum Beispiel „Fieber, Husten“ oder „links 5 Min, rechts 10 Min“. */
    static String list(String s) {
        if (words.isEmpty()) return s;
        String[] parts = s.split(", ", -1);
        for (int i = 0; i < parts.length; i++) {
            java.util.regex.Matcher m = SIDE.matcher(parts[i]);
            parts[i] = m.matches() ? t(m.group(1)) + " " + m.group(2) + " " + t("Min") : t(parts[i]);
        }
        return String.join(", ", parts);
    }

    private static final java.util.regex.Pattern SIDE = java.util.regex.Pattern.compile("(links|rechts) (\\d+) Min");
}
