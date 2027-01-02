package app.zwergentakt;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Lädt auf einen Tipp genau eine fremde Seite, ohne Cookies und ohne Angaben zu den Einträgen. */
final class WebPage {
    private static final int MOST = 4_000_000;

    private WebPage() {}

    /** Im Browser geht das nicht. */
    static boolean can() {
        return true;
    }

    static String load(String link) throws IOException {
        for (int i = 0; i < 5; i++) {
            if (!WebRecipe.open(link)) throw new IOException("Adresse");
            HttpURLConnection c = (HttpURLConnection) new URL(link).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15_000);
            c.setReadTimeout(20_000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (compatible; Zwergentakt)");
            c.setRequestProperty("Accept", "text/html");
            c.setRequestProperty("Accept-Language", T.lang + ", *;q=0.5");
            try {
                int status = c.getResponseCode();
                String next = c.getHeaderField("Location");
                if (status >= 300 && status < 400 && next != null) {
                    // Auch das Ziel einer Umleitung muss öffentlich und verschlüsselt sein.
                    link = new URL(new URL(link), next).toString().replaceFirst("^http:", "https:");
                    continue;
                }
                if (status != 200) throw new IOException("Status " + status);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                try (InputStream in = c.getInputStream()) {
                    byte[] b = new byte[16_384];
                    for (int n; (n = in.read(b)) > 0 && out.size() < MOST; ) out.write(b, 0, n);
                }
                return new String(out.toByteArray(), charset(c.getContentType(), out.toByteArray()));
            } finally {
                c.disconnect();
            }
        }
        throw new IOException("Umleitung");
    }

    private static String charset(String type, byte[] b) throws IOException {
        Matcher m = Pattern.compile("charset=[\"']?([A-Za-z0-9_-]+)", Pattern.CASE_INSENSITIVE).matcher(type + " " + new String(b, 0, Math.min(b.length, 2048), "ISO-8859-1"));
        try {
            return m.find() && java.nio.charset.Charset.isSupported(m.group(1)) ? m.group(1) : "UTF-8";
        } catch (IllegalArgumentException e) {
            return "UTF-8";
        }
    }
}
