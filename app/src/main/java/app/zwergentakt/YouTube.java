package app.zwergentakt;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Erkennt YouTube-Links in geteiltem oder eingefügtem Text. */
final class YouTube {
    static final String TERMS = "https://www.youtube.com/t/terms", PRIVACY = "https://policies.google.com/privacy";
    private static final Pattern URL = Pattern.compile("(?:https?://)?(?:[a-z]+\\.)?(?:youtube\\.com|youtu\\.be)/\\S+", Pattern.CASE_INSENSITIVE);
    private static final Pattern VIDEO = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern LIST = Pattern.compile("[A-Za-z0-9_-]{10,80}");

    private YouTube() {}

    /** {Video, Playlist}, jeweils "" wenn nicht vorhanden; null, wenn kein Link erkannt wurde. */
    static String[] parse(String text) {
        if (text == null) return null;
        Matcher m = URL.matcher(text);
        if (!m.find()) return null;
        String url = m.group();
        if (!url.contains("://")) url = "https://" + url;
        URI u;
        try {
            u = new URI(url);
        } catch (URISyntaxException e) {
            return null;
        }
        String video = "", list = "";
        String path = u.getPath() == null ? "" : u.getPath();
        String[] parts = path.split("/");
        if (u.getHost().toLowerCase(java.util.Locale.ROOT).endsWith("youtu.be")) {
            if (parts.length > 1) video = parts[1];
        } else if (parts.length > 2 && parts[1].matches("shorts|embed|live|v")) {
            video = parts[2];
        }
        if (u.getRawQuery() != null) {
            for (String q : u.getRawQuery().split("&")) {
                if (q.startsWith("v=")) video = q.substring(2);
                if (q.startsWith("list=")) list = q.substring(5);
            }
        }
        if (!VIDEO.matcher(video).matches()) video = "";
        // „RD…“ sind persönliche Mixe, die lassen sich außerhalb von YouTube nicht abspielen.
        if (!LIST.matcher(list).matches() || list.startsWith("RD")) list = "";
        return video.isEmpty() && list.isEmpty() ? null : new String[] {video, list};
    }

    static boolean isVideo(String id) {
        return VIDEO.matcher(id).matches();
    }

    /** Derselbe Link für YouTube Music, wenn music. */
    static String link(String video, String list, boolean music) {
        String s = link(video, list);
        return music ? s.replace("www.", "music.") : s;
    }

    static String link(String video, String list) {
        if (video.isEmpty()) return "https://www.youtube.com/playlist?list=" + list;
        return "https://www.youtube.com/watch?v=" + video + (list.isEmpty() ? "" : "&list=" + list);
    }
}
