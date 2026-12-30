package app.zwergentakt;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * Post über einen Matrix-Server, wie ihn manche Schulen für ihren Messenger haben. Matrix ist ein offener Standard, die App spricht ihn selbst und braucht kein fremdes Paket.
 * Beide Seiten nutzen ihr eigenes Konto. Der Server sieht, wer wem wann etwas schickt, nie den Inhalt, siehe Pact.
 */
final class Matrix {
    static final String POST = "app.zwergentakt.post";
    /** Ein Ereignis darf 65 kB groß sein, darüber geht es als Datei. */
    private static final int SMALL = 40_000, ANSWER = 8_000_000;

    final String url, user, token;

    Matrix(String url, String user, String token) {
        this.url = url;
        this.user = user;
        this.token = token;
    }

    static boolean valid(String user) {
        return user.length() <= 255 && user.matches("@[A-Za-z0-9._=/+-]+:[A-Za-z0-9.-]+(:[0-9]{1,5})?");
    }

    private static boolean server(String url) {
        return url.length() < 200 && (url.matches("https://[A-Za-z0-9.-]+(:[0-9]{1,5})?(/[A-Za-z0-9._~-]+)*") || Http.local && url.matches("http://localhost:[0-9]+"));
    }

    /** Anmelden. Das Passwort merkt sich danach niemand, nur eine Kennung für dieses Gerät. */
    static Matrix login(String user, String password) throws IOException {
        if (!valid(user)) throw new IOException("Konto");
        String url = find(user.substring(user.indexOf(':') + 1));
        JSONObject o = call("POST", url + "/_matrix/client/v3/login", "", json("type", "m.login.password", "identifier", json("type", "m.id.user", "user", user), "password", password, "initial_device_display_name", "Zwergentakt"));
        String token = o.optString("access_token"), name = o.optString("user_id");
        if (token.isEmpty() || !valid(name)) throw new IOException("Antwort");
        return new Matrix(url, name, token);
    }

    /** Der Server sagt selbst, wo seine Schnittstelle liegt. */
    private static String find(String domain) throws IOException {
        if (Http.local) return "http://" + domain;
        String url = "https://" + domain;
        try {
            Http.Reply r = Http.send("GET", url + "/.well-known/matrix/client", Collections.emptyList(), null, 100_000);
            if (r.status == 200) {
                JSONObject o = new JSONObject(new String(r.body, StandardCharsets.UTF_8)).optJSONObject("m.homeserver");
                String s = o == null ? "" : o.optString("base_url").replaceFirst("/+$", "");
                if (server(s)) return s;
            }
        } catch (JSONException e) {
            // Dann liegt sie direkt dort.
        }
        return url;
    }

    void logout() throws IOException {
        call("POST", "/_matrix/client/v3/logout", new JSONObject());
    }

    /** Ein eigener Raum für die Post mit einer Organisation. */
    String room(String other) throws IOException {
        JSONObject o = json("preset", "private_chat", "is_direct", true, "name", "Zwergentakt", "invite", new JSONArray().put(other), "creation_content", json("type", POST),
                // Gelesenes löschen darf jede Seite, einladen nur die Familie.
                "power_level_content_override", json("redact", 0, "invite", 100));
        return call("POST", "/_matrix/client/v3/createRoom", o).optString("room_id");
    }

    void join(String room) throws IOException {
        call("POST", "/_matrix/client/v3/rooms/" + Http.path(room) + "/join", new JSONObject());
    }

    void leave(String room) throws IOException {
        call("POST", "/_matrix/client/v3/rooms/" + Http.path(room) + "/leave", new JSONObject());
    }

    void send(String room, byte[] b) throws IOException {
        JSONObject o;
        if (b.length <= SMALL) o = json("v", 1, "d", Place.text(b));
        else {
            Http.Reply r = Http.send("POST", url + "/_matrix/media/v3/upload", head("application/octet-stream"), b, ANSWER);
            o = json("v", 1, "mxc", read(r).optString("content_uri"));
        }
        call("PUT", "/_matrix/client/v3/rooms/" + Http.path(room) + "/send/" + POST + "/" + Pact.id(Vault.random(16)), o);
    }

    /** Gelesenes verschwindet vom Server. */
    void erase(Letter l) throws IOException {
        call("PUT", "/_matrix/client/v3/rooms/" + Http.path(l.room) + "/redact/" + Http.path(l.event) + "/" + Pact.id(Vault.random(16)), new JSONObject());
    }

    static final class Letter {
        final String room, event;
        private final JSONObject content;

        Letter(String room, String event, JSONObject content) {
            this.room = room;
            this.event = event;
            this.content = content;
        }
    }

    static final class News {
        /** Beim nächsten Mal ab hier. */
        String next = "";
        /** Räume für Post, in die jemand dieses Konto eingeladen hat. */
        final List<String> invited = new ArrayList<>();
        final List<Letter> letters = new ArrayList<>();
    }

    /** wait = so lange auf Neues warten, in Millisekunden. Andere Räume und Nachrichten des Kontos liefert der Server durch den Filter nicht mit. */
    News sync(String since, int wait) throws IOException {
        JSONObject none = json("types", new JSONArray(), "limit", 0);
        String filter = json("presence", none, "account_data", none, "room", json("state", none, "ephemeral", none, "account_data", none, "timeline", json("types", new JSONArray().put(POST), "limit", 100))).toString();
        JSONObject o = call("GET", "/_matrix/client/v3/sync?timeout=" + Math.min(wait, 15_000) + "&filter=" + Http.path(filter) + (since.isEmpty() ? "" : "&since=" + Http.path(since)), null), rooms = o.optJSONObject("rooms");
        News n = new News();
        n.next = o.optString("next_batch");
        JSONObject invite = rooms == null ? null : rooms.optJSONObject("invite"), join = rooms == null ? null : rooms.optJSONObject("join");
        if (invite != null) for (Iterator<String> i = invite.keys(); i.hasNext(); ) {
            String room = i.next();
            for (JSONObject e : events(invite.optJSONObject(room), "invite_state")) if (e.optString("type").equals("m.room.create") && e.optJSONObject("content") != null && e.optJSONObject("content").optString("type").equals(POST)) n.invited.add(room);
        }
        if (join != null) for (Iterator<String> i = join.keys(); i.hasNext(); ) {
            String room = i.next();
            for (JSONObject e : events(join.optJSONObject(room), "timeline")) {
                JSONObject c = e.optJSONObject("content");
                if (e.optString("type").equals(POST) && !e.optString("sender").equals(user) && c != null && (c.has("d") || c.has("mxc"))) n.letters.add(new Letter(room, e.optString("event_id"), c));
            }
        }
        return n;
    }

    private static List<JSONObject> events(JSONObject room, String part) {
        List<JSONObject> l = new ArrayList<>();
        JSONObject p = room == null ? null : room.optJSONObject(part);
        JSONArray a = p == null ? null : p.optJSONArray("events");
        for (int i = 0; a != null && i < a.length(); i++) if (a.optJSONObject(i) != null) l.add(a.optJSONObject(i));
        return l;
    }

    byte[] open(Letter l) throws IOException {
        if (l.content.has("d")) return Place.bytes(l.content.optString("d"));
        String s = l.content.optString("mxc");
        if (!s.matches("mxc://[A-Za-z0-9.:-]+/[A-Za-z0-9_-]+")) return new byte[0];
        Http.Reply r = Http.send("GET", url + "/_matrix/client/v1/media/download/" + s.substring(6), head(""), null, Post.MOST);
        if (r.status != 200) throw new Http.Failed(r.status);
        return r.body;
    }

    // ---------------------------------------------------------------- Anfragen

    private static JSONObject json(Object... pairs) {
        JSONObject o = new JSONObject();
        for (int i = 0; i < pairs.length; i += 2) Place.put(o, (String) pairs[i], pairs[i + 1]);
        return o;
    }

    private List<String> head(String type) {
        List<String> l = new ArrayList<>();
        if (!token.isEmpty()) l.add("Authorization: Bearer " + token);
        if (!type.isEmpty()) l.add("Content-Type: " + type);
        return l;
    }

    private JSONObject call(String method, String path, JSONObject body) throws IOException {
        return call(method, url + path, token, body);
    }

    private static JSONObject call(String method, String address, String token, JSONObject body) throws IOException {
        List<String> h = new Matrix("", "", token).head(body == null ? "" : "application/json");
        return read(Http.send(method, address, h, body == null ? null : body.toString().getBytes(StandardCharsets.UTF_8), ANSWER));
    }

    private static JSONObject read(Http.Reply r) throws IOException {
        if (r.status != 200) throw new Http.Failed(r.status);
        try {
            return new JSONObject(new String(r.body, StandardCharsets.UTF_8));
        } catch (JSONException e) {
            throw new IOException("Antwort");
        }
    }
}
