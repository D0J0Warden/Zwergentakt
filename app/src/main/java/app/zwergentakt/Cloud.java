package app.zwergentakt;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Zwei Ordner in der Nextcloud einer Organisation, ab Version 29: In den Eingang legen Familien Briefe, sehen dort aber nichts. Aus dem Ausgang holen sie Dokumente.
 */
final class Cloud {
    private static final int LIST = 4_000_000;
    static final String FOLDER = "Zwergentakt-Post", IN = "Eingang", OUT = "Ausgang";
    static final class Entry {
        final String name;
        final long at, size;

        Entry(String name, long at, long size) {
            this.name = name;
            this.at = at;
            this.size = size;
        }
    }

    private final String url, token, auth;

    private Cloud(String url, String token, String auth) {
        this.url = url;
        this.token = token;
        this.auth = auth;
    }

    static boolean valid(String url) {
        return url.length() < 200 && (url.matches("https://[A-Za-z0-9.-]+(:[0-9]{1,5})?(/[A-Za-z0-9._~-]+)*") || Http.local && url.matches("http://localhost:[0-9]+(/[a-z]+)*"));
    }

    /** Was jemand eintippt oder aus dem Browser kopiert. Leer = keine Adresse. */
    static String tidy(String text) {
        String s = text.trim().replaceFirst("(?i)^https://", "").replaceFirst("(/index\\.php)?/(apps|login|s|remote\\.php|settings)(/.*)?$", "").replaceFirst("(/index\\.php)?/*(\\?.*)?$", "");
        if (Http.local && s.startsWith("http://")) return valid(s) ? s : "";
        if (s.contains("://") || !s.contains(".")) return "";
        int i = s.indexOf('/');
        s = "https://" + (i < 0 ? s.toLowerCase(Locale.ROOT) : s.substring(0, i).toLowerCase(Locale.ROOT) + s.substring(i));
        return valid(s) ? s : "";
    }

    /** Über einen öffentlichen Link, ohne Konto. */
    static Cloud shared(String url, String token) {
        return new Cloud(url, token, "");
    }

    /** Mit dem Konto der Organisation. password = App-Passwort. */
    static Cloud owner(String url, String user, String password) {
        return new Cloud(url, user, "Basic " + Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8)));
    }

    private String dav(String folder, String name) {
        String at = auth.isEmpty() ? "/public.php/dav/files/" + Http.path(token) : "/remote.php/dav/files/" + Http.path(token) + "/" + FOLDER + (folder.isEmpty() ? "" : "/" + folder);
        return url + at + (name.isEmpty() ? "" : "/" + Http.path(name));
    }

    // ---------------------------------------------------------------- Einrichten

    /** Legt die Ordner an und gibt sie frei. Rückgabe: Kennungen der Links für Eingang und Ausgang. */
    String[] prepare() throws IOException {
        for (String f : new String[] {"", IN, OUT}) {
            Http.Reply r = send("MKCOL", dav(f, ""), new byte[0], LIST);
            // 405 = gibt es schon.
            if (r.status != 201 && r.status != 405) throw new Http.Failed(r.status);
        }
        return new String[] {share(IN, 4), share(OUT, 1)};
    }

    /** Die Cloud lässt Links nur auf Zeit oder nur mit Passwort zu. */
    static final int LIMITED = 1;

    private String share(String folder, int right) throws IOException {
        String api = url + "/ocs/v2.php/apps/files_sharing/api/v1/shares", body = "path=" + Http.path("/" + FOLDER + "/" + folder) + "&shareType=3&permissions=" + right;
        Http.Reply r = send("POST", api + "?format=json", body.getBytes(StandardCharsets.UTF_8), LIST);
        if (r.status == 403 || r.status == 400) throw new Http.Failed(LIMITED);
        if (r.status != 200) throw new Http.Failed(r.status);
        try {
            JSONObject o = new JSONObject(new String(r.body, StandardCharsets.UTF_8)).getJSONObject("ocs").getJSONObject("data");
            // Nextcloud hängt gern Rechte an, zum Beispiel zum Weiterteilen. Lesen darf im Eingang aber niemand.
            int got = o.optInt("permissions");
            if (!o.isNull("expiration") && !o.optString("expiration").isEmpty() || (got & 15) != right) {
                send("DELETE", api + "/" + Http.path(o.optString("id")) + "?format=json", new byte[0], LIST);
                throw new Http.Failed(LIMITED);
            }
            return o.getString("token");
        } catch (JSONException e) {
            throw new Http.Failed(r.status);
        }
    }

    /** Löscht beide Ordner samt Links. */
    void drop() throws IOException {
        Http.Reply r = send("DELETE", dav("", ""), new byte[0], LIST);
        if (r.status != 204 && r.status != 404) throw new Http.Failed(r.status);
    }

    // ---------------------------------------------------------------- Dateien

    private static final Pattern RESPONSE = Pattern.compile("<(?:\\w+:)?response[ >].*?</(?:\\w+:)?response>", Pattern.DOTALL);

    private static String tag(String xml, String name) {
        Matcher m = Pattern.compile("<(?:\\w+:)?" + name + "(?: [^>]*)?>([^<]*)<").matcher(xml);
        return m.find() ? m.group(1).trim() : "";
    }

    List<Entry> list(String folder) throws IOException {
        Http.Reply r = send("PROPFIND", dav(folder, ""), new byte[0], LIST);
        if (r.status != 207) throw new Http.Failed(r.status);
        List<Entry> l = new ArrayList<>();
        Matcher m = RESPONSE.matcher(new String(r.body, StandardCharsets.UTF_8));
        while (m.find()) {
            String href = tag(m.group(), "href"), size = tag(m.group(), "getcontentlength");
            // Der Ordner selbst endet mit einem Schrägstrich.
            if (href.isEmpty() || href.endsWith("/")) continue;
            long at = 0;
            try {
                at = ZonedDateTime.parse(tag(m.group(), "getlastmodified"), DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli();
            } catch (RuntimeException e) {
                // Dann ohne Zeit.
            }
            l.add(new Entry(URLDecoder.decode(href.substring(href.lastIndexOf('/') + 1).replace("+", "%2B"), "UTF-8"), at, size.matches("[0-9]{1,15}") ? Long.parseLong(size) : 0));
        }
        return l;
    }

    byte[] get(String folder, String name) throws IOException {
        Http.Reply r = send("GET", dav(folder, name), null, Post.MOST);
        if (r.status != 200) throw new Http.Failed(r.status);
        return r.body;
    }

    void put(String folder, String name, byte[] b) throws IOException {
        Http.Reply r = send("PUT", dav(folder, name), b, LIST);
        if (r.status != 201 && r.status != 204) throw new Http.Failed(r.status);
    }

    void delete(String folder, String name) throws IOException {
        Http.Reply r = send("DELETE", dav(folder, name), new byte[0], LIST);
        if (r.status != 204 && r.status != 404) throw new Http.Failed(r.status);
    }

    private Http.Reply send(String method, String address, byte[] body, int most) throws IOException {
        List<String> h = new ArrayList<>(java.util.Arrays.asList("X-Requested-With: XMLHttpRequest", "OCS-APIRequest: true"));
        if (!auth.isEmpty()) h.add("Authorization: " + auth);
        if (method.equals("PROPFIND")) h.add("Depth: 1");
        if (method.equals("PUT")) h.add("Content-Type: application/octet-stream");
        if (method.equals("POST")) h.add("Content-Type: application/x-www-form-urlencoded");
        return Http.send(method, address, h, body, most);
    }
}
