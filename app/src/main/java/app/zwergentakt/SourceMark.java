package app.zwergentakt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Set;
import java.util.TreeSet;

/** Fingerabdruck einer Quelle, um Änderungen zu erkennen. Ohne Android-Klassen, damit es sich auf dem PC testen lässt. */
final class SourceMark {
    /** Kürzere Textstücke sind meist Menüs oder Zähler. */
    private static final int BLOCK = 40;
    /** So viel vom Text darf sich ändern, ohne dass es zählt, etwa Datum, Werbung oder Nachrichten am Rand. */
    private static final double SAME = 0.85;

    private SourceMark() {}

    /** PDF: Prüfsumme. Webseite: Prüfsummen ihrer Textabsätze. Leer, wenn nichts Brauchbares ankam. */
    static String of(byte[] body) {
        if (body.length > 4 && body[0] == '%' && body[1] == 'P' && body[2] == 'D' && body[3] == 'F') return "p:" + sha(body);
        String s = new String(body, StandardCharsets.UTF_8).replaceAll("(?is)<(script|style|noscript|svg|nav|header|footer)\\b.*?</\\1>", " ").replaceAll("(?s)<!--.*?-->", " ")
                .replaceAll("(?i)</?(b|i|em|strong|a|span|abbr|sup|sub)\\b[^>]*>", "");
        Set<String> blocks = new TreeSet<>();
        for (String t : s.split("<[^>]*>")) {
            String x = t.replaceAll("&[a-zA-Z#0-9]+;", " ").replaceAll("\\s+", " ").trim();
            if (x.length() >= BLOCK) blocks.add(Integer.toHexString(x.hashCode()));
        }
        return blocks.isEmpty() ? "" : "h:" + String.join(",", blocks);
    }

    /** Der ganze Text, bei dem schon eine geänderte Zahl zählt. Für Seiten ohne Datum und Meldungen am Rand. */
    static String exact(byte[] body) {
        String s = of(body);
        return s.startsWith("h:") ? "p:" + sha(s.getBytes(StandardCharsets.UTF_8)) : s;
    }

    /** Nur bestimmte Stellen einer Seite, etwa der Link zur gültigen Fassung. */
    static String of(byte[] body, String pattern) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(pattern).matcher(new String(body, StandardCharsets.UTF_8));
        Set<String> found = new TreeSet<>();
        while (m.find()) found.add(m.group());
        return found.isEmpty() ? "" : "p:" + String.join(",", found);
    }

    static boolean changed(String before, String after) {
        if (before.isEmpty() || after.isEmpty() || before.equals(after)) return false;
        if (!before.startsWith("h:") || !after.startsWith("h:")) return true;
        Set<String> a = set(before), b = set(after), both = new TreeSet<>(a);
        both.retainAll(b);
        return both.size() < SAME * Math.max(a.size(), b.size());
    }

    private static Set<String> set(String s) {
        return new TreeSet<>(java.util.Arrays.asList(s.substring(2).split(",")));
    }

    private static String sha(byte[] b) {
        try {
            StringBuilder s = new StringBuilder();
            for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", x));
            return s.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
