package app.lichtblick.schlummerzeit;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Anmeldung per Gerätecode und Lesen der eigenen Playlists. Nutzt nur die offizielle YouTube Data API
 * mit Leserecht. Blockiert, also nie im Hauptthread aufrufen. Ohne Android-Klassen, damit testbar.
 */
final class YouTubeApi {
    static final class Failure extends IOException {
        final String code;

        Failure(String code, String message) {
            super(message);
            this.code = code;
        }
    }

    static final class Code {
        String device, user, url;
        int interval;
        long expires;
    }

    static final class Playlist {
        String id, title;
        int count;
    }

    String auth = "https://oauth2.googleapis.com", api = "https://youtube.googleapis.com/youtube/v3";
    private final String id, secret;
    private String refresh, access;
    private long accessUntil;

    YouTubeApi(String id, String secret, String refresh) {
        this.id = id;
        this.secret = secret;
        this.refresh = refresh;
    }

    Code requestCode() throws IOException {
        JSONObject o = post(auth + "/device/code", "client_id", id, "scope", "https://www.googleapis.com/auth/youtube.readonly");
        Code c = new Code();
        c.device = o.optString("device_code");
        c.user = o.optString("user_code");
        c.url = o.optString("verification_url", "https://www.google.com/device");
        c.interval = Math.max(5, o.optInt("interval", 5));
        c.expires = System.currentTimeMillis() + o.optInt("expires_in", 1800) * 1000L;
        return c;
    }

    /** Refresh-Token, oder null solange noch nicht bestätigt wurde. */
    String poll(Code c) throws IOException {
        try {
            JSONObject o = post(auth + "/token", "client_id", id, "client_secret", secret, "device_code", c.device,
                    "grant_type", "urn:ietf:params:oauth:grant-type:device_code");
            keep(o);
            refresh = o.optString("refresh_token");
            return refresh;
        } catch (Failure f) {
            if (f.code.equals("authorization_pending")) return null;
            if (f.code.equals("slow_down")) {
                c.interval += 5;
                return null;
            }
            throw f;
        }
    }

    private void keep(JSONObject o) {
        access = o.optString("access_token");
        accessUntil = System.currentTimeMillis() + (o.optInt("expires_in", 3600) - 60) * 1000L;
    }

    List<Playlist> playlists() throws IOException {
        List<Playlist> out = new ArrayList<>();
        Playlist liked = new Playlist();
        liked.id = "LL";
        liked.title = "Videos, die ich mag";
        liked.count = -1;
        out.add(liked);
        String page = "";
        do {
            JSONObject o = get("/playlists?part=snippet,contentDetails&mine=true&maxResults=50" + page);
            JSONArray items = o.optJSONArray("items");
            for (int i = 0; items != null && i < items.length(); i++) {
                JSONObject x = items.optJSONObject(i);
                Playlist p = new Playlist();
                p.id = x.optString("id");
                p.title = x.optJSONObject("snippet").optString("title");
                p.count = x.optJSONObject("contentDetails").optInt("itemCount");
                out.add(p);
            }
            page = next(o);
        } while (!page.isEmpty() && out.size() < 200);
        return out;
    }

    /** Video-IDs einer Playlist, höchstens 200. */
    List<String> videos(String playlist) throws IOException {
        List<String> out = new ArrayList<>();
        String page = "";
        do {
            JSONObject o = get("/playlistItems?part=contentDetails&maxResults=50&playlistId="
                    + URLEncoder.encode(playlist, "UTF-8") + page);
            JSONArray items = o.optJSONArray("items");
            for (int i = 0; items != null && i < items.length(); i++) {
                String v = items.optJSONObject(i).optJSONObject("contentDetails").optString("videoId");
                if (YouTube.isVideo(v)) out.add(v);
            }
            page = next(o);
        } while (!page.isEmpty() && out.size() < 200);
        return out;
    }

    void revoke() throws IOException {
        post(auth + "/revoke", "token", refresh);
    }

    private static String next(JSONObject o) throws IOException {
        String t = o.optString("nextPageToken");
        return t.isEmpty() ? "" : "&pageToken=" + URLEncoder.encode(t, "UTF-8");
    }

    private JSONObject get(String path) throws IOException {
        if (access == null || System.currentTimeMillis() > accessUntil) {
            keep(post(auth + "/token", "client_id", id, "client_secret", secret, "refresh_token", refresh,
                    "grant_type", "refresh_token"));
        }
        HttpURLConnection c = (HttpURLConnection) new URL(api + path).openConnection();
        c.setRequestProperty("Authorization", "Bearer " + access);
        return read(c);
    }

    private static JSONObject post(String url, String... form) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < form.length; i += 2) {
            if (i > 0) b.append('&');
            b.append(form[i]).append('=').append(URLEncoder.encode(form[i + 1], "UTF-8"));
        }
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setDoOutput(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        try (OutputStream out = c.getOutputStream()) {
            out.write(b.toString().getBytes("UTF-8"));
        }
        return read(c);
    }

    private static JSONObject read(HttpURLConnection c) throws IOException {
        c.setConnectTimeout(15000);
        c.setReadTimeout(15000);
        try {
            int status = c.getResponseCode();
            InputStream in = status < 400 ? c.getInputStream() : c.getErrorStream();
            String text = "";
            if (in != null) {
                Scanner s = new Scanner(in, "UTF-8").useDelimiter("\\A");
                text = s.hasNext() ? s.next() : "";
                s.close();
            }
            JSONObject o;
            try {
                o = new JSONObject(text.trim().isEmpty() ? "{}" : text);
            } catch (JSONException e) {
                throw new Failure("http_" + status, "Unerwartete Antwort (" + status + ")");
            }
            if (status < 400) return o;
            // Anmeldefehler: {"error":"code"}, API-Fehler: {"error":{"message":…,"errors":[{"reason":…}]}}
            JSONObject e = o.optJSONObject("error");
            if (e == null) throw new Failure(o.optString("error", "http_" + status), o.optString("error_description", o.optString("error")));
            JSONArray r = e.optJSONArray("errors");
            throw new Failure(r != null && r.length() > 0 ? r.optJSONObject(0).optString("reason") : "http_" + status, e.optString("message"));
        } finally {
            c.disconnect();
        }
    }
}
