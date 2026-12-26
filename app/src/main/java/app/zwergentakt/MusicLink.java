package app.zwergentakt;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Erkennt Links zu Spotify und Amazon Music. Beide spielen nur in ihrer eigenen App. */
final class MusicLink {
    static final String SPOTIFY = "com.spotify.music", AMAZON = "com.amazon.mp3";
    private static final Pattern SPOTIFY_WEB = Pattern.compile("https?://open\\.spotify\\.com/(?:intl-[a-z-]+/)?(playlist|album|track|artist|episode|show)/([A-Za-z0-9]{22})(\\?\\S*)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern SPOTIFY_URI = Pattern.compile("spotify:(playlist|album|track|artist|episode|show):([A-Za-z0-9]{22})");
    private static final Pattern SPOTIFY_SHORT = Pattern.compile("https?://(?:spotify\\.link|spotify\\.app\\.link)/([A-Za-z0-9_-]+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern AMAZON_WEB = Pattern.compile("https?://music\\.amazon\\.(com\\.[a-z]{2}|co\\.[a-z]{2}|[a-z]{2,3})/([A-Za-z0-9_-]+(?:/[A-Za-z0-9._-]+)*)/?(\\?\\S*)?", Pattern.CASE_INSENSITIVE);
    private static final Pattern PART = Pattern.compile("(?:pt|trackAsin|marketplaceId|musicTerritory)=[A-Za-z0-9._-]+");

    private MusicLink() {}

    /** Der bereinigte Link ohne Kennungen des Teilenden, null = keiner dabei. */
    static String parse(String text) {
        if (text == null) return null;
        Matcher m = SPOTIFY_WEB.matcher(text);
        if (m.find()) return "https://open.spotify.com/" + m.group(1).toLowerCase(Locale.ROOT) + "/" + m.group(2) + query(m.group(3));
        m = SPOTIFY_URI.matcher(text);
        if (m.find()) return "https://open.spotify.com/" + m.group(1) + "/" + m.group(2);
        m = SPOTIFY_SHORT.matcher(text);
        if (m.find()) return "https://spotify.link/" + m.group(1);
        m = AMAZON_WEB.matcher(text);
        if (m.find()) return "https://music.amazon." + m.group(1).toLowerCase(Locale.ROOT) + "/" + m.group(2) + query(m.group(3));
        return null;
    }

    /** Behält nur, was zum Öffnen nötig ist. */
    private static String query(String q) {
        if (q == null) return "";
        StringBuilder b = new StringBuilder();
        for (String p : q.substring(1).split("&")) if (PART.matcher(p).matches()) b.append(b.length() == 0 ? '?' : '&').append(p);
        return b.toString();
    }

    static boolean amazon(String link) {
        return link.startsWith("https://music.amazon.");
    }

    static String app(String link) {
        return amazon(link) ? AMAZON : SPOTIFY;
    }

    static String name(String link) {
        return amazon(link) ? "Amazon Music" : "Spotify";
    }

    /** Amazon Music hat je Land eine eigene Adresse. */
    static String amazonHome(String country) {
        String end = country.matches("DE|AT") ? "de" : country.matches("FR|ES|IT") ? country.toLowerCase(Locale.ROOT) : country.equals("GB") ? "co.uk" : "com";
        return "https://music.amazon." + end;
    }
}
