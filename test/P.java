package app.zwergentakt;

/** Links zu Spotify und Amazon Music. */
public class P {
    static int f;

    static void is(String text, String want) {
        String got = MusicLink.parse(text);
        boolean ok = java.util.Objects.equals(got, want) && (got == null || got.equals(MusicLink.parse(got)));
        System.out.println((ok ? "ok   " : "FAIL ") + text + " -> " + got);
        if (!ok) f++;
    }

    public static void main(String[] a) throws Exception {
        String id = "37i9dQZF1DWZd79rJ6a7lp";
        is("https://open.spotify.com/playlist/" + id + "?si=abc123", "https://open.spotify.com/playlist/" + id);
        is("Hör mal: https://open.spotify.com/intl-de/track/" + id + "?si=x&pt=0a1b", "https://open.spotify.com/track/" + id + "?pt=0a1b");
        is("spotify:album:" + id, "https://open.spotify.com/album/" + id);
        is("https://spotify.link/AbC123xyz", "https://spotify.link/AbC123xyz");
        is("https://music.amazon.de/albums/B0ABCDEF12?marketplaceId=A1PA6795UKMFR9&musicTerritory=DE&ref=dm_sh_xyz&trackAsin=B0ABCDEF34", "https://music.amazon.de/albums/B0ABCDEF12?marketplaceId=A1PA6795UKMFR9&musicTerritory=DE&trackAsin=B0ABCDEF34");
        is("Schau: https://music.amazon.co.uk/user-playlists/9f8e7d6c5b4a engb", "https://music.amazon.co.uk/user-playlists/9f8e7d6c5b4a");
        is("https://music.amazon.de/playlists/B07ABC1234/", "https://music.amazon.de/playlists/B07ABC1234");
        is("https://open.spotify.com/user/jemand", null);
        is("https://music.amazon.evil.com/albums/B0ABCDEF12", null);
        is("https://example.com/?u=music.amazon.de/albums/B0", null);
        is("https://youtu.be/dQw4w9WgXcQ", null);
        is(null, null);

        Store s = Family.n();
        s.hasBirthDay = true;
        Store.Video v = new Store.Video();
        v.title = "Schlaflieder";
        v.video = "";
        v.list = "";
        v.link = "https://open.spotify.com/playlist/" + id;
        s.videos.add(v);
        s.save();
        Store t = Family.n();
        t.restore(s.backup());
        boolean ok = t.videos.size() == 1 && t.videos.get(0).link.equals(v.link) && t.videos.get(0).key().equals(v.link);
        boolean refused = false;
        try {
            Family.n().restore(s.backup().replace("open.spotify.com", "example.com"));
        } catch (org.json.JSONException e) {
            refused = true;
        }
        System.out.println((ok && refused ? "ok   " : "FAIL ") + "Sicherung behält Links und lehnt fremde ab");
        if (!ok || !refused) f++;
        System.out.println("Fehler: " + f);
    }
}
