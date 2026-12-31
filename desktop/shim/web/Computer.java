package web;

/** Am Computer heißt das Handy Gerät. Beide Wörter sind sächlich, der Satz bleibt also richtig. */
public final class Computer {
    private Computer() {}

    public static String text(String s) {
        if (s == null || !s.contains("Handy")) return s;
        return s.replace("Handykalender", "Kalender").replace("Handy und Geräte", "Computer und Geräte").replaceAll("\\b((?:des|dieses|deines|eines(?: anderen)?) )Handys\\b", "$1Geräts")
                .replaceAll("\\b((?:[Aa]uf|zu|zwischen|von|mit)(?: \\p{L}+)? |den anderen |allen |beiden |mehreren )Handys\\b", "$1Geräten")
                .replaceAll("\\bHandys\\b", "Geräte").replaceAll("\\bHandy\\b", "Gerät");
    }
}
