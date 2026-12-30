package app.zwergentakt;

import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Übersetzung. Im Quelltext stehen die deutschen Texte, sie sind zugleich der Schlüssel in assets/lang/&lt;Sprache&gt;.tsv.
 * Fehlt eine Übersetzung, bleibt der Text deutsch. Gespeichert wird immer Deutsch, übersetzt wird erst beim Anzeigen,
 * damit sich Handys mit verschiedenen Sprachen ein Profil teilen können.
 */
final class T {
    static final String[] CODES = {"de", "en", "fr", "es", "it", "pl", "cs", "nl", "pt", "tr", "uk", "ru", "ar"}, NAMES = {"Deutsch", "English", "Français", "Español", "Italiano", "Polski", "Čeština", "Nederlands", "Português", "Türkçe", "Українська", "Русский", "العربية"};
    /** Trennt in der Übersetzung die Formen je nach Anzahl, siehe pick; bestimmend ist die erste Zahl im Text. */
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
        // „Mehr“ heißt auf Niederländisch „Meer“, und „Meer“ wäre selbst wieder ein deutsches Stichwort.
        // Ein unsichtbares Zeichen am Ende (U+2060) verhindert, dass so ein Wort ein zweites Mal übersetzt wird.
        for (Map.Entry<String, String> e : m.entrySet()) {
            String again = m.get(e.getValue());
            if (again != null && !again.equals(e.getValue())) e.setValue(e.getValue() + "\u2060");
        }
        words = m;
        lang = code;
    }

    static Locale locale() {
        return lang.equals("de") ? Locale.GERMANY : lang.equals("en") ? Locale.UK : Locale.forLanguageTag(lang.equals("ar") ? "ar-u-nu-latn" : lang);
    }

    /** Wird von rechts nach links geschrieben. */
    static boolean rtl() {
        return lang.equals("ar");
    }

    private static final String[] MONTHS = {
            "styczeń luty marzec kwiecień maj czerwiec lipiec sierpień wrzesień październik listopad grudzień",
            "leden únor březen duben květen červen červenec srpen září říjen listopad prosinec",
            "январь февраль март апрель май июнь июль август сентябрь октябрь ноябрь декабрь",
            "січень лютий березень квітень травень червень липень серпень вересень жовтень листопад грудень"};

    static DateTimeFormatter date(String pattern) {
        String p = t(pattern);
        int at = p.indexOf("LLLL"), n = at < 0 ? -1 : Arrays.asList("pl", "cs", "ru", "uk").indexOf(lang);
        if (n < 0) return DateTimeFormatter.ofPattern(p, locale());
        // Der Monat ohne Tag steht hier im Nominativ, das kann nicht jeder Browser.
        Map<Long, String> names = new HashMap<>();
        String[] m = MONTHS[n].split(" ");
        for (int i = 0; i < 12; i++) names.put(i + 1L, m[i]);
        java.time.format.DateTimeFormatterBuilder b = new java.time.format.DateTimeFormatterBuilder();
        if (at > 0) b.appendPattern(p.substring(0, at));
        b.appendText(java.time.temporal.ChronoField.MONTH_OF_YEAR, names);
        if (at + 4 < p.length()) b.appendPattern(p.substring(at + 4));
        return b.toFormatter(locale());
    }

    static String t(String s) {
        s = Edition.text(s);
        return s == null || words.isEmpty() ? s : marks(word(s));
    }

    /**
     * Zwischen arabischem Text dreht Android Zahlengruppen um, aus „116 117“ würde „117 116“.
     * Ein unsichtbares Zeichen davor und danach (U+200E) hält Rufnummern, Bereiche, Vorzeichen, Grad und Paragrafen zusammen.
     */
    static String marks(String s) {
        return rtl() ? GROUPS.matcher(DONE.matcher(s).replaceAll("")).replaceAll("\u200E$0\u200E") : s;
    }

    /** Schon gesetzte Zeichen, damit eingesetzte Texte sie nicht doppelt bekommen. */
    private static final java.util.regex.Pattern DONE = java.util.regex.Pattern.compile("\\u200E(?=[+(\\d§-])|(?<=\\w)\\u200E");

    private static final java.util.regex.Pattern GROUPS = java.util.regex.Pattern.compile(
            "(?<![\\d%])(?:[+(]*\\d+(?:[ ()/-]+\\d+)+|[+-]\\d+(?:[.,]\\d+)*(?: ?°C)?|\\d+(?:[.,]\\d+)* ?°C|§+ ?\\d+ [A-Z]\\w+)");

    private static String word(String s) {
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
        return marks(b.toString());
    }

    private static String form(String[] forms, Object[] args) {
        for (Object a : args) {
            String s = String.valueOf(a);
            if (!s.matches("-?\\d+([.,]\\d+)?")) continue;
            boolean whole = s.matches("-?\\d+");
            long n = whole ? Math.abs(Long.parseLong(s)) : 0;
            int i = whole ? pick(n) : forms.length > 2 ? lang.equals("ar") ? 3 : 1 : lang.equals("fr") && s.matches("[01][.,].*") ? 0 : 1;
            return forms[Math.min(i, forms.length - 1)];
        }
        return forms[forms.length - 1];
    }

    /** Welche Form zur ganzen Zahl gehört. Gibt es weniger Formen, gilt die letzte. */
    private static int pick(long n) {
        long ten = n % 10, hundred = n % 100;
        boolean few = ten >= 2 && ten <= 4 && (hundred < 12 || hundred > 14);
        switch (lang) {
            case "fr": return n <= 1 ? 0 : 1;
            case "pl": return n == 1 ? 0 : few ? 1 : 2;
            case "cs": return n == 1 ? 0 : n >= 2 && n <= 4 ? 1 : 2;
            case "uk": case "ru": return ten == 1 && hundred != 11 ? 0 : few ? 1 : 2;
            // Einzahl, Zweizahl, 3 bis 10, alles Übrige
            case "ar": return n == 1 ? 0 : n == 2 ? 1 : hundred >= 3 && hundred <= 10 ? 2 : 3;
            default: return n == 1 ? 0 : 1;
        }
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
