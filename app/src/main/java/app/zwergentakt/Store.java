package app.zwergentakt;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Alles, was die App sich zu einem Kind merkt. Musik, Sticker und Lautstärke gelten für das ganze Handy. */
final class Store {
    static final class Video {
        String title, video, list;
        /** Videos einer Playlist aus dem eigenen Konto, mit Komma getrennt; sonst leer. */
        String ids = "";
        /** Adresse einer Musikdatei auf dem Handy; sonst leer. */
        String file = "";
        /** Link zu Spotify oder Amazon Music; sonst leer. */
        String link = "";

        /** Kennung, die über Neustarts gleich bleibt, etwa für NFC-Sticker. */
        String key() {
            return !link.isEmpty() ? link : file.isEmpty() ? video + "/" + list : file;
        }
    }

    final List<SleepMath.Sleep> sleeps = new ArrayList<>();
    final List<Video> videos = new ArrayList<>();
    final List<Event> events = new ArrayList<>();
    /** NFC-Sticker: Kennung auf dem Sticker und was er auslöst. */
    final java.util.Map<String, String> tags = new java.util.TreeMap<>();
    /** Erledigte U-Untersuchungen. */
    final java.util.Set<String> checkups = new java.util.TreeSet<>();
    /** Termine, auch abgesagte. */
    final List<Appointment> appointments = new ArrayList<>();
    /** Muttermilch, Packungen und Einkaufsliste. */
    final List<Stock> stock = new ArrayList<>();
    /** Alles für den Familienalltag, siehe Thing. */
    final List<Thing> things = new ArrayList<>();
    /** Was andere Eltern eingetragen haben und hier noch niemand gesehen hat. */
    final java.util.Set<String> unseen = new java.util.TreeSet<>();
    final SleepMath.Settings settings = new SleepMath.Settings();
    /** Gelöschte Einträge mit Zeitpunkt, damit sie beim Abgleich nicht zurückkommen. */
    private final java.util.Map<String, Long> gone = new java.util.TreeMap<>();
    /** Wann eine U-Untersuchung zuletzt an- oder abgehakt wurde. */
    private final java.util.Map<String, Long> checkupMods = new java.util.TreeMap<>();
    private long profileMod;
    /** Zuletzt gespeicherter Stand. Der Vergleich damit zeigt beim Speichern, was sich geändert hat. */
    private final java.util.Map<String, String> saved = new java.util.HashMap<>();
    private final java.util.Map<String, Long> savedMods = new java.util.HashMap<>();
    private java.util.Set<String> savedCheckups = new java.util.TreeSet<>();
    private String savedProfile = "", savedShift = "";
    /** Rolle dieses Handys im gemeinsamen Profil dieses Kindes, siehe Role. */
    int role;
    /** Rechte dazu, nur bei Role.OWN. */
    Rights rights;
    /** Eine Änderung wurde zurückgenommen, weil sie nur Eltern zusteht. Die Oberfläche sagt es einmal. */
    static boolean denied;
    /** Name der Person an diesem Handy, für das gemeinsame Profil. */
    String me;
    String name;
    boolean hasBirthDay;
    /** Für die Wachstumskurven: Growth.GIRL, Growth.BOY oder 0 = nicht angegeben. */
    int sex;
    /** Verschobene Bettzeit rund um Zeitumstellung oder Reise. */
    final Shift shift = new Shift();
    /** Für die Babysitter-Ansicht: Telefon der Eltern, Praxis, Giftnotruf und Hinweise. */
    final String[] sitter = {"", "", "", ""};
    /** Nummer des Kindes auf diesem Handy, siehe Children. */
    final int id;
    /** Erinnerung so viele Minuten vor dem Schlaffenster, 0 = aus. */
    int remind;
    /** Hinweis, wenn ein Schläfchen die Bettzeit gefährdet: 0 = aus, 1 = Benachrichtigung, 2 = Wecker. */
    int wakeHint;
    /** Rückblick am Sonntag als Benachrichtigung. */
    boolean weekly;
    /** Das letzte Geräusch kurz vor dem erwarteten Aufwachen leise wieder starten. */
    boolean soundAgain;
    /** Favoriten in den Reitern Orga und Mehr, in der Reihenfolge des Antippens. */
    final List<String> favorites = new ArrayList<>();
    /** Was auf der Seite Heute steht. */
    final List<String> home = new ArrayList<>();
    /** Felder des Nachtmodus in ihrer Reihenfolge, Schlüssel aus NightForm. */
    final List<String> night = new ArrayList<>();
    /** Mahlzeiten und Windeln nur antippen, ohne Menge und Art. */
    boolean simple;
    /** Die Menüs folgen der Empfehlung zum Alter, siehe Menus. Sonst gelten home und diary. */
    boolean autoMenu;
    /** Knöpfe oben im Tagebuch, Namen aus Menus.DIARY. */
    final List<String> diary = new ArrayList<>();
    /** Selbst eingeschaltet, obwohl es nicht zum Alter passt, und im Reiter Orga selbst ausgeblendet. */
    final List<String> shown = new ArrayList<>(), hidden = new ArrayList<>();
    /** Zeigt auch, was nicht zum Alter passt. */
    boolean allAges;
    /** Was festgehalten wird, Schlüssel aus Track. Leer heißt alles. */
    final List<String> track = new ArrayList<>();
    /** Welche Bereiche die Familie sonst nutzt, Schlüssel aus Need. Leer heißt alle. */
    final List<String> need = new ArrayList<>();
    /** Schlaf bei diesem Kind, siehe Track.sleeps. Gilt nur auf diesem Handy. */
    int sleepMode = Track.BY_AGE;
    /** Wer nachts dran ist. */
    final Duty duty = new Duty();
    /** Laufenden Schlaf auf dem Sperrbildschirm zeigen. */
    boolean sleepNote;
    /** Stand mit Tasten als Mitteilung, die auch auf der Smartwatch erscheint. Gilt für dieses Handy. */
    boolean watch;
    /** Leicht- und Tiefschlaf schätzen. */
    boolean phases;
    /** Kurze Mitteilung, wenn der erste Tiefschlaf geschätzt beginnt. Gilt nur auf diesem Handy. */
    boolean deepNote;
    /** Ab und zu eine kurze Frage zum Schlaf. Gilt nur auf diesem Handy. */
    boolean asks;
    /** Ob abgehakte To-dos auf diesem Handy im Tagebuch stehen, siehe Done. */
    boolean doneLog;
    /** Bis dahin keine Frage, weil jemand sie weggetippt hat. */
    long asksOff, moodOff;
    /** Fragt nach der Stimmung, wenn der Schlaf in 24 Stunden nicht zur Empfehlung passt. Gilt nur auf diesem Handy. */
    boolean moodAsks;
    int timerMinutes;
    int volume;
    boolean loop;
    /** YouTube-Lieder gleich in der YouTube-App öffnen, die mit Premium auch im Hintergrund spielt. */
    boolean youTubeApp;
    /** Dann in YouTube Music statt YouTube. */
    boolean tubeMusic;
    /** Zuletzt gespieltes Geräusch. */
    int lastSound;
    /** Zählt Speichervorgänge im ganzen Prozess, damit die Oberfläche Änderungen des Widgets bemerkt. */
    static int revision;
    int seen = revision;

    /** Stand der gemeinsamen Datei. Ältere Apps lassen sie dann in Ruhe, statt neue Angaben zu verlieren. */
    private static final int SHARED = 5;

    /** Laufende Stilluhr: Beginn, Beginn der aktuellen Seite, 0 = pausiert, bisher links und rechts in ms, Seite. */
    long nurseStart, nurseSince, nurseLeft, nurseRight;
    boolean nurseIsRight;

    /** Angaben zum Kind und Angaben zum Handy. Beim ersten Kind liegen beide in derselben Datei. */
    private static final String HOME = "Flasche\nStillen\nWindel nass\nWindel voll\nMehr eintragen\nHinweise\nAblauf";
    private final SharedPreferences prefs, device;
    private final Context context;
    /** Rechte im Team einer Organisation, siehe Place, -1 = keine Organisation. */
    private int team = -1;

    /** Leere Ablage nur zum Prüfen beim Abgleich, wird nie gespeichert. */
    private Store() {
        prefs = null;
        device = null;
        context = null;
        id = 0;
        name = "";
        me = "";
    }

    /** Das gerade gewählte Kind. */
    Store(Context c) {
        this(c, Children.active(c));
    }

    Store(Context c, int id) {
        this.id = id;
        device = c.getSharedPreferences(Children.file("zwergentakt", 0), Context.MODE_PRIVATE);
        prefs = c.getSharedPreferences(Children.file("zwergentakt", id), Context.MODE_PRIVATE);
        context = c;
        role = Sync.role(c, id);
        if (role == Role.OWN) rights = Rights.read(Sync.rights(c, id));
        name = prefs.getString("name", "");
        hasBirthDay = prefs.contains("birthDay");
        settings.birthDay = prefs.getLong("birthDay", 0);
        settings.dueDay = prefs.getLong("dueDay", SleepMath.NO_DAY);
        settings.bed = prefs.getInt("bed", settings.bed);
        // Vor 1.10 gab es die Schlafenszeit nur als feste Angabe, sie gilt als Wunsch weiter.
        settings.night = prefs.getInt("night", 0);
        settings.wish = prefs.getBoolean("wish", prefs.contains("bed"));
        settings.morning = prefs.getInt("morning", settings.morning);
        remind = prefs.getInt("remind", 15);
        sleepMode = prefs.getInt("sleepMode", Track.BY_AGE);
        wakeHint = prefs.getInt("wakeHint", 1);
        weekly = prefs.getBoolean("weekly", true);
        soundAgain = device.getBoolean("soundAgain", false);
        for (String f : device.getString("favorites", "").split("\n")) if (!f.isEmpty()) favorites.add(f.equals("Kurze Einführung") ? "Guide" : f.equals("Tägliche Häkchen") ? "To-do-Liste"
                : f.equals("Wohin bei Beschwerden?") ? "Infos zu Krankheit und Unfall" : f);
        for (String f : device.getString("home", device.contains("volume") ? HOME : HOME + "\nWindel\nEssen").split("\n")) if (!f.isEmpty()) home.add(f);
        for (String f : device.getString("nightFields", "sleep\nmilk\nwet").split("\n")) if (!f.isEmpty()) night.add(f);
        // Neu ist „Nur ein Tipp“ der Standard. Wer die App schon nutzt, behält seine Einstellung.
        boolean fresh = !device.contains("volume");
        simple = device.getBoolean("simple", fresh);
        autoMenu = device.getBoolean("autoMenu", fresh);
        if (!device.contains("autoMenu")) Menus.sort(home);
        for (String f : device.getString("diary", String.join("\n", Menus.diary(Menus.BABY))).split("\n")) if (!f.isEmpty()) diary.add(f);
        for (String f : device.getString("shown", "").split("\n")) if (!f.isEmpty()) shown.add(f);
        for (String f : device.getString("hidden", "").split("\n")) if (!f.isEmpty()) hidden.add(f);
        allAges = device.getBoolean("allAges", false);
        for (String f : device.getString("track", "").split("\n")) if (!f.isEmpty()) track.add(f);
        for (String f : device.getString("need", "").split("\n")) if (!f.isEmpty()) need.add(f);
        if (!device.getBoolean("trackKita", false)) Track.moved(track, need, hidden);
        sleepNote = device.getBoolean("sleepNote", false);
        watch = device.getBoolean("watch", false);
        phases = device.getBoolean("phases", true);
        deepNote = device.getBoolean("deepNote", false);
        asks = device.getBoolean("asks", true);
        doneLog = device.getBoolean("doneLog", true);
        asksOff = device.getLong("asksOff", 0);
        moodAsks = device.getBoolean("moodAsks", true);
        moodOff = device.getLong("moodOff", 0);
        unseen.addAll(prefs.getStringSet("unseen", java.util.Collections.emptySet()));
        timerMinutes = device.getInt("timer", 30);
        volume = device.getInt("volume", 40);
        loop = device.getBoolean("loop", true);
        youTubeApp = device.getBoolean("youTubeApp", false);
        tubeMusic = device.getBoolean("tubeMusic", false);
        lastSound = device.getInt("lastSound", 1);
        me = device.getString("me", "");
        nurseStart = prefs.getLong("nurseStart", 0);
        nurseSince = prefs.getLong("nurseSince", 0);
        nurseLeft = prefs.getLong("nurseLeft", 0);
        nurseRight = prefs.getLong("nurseRight", 0);
        nurseIsRight = prefs.getBoolean("nurseIsRight", false);
        profileMod = prefs.getLong("profileMod", 0);
        sex = prefs.getInt("sex", 0);
        try {
            read(new JSONArray(prefs.getString("sleeps", "[]")), new JSONArray(device.getString("videos", "[]")));
            readMore(new JSONObject(prefs.getString("more", "{}")));
            if (!shift.read(prefs.getString("shift", ""))) throw new JSONException("Plan");
            shift.readBack(prefs.getLong("shiftBack", SleepMath.NO_DAY));
            duty.read(prefs.getString("duty", ""));
            readSitter(new JSONArray(prefs.getString("sitter", "[]")));
            // Bis Version 1.5 standen die Sticker bei den Einträgen des Kindes.
            String t = device.getString("tags", null);
            if (t != null) readTags(new JSONObject(t));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        if (Homes.is(id)) {
            Thing mine = Person.mine(things, Sync.self(c));
            if (mine != null && !mine.title.isEmpty()) me = mine.title;
        }
        remember();
    }

    private void read(JSONArray a, JSONArray b) throws JSONException {
        List<SleepMath.Sleep> newSleeps = new ArrayList<>();
        List<Video> newVideos = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONArray s = a.getJSONArray(i);
            SleepMath.Sleep x = new SleepMath.Sleep(s.getLong(0), s.getLong(1));
            // Fehlt in Daten vor Version 1.3.
            x.mood = s.optInt(2, 0);
            if (!Mood.valid(x.mood)) throw new JSONException("Stimmung");
            x.id = s.optString(3, "");
            x.mod = s.optLong(4, 0);
            x.by = s.optString(5, "");
            x.sound = s.optString(6, "");
            newSleeps.add(x);
        }
        for (int i = 0; i < b.length(); i++) {
            JSONObject o = b.getJSONObject(i);
            Video v = new Video();
            v.title = o.getString("title");
            v.video = o.optString("video", "");
            v.list = o.optString("list", "");
            v.ids = o.optString("ids", "");
            // Die Werte landen im Player, also auch aus einer Sicherung nur Gültiges annehmen.
            if (!(v.video + v.list + v.ids).matches("[A-Za-z0-9_,-]*")) throw new JSONException("Video");
            v.file = o.optString("file", "");
            if (!v.file.isEmpty() && !v.file.startsWith("content://")) throw new JSONException("Datei");
            v.link = o.optString("link", "");
            if (!v.link.isEmpty() && !v.link.equals(MusicLink.parse(v.link))) throw new JSONException("Link");
            newVideos.add(v);
        }
        name(newSleeps, "s");
        sleeps.clear();
        sleeps.addAll(newSleeps);
        videos.clear();
        videos.addAll(newVideos);
    }

    /** Einträge, Sticker und U-Untersuchungen. Fehlt in Daten vor Version 1.2 und ist dann leer. */
    private void readMore(JSONObject o) throws JSONException {
        List<Event> list = new ArrayList<>();
        JSONArray a = o.optJSONArray("events");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i);
            Event e = new Event();
            e.type = x.getInt("type");
            if (!Event.valid(e.type)) throw new JSONException("Art");
            e.at = x.getLong("at");
            e.end = x.optLong("end", 0);
            e.value = x.optDouble("value", 0);
            e.text = x.optString("text", "");
            e.note = x.optString("note", "");
            e.again = Math.max(0, Math.min(72, x.optInt("again", 0)));
            e.loud = x.optBoolean("loud", false);
            mark(e, x);
            list.add(e);
        }
        List<Appointment> dates = new ArrayList<>();
        JSONArray p = o.optJSONArray("appointments");
        for (int i = 0; p != null && i < p.length(); i++) {
            JSONObject x = p.getJSONObject(i);
            Appointment t = new Appointment();
            t.title = x.getString("title");
            t.at = x.getLong("at");
            t.note = x.optString("note", "");
            t.cancelled = x.optInt("cancelled", 0);
            if (!Appointment.valid(t.cancelled)) throw new JSONException("Absage");
            t.remind = Math.max(-1, Math.min(10080, x.optInt("remind", -1)));
            t.leads = Alarm.clean(x.optString("leads", ""));
            t.loud = x.optBoolean("loud", false);
            t.repeat = x.optInt("repeat", 0);
            if (t.repeat < 0 || t.repeat >= Alarm.REPEATS.length) throw new JSONException("Wiederholung");
            t.stored(x.optString("who", ""));
            mark(t, x);
            dates.add(t);
        }
        List<Stock> goods = new ArrayList<>();
        JSONArray g = o.optJSONArray("stock");
        for (int i = 0; g != null && i < g.length(); i++) {
            JSONObject x = g.getJSONObject(i);
            Stock k = new Stock();
            k.kind = x.getInt("kind");
            k.place = x.optInt("place", 0);
            if (!Stock.valid(k.kind, k.place)) throw new JSONException("Vorrat");
            k.title = x.optString("title", "");
            k.amount = x.optDouble("amount", 0);
            k.at = x.getLong("at");
            k.moved = x.optLong("moved", k.at);
            k.code = x.optString("code", "");
            k.used = x.optLong("used", 0);
            k.wasted = x.optBoolean("wasted", false);
            k.level = x.optBoolean("level", false);
            k.per = x.optDouble("per", 0);
            k.unit = x.optString("unit", "");
            k.of = x.optInt("of", 0);
            mark(k, x);
            goods.add(k);
        }
        List<Thing> newThings = Thing.read(o.optJSONArray("things"));
        java.util.Map<String, Long> newGone = longs(o.optJSONObject("gone")), newMods = longs(o.optJSONObject("checkupMods"));
        name(list, "e");
        name(dates, "a");
        name(goods, "k");
        name(newThings, "t");
        things.clear();
        things.addAll(newThings);
        gone.clear();
        gone.putAll(newGone);
        checkupMods.clear();
        checkupMods.putAll(newMods);
        events.clear();
        events.addAll(list);
        appointments.clear();
        appointments.addAll(dates);
        stock.clear();
        stock.addAll(goods);
        JSONObject t = o.optJSONObject("tags");
        readTags(t == null ? new JSONObject() : t);
        checkups.clear();
        JSONArray c = o.optJSONArray("checkups");
        for (int i = 0; c != null && i < c.length(); i++) checkups.add(c.getString(i));
        findSick();
    }

    private void readTags(JSONObject t) throws JSONException {
        tags.clear();
        for (java.util.Iterator<String> i = t.keys(); i.hasNext(); ) {
            String k = i.next();
            tags.put(k, t.getString(k));
        }
    }

    private JSONObject tagsJson() throws JSONException {
        JSONObject t = new JSONObject();
        for (java.util.Map.Entry<String, String> e : tags.entrySet()) t.put(e.getKey(), e.getValue());
        return t;
    }

    private void readSitter(JSONArray a) {
        for (int i = 0; i < sitter.length; i++) sitter[i] = a.optString(i, "");
    }

    private JSONArray sitterJson() {
        JSONArray a = new JSONArray();
        for (String x : sitter) a.put(x);
        return a;
    }

    /** Angaben, die ab Version 1.6 zum Profil gehören. Fehlen sie, bleibt es bei den bisherigen. */
    private void readProfile(JSONObject o) throws JSONException {
        sex = o.optInt("sex", sex);
        settings.wish = o.optBoolean("wish", settings.wish);
        settings.night = Math.max(0, Math.min(900, o.optInt("night", settings.night)));
        if (sex < 0 || sex > 2) throw new JSONException("Geschlecht");
        long home = shift.back;
        if (!shift.read(o.optString("shift", shift.text()))) throw new JSONException("Plan");
        // Die Rückreise steht in einem eigenen Eintrag, siehe pull.
        shift.readBack(o.has("shift") ? SleepMath.NO_DAY : home);
        duty.read(o.optString("duty", duty.text()));
        if (o.has("sitter")) readSitter(o.getJSONArray("sitter"));
    }

    private JSONObject profileJson(JSONObject o) throws JSONException {
        return o.put("sex", sex).put("wish", settings.wish).put("night", settings.night).put("shift", shift.text()).put("duty", duty.text()).put("sitter", sitterJson());
    }

    private static void mark(Item i, JSONObject o) {
        i.id = o.optString("id", "");
        i.mod = o.optLong("mod", 0);
        i.by = o.optString("by", "");
        i.secret = o.optBoolean("secret", false);
    }

    /** Einträge aus älteren Versionen bekommen feste Kennungen, die auf jedem Handy gleich ausfallen. */
    private static void name(List<? extends Item> list, String kind) {
        java.util.Set<String> used = new java.util.HashSet<>();
        for (Item i : list) if (!i.id.isEmpty()) used.add(i.id);
        for (Item i : list) {
            if (!i.id.isEmpty()) continue;
            String base = kind + (i instanceof SleepMath.Sleep ? ((SleepMath.Sleep) i).start
                    : i instanceof Event ? ((Event) i).type + "-" + ((Event) i).at : i instanceof Stock ? ((Stock) i).at : i instanceof Thing ? ((Thing) i).kind + "-" + ((Thing) i).at : ((Appointment) i).at), id = base;
            for (int n = 2; !used.add(id); n++) id = base + "-" + n;
            i.id = id;
        }
    }

    private static java.util.Map<String, Long> longs(JSONObject o) throws JSONException {
        java.util.Map<String, Long> m = new java.util.TreeMap<>();
        if (o != null) for (java.util.Iterator<String> i = o.keys(); i.hasNext(); ) {
            String k = i.next();
            m.put(k, o.getLong(k));
        }
        return m;
    }

    private static JSONObject json(java.util.Map<String, Long> m) throws JSONException {
        JSONObject o = new JSONObject();
        for (java.util.Map.Entry<String, Long> e : m.entrySet()) o.put(e.getKey(), (long) e.getValue());
        return o;
    }

    private static JSONObject json(Event e) throws JSONException {
        return new JSONObject().put("type", e.type).put("at", e.at).put("end", e.end).put("value", e.value).put("text", e.text).put("note", e.note).put("again", e.again).put("loud", e.loud)
                .put("id", e.id).put("mod", e.mod).put("by", e.by);
    }

    private static JSONObject json(Appointment x) throws JSONException {
        return new JSONObject().put("title", x.title).put("at", x.at).put("note", x.note).put("cancelled", x.cancelled).put("who", x.stored())
                .put("remind", x.remind).put("leads", x.leads.isEmpty() ? null : x.leads).put("loud", x.loud).put("repeat", Appointment.old(x.repeat))
                .put("id", x.id).put("mod", x.mod).put("by", x.by).put("secret", x.secret ? true : null);
    }

    private static JSONArray json(List<Stock> list) throws JSONException {
        JSONArray a = new JSONArray();
        for (Stock x : list) {
            a.put(new JSONObject().put("kind", x.kind).put("title", x.title).put("amount", x.amount).put("at", x.at).put("place", x.place).put("moved", x.moved)
                    .put("code", x.code).put("used", x.used).put("wasted", x.wasted).put("level", x.level).put("per", x.per).put("unit", x.unit).put("of", x.of)
                    .put("id", x.id).put("mod", x.mod).put("by", x.by));
        }
        return a;
    }

    private JSONObject moreJson() throws JSONException {
        JSONArray a = new JSONArray(), c = new JSONArray(), p = new JSONArray();
        for (Appointment x : appointments) p.put(json(x));
        for (Event e : events) a.put(json(e));
        for (String s : checkups) c.put(s);
        return new JSONObject().put("events", a).put("tags", tagsJson()).put("checkups", c).put("appointments", p).put("stock", json(stock)).put("things", Thing.json(things))
                .put("gone", json(gone)).put("checkupMods", json(checkupMods));
    }

    private void findSick() {
        settings.sick.clear();
        for (Event e : events) if (e.type == Event.SICK) settings.sick.add(new long[] {e.at, e.end});
        Learn.apply(things, sleeps, settings, System.currentTimeMillis(), ZoneId.systemDefault());
    }

    /** Laufende Krankheit oder null. */
    Event sickNow() {
        if (Edition.medical) for (Event e : events) if (e.type == Event.SICK && e.end == 0) return e;
        return null;
    }

    /** Eine einzelne Messung zählt auch für die höchste Temperatur der laufenden Krankheit. */
    void measured(double value, long at) {
        Event e = sickNow();
        if (e != null && at >= e.at && value > e.value) e.value = value;
    }

    static final String APP = "Zwergentakt", FAMILY = "-Familie";

    /** Bis Version 1.20 hieß die App Schlummerzeit. Sicherungen und gemeinsame Dateien von damals gelten weiter. */
    private static boolean ours(JSONObject o, String kind) {
        String app = o.optString("app");
        return app.equals(APP + kind) || app.equals("Schlummerzeit" + kind);
    }

    /** Sicherung als Text, ohne Anmeldedaten. */
    String backup() {
        try {
            return profileJson(new JSONObject()).put("app", APP).put("version", 2).put("name", name)
                    .put("birthDay", settings.birthDay).put("dueDay", settings.dueDay).put("bed", settings.bed).put("morning", settings.morning)
                    .put("remind", remind).put("wakeHint", wakeHint).put("weekly", weekly).put("sleeps", sleepsJson()).put("videos", videosJson()).put("more", open(moreJson())).toString(1);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nur die privaten Termine, null = keine. */
    JSONObject secrets() throws JSONException {
        Store x = new Store();
        for (Appointment t : appointments) if (t.secret) x.appointments.add(t);
        for (Thing t : things) if (t.secret && t.kind.equals(Thing.DATE)) x.things.add(t);
        return x.appointments.isEmpty() && x.things.isEmpty() ? null : x.moreJson();
    }

    static Store secrets(JSONObject more) throws JSONException {
        Store x = new Store();
        x.readMore(more);
        // Was nicht privat ist, kommt von der Familie und nicht aus einer eigenen Sicherung.
        x.appointments.removeIf(t -> !t.secret);
        x.things.removeIf(t -> !t.secret || !t.kind.equals(Thing.DATE));
        return x;
    }

    /** Eine Sicherung darf nicht verraten, was die Rolle verbirgt: Wieder eingelesen gälte sie nicht mehr. */
    private JSONObject open(JSONObject more) throws JSONException {
        List<Thing> l = new ArrayList<>(things);
        l.removeIf(t -> hides(t.kind));
        return l.size() == things.size() ? more : more.put("things", Thing.json(l));
    }

    /** Ersetzt alles durch die Sicherung. Bei einem Fehler bleibt der bisherige Stand. */
    void restore(String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        if (!ours(o, "")) throw new JSONException("Fremde Datei");
        long birthDay = o.getLong("birthDay");
        long dueDay = o.optLong("dueDay", SleepMath.NO_DAY);
        if (SleepMath.checkDue(birthDay, dueDay) != null) throw new JSONException("Termin");
        int bed = o.getInt("bed"), morning = o.getInt("morning");
        if (bed < 960 || bed > 1439 || morning < 180 || morning > 720) throw new JSONException("Zeiten");
        JSONObject more = o.optJSONObject("more");
        String before = backup();
        try {
            read(o.getJSONArray("sleeps"), o.getJSONArray("videos"));
            readMore(more == null ? new JSONObject() : more);
            readProfile(o);
            pull();
        } catch (JSONException e) {
            JSONObject old = new JSONObject(before);
            read(old.getJSONArray("sleeps"), old.getJSONArray("videos"));
            readMore(old.getJSONObject("more"));
            readProfile(old);
            pull();
            throw e;
        }
        name = o.optString("name");
        settings.birthDay = birthDay;
        settings.dueDay = dueDay;
        settings.bed = bed;
        settings.morning = morning;
        remind = o.optInt("remind", 15);
        wakeHint = o.optInt("wakeHint", wakeHint);
        weekly = o.optBoolean("weekly", weekly);
        hasBirthDay = true;
        // Eine leere Ablage prüft nur.
        if (prefs != null) save();
    }

    /** Wirft einen Fehler, wenn sich die Sicherung nicht einlesen ließe. */
    static void check(String backup) throws JSONException {
        new Store().restore(backup);
    }

    /** Dasselbe für ein Kind aus einer gemeinsamen Datei. */
    static void checkShared(String kid) throws JSONException {
        new Store().merge(kid);
    }

    private JSONArray sleepsJson() throws JSONException {
        return sleepsJson(sleeps);
    }

    private static JSONArray sleepsJson(List<SleepMath.Sleep> sleeps) throws JSONException {
        JSONArray s = new JSONArray();
        for (SleepMath.Sleep x : sleeps) s.put(new JSONArray().put(x.start).put(x.end).put(x.mood).put(x.id).put(x.mod).put(x.by).put(x.sound));
        return s;
    }

    private JSONArray videosJson() throws JSONException {
        JSONArray v = new JSONArray();
        for (Video x : videos) {
            v.put(new JSONObject().put("title", x.title).put("video", x.video).put("list", x.list).put("ids", x.ids).put("file", x.file).put("link", x.link));
        }
        return v;
    }

    // ---------------------------------------------------------------- Abgleich

    List<Item> items() {
        List<Item> all = new ArrayList<>(sleeps);
        all.addAll(events);
        all.addAll(appointments);
        all.addAll(stock);
        all.addAll(things);
        return all;
    }

    private static final String SECRET = "\u0003";

    /** Der Inhalt eines Eintrags, ohne Kennung und Zeitstempel. */
    private static String content(Item i) {
        return i.secret ? SECRET + open(i) : open(i);
    }

    private static String open(Item i) {
        if (i instanceof SleepMath.Sleep) {
            SleepMath.Sleep s = (SleepMath.Sleep) i;
            return s.start + "|" + s.end + "|" + s.mood + "|" + s.sound;
        }
        if (i instanceof Event) {
            Event e = (Event) i;
            return e.type + "|" + e.at + "|" + e.end + "|" + e.value + "|" + e.text + "|" + e.again + "|" + e.loud + (e.note.isEmpty() ? "" : "|" + e.note);
        }
        if (i instanceof Stock) {
            Stock k = (Stock) i;
            return k.kind + "|" + k.title + "|" + k.amount + "|" + k.at + "|" + k.place + "|" + k.moved + "|" + k.code + "|" + k.used + "|" + k.wasted + "|" + k.level + "|" + k.per + "|" + k.unit + "|" + k.of;
        }
        if (i instanceof Thing) return ((Thing) i).content();
        Appointment a = (Appointment) i;
        return a.title + "|" + a.at + "|" + a.cancelled + "|" + a.stored() + "|" + a.note + "|" + a.remind + "|" + a.loud + "|" + a.repeat + (a.leads.isEmpty() ? "" : "|" + a.leads);
    }

    private String profile() {
        return hasBirthDay ? settings.birthDay + "|" + settings.dueDay + "|" + settings.bed + "|" + settings.wish + "|" + settings.night + "|" + settings.morning + "|" + name + "|" + sex + "|" + shift.text() + "|" + duty.text() + "|" + String.join("|", sitter) : "";
    }

    private void remember() {
        saved.clear();
        savedMods.clear();
        for (Item i : items()) {
            saved.put(i.id, content(i));
            savedMods.put(i.id, i.mod);
        }
        savedCheckups = new java.util.TreeSet<>(checkups);
        savedProfile = profile();
        savedShift = shift.whole();
    }

    private static final String RETURN_ID = "return";

    private Thing back() {
        for (Thing t : things) if (t.kind.equals(Thing.RETURN)) return t;
        return null;
    }

    /** Legt die Rückreise aus dem Plan als Eintrag ab. */
    private void pin() {
        Thing t = back();
        if (!shift.returns()) {
            if (t != null) things.remove(t);
            return;
        }
        if (t == null) {
            things.add(t = new Thing());
            t.kind = Thing.RETURN;
            t.id = RETURN_ID;
            t.by = me;
        }
        t.at = shift.back;
        t.text = shift.text();
    }

    /** Holt sie wieder in den Plan, wenn sie zu ihm gehört. */
    private void pull() {
        Thing t = back();
        shift.readBack(t != null && t.text.equals(shift.text()) ? t.at : SleepMath.NO_DAY);
    }

    /** Nimmt Einträge nur von diesem Handy, ohne Papierkorb und ohne dass sie bei einem späteren Abgleich als gelöscht gelten. */
    void forget(java.util.function.Predicate<Thing> which) {
        for (Thing t : new ArrayList<>(things)) if (which.test(t)) {
            things.remove(t);
            saved.remove(t.id);
            savedMods.remove(t.id);
        }
    }

    /** Vergibt Kennungen und Zeitstempel für alles, was sich seit dem letzten Speichern geändert hat. */
    private void stamp() {
        pin();
        long now = System.currentTimeMillis();
        java.util.Set<String> left = new java.util.HashSet<>(saved.keySet());
        for (Item i : items()) {
            if (i.id.isEmpty()) {
                i.id = Long.toHexString(new java.security.SecureRandom().nextLong());
                i.by = me;
            }
            left.remove(i.id);
            if (!content(i).equals(saved.get(i.id))) {
                // Auch bei falsch gehender Uhr muss die Änderung neuer sein als der alte Stand.
                i.mod = Math.max(now, Math.max(i.mod, gone.getOrDefault(i.id, 0L)) + 1);
                // Für die anderen Handys ist ein Termin, der gerade privat wurde, gelöscht.
                if (!i.secret) gone.remove(i.id);
                else if (saved.containsKey(i.id) && !saved.get(i.id).startsWith(SECRET)) gone.put(i.id, i.mod);
            }
        }
        // Auch das Löschen muss neuer sein als der letzte Stand, selbst wenn das andere Handy vorgeht.
        for (String id : left) if (!saved.get(id).startsWith(SECRET)) gone.put(id, Math.max(now, savedMods.getOrDefault(id, 0L)));
        if (!left.isEmpty()) bin(left);
        // Auch Impfungen stehen hier, mit ihren Kennungen aus Vaccines.
        java.util.Set<String> ticks = new java.util.TreeSet<>(checkups);
        ticks.addAll(savedCheckups);
        for (String c : ticks) if (checkups.contains(c) != savedCheckups.contains(c)) checkupMods.put(c, now);
        if (!profile().equals(savedProfile)) profileMod = Math.max(now, profileMod + 1);
        for (java.util.Iterator<Long> i = gone.values().iterator(); i.hasNext(); ) if (i.next() < now - 180 * SleepMath.DAY) i.remove();
    }

    /** Hebt Gelöschtes auf, so wie es zuletzt gespeichert war. */
    private void bin(java.util.Set<String> left) {
        if (context == null) return;
        try {
            JSONObject more = new JSONObject(prefs.getString("more", "{}"));
            for (String section : new String[] {Trash.SLEEPS, Trash.EVENTS, Trash.DATES, Trash.STOCK, Trash.THINGS}) {
                JSONArray all = section.equals(Trash.SLEEPS) ? new JSONArray(prefs.getString("sleeps", "[]")) : more.optJSONArray(section);
                for (int i = 0; all != null && i < all.length(); i++) {
                    Object o = all.get(i);
                    if (!left.contains(o instanceof JSONArray ? ((JSONArray) o).optString(3) : ((JSONObject) o).optString("id"))) continue;
                    JSONObject x = Trash.entry(section, o);
                    if (x != null) lost.add(x);
                }
            }
        } catch (JSONException e) {
            // Der Papierkorb ist eine Zugabe und darf das Speichern nie verhindern.
        }
    }

    /** Hier oder auf einem anderen Handy gelöscht und noch nicht im Papierkorb. */
    private final List<JSONObject> lost = new ArrayList<>();

    private <T extends Item> void lose(T t) {
        try {
            JSONObject x = t instanceof SleepMath.Sleep ? Trash.entry(Trash.SLEEPS, sleepsJson(Collections.singletonList((SleepMath.Sleep) t)).get(0)) : t instanceof Event ? Trash.entry(Trash.EVENTS, json((Event) t))
                    : t instanceof Appointment ? Trash.entry(Trash.DATES, json((Appointment) t)) : t instanceof Stock ? Trash.entry(Trash.STOCK, json(Collections.singletonList((Stock) t)).get(0))
                    : Trash.entry(Trash.THINGS, Thing.json(Collections.singletonList((Thing) t)).get(0));
            if (x != null) lost.add(x);
        } catch (JSONException e) {
            // Siehe bin.
        }
    }

    /** Ein Eintrag aus dem Papierkorb, null = nicht lesbar. */
    static Item item(JSONObject x) {
        Store s = new Store();
        try {
            JSONArray one = new JSONArray().put(x.get("o"));
            boolean sleep = x.getString("s").equals(Trash.SLEEPS);
            s.read(sleep ? one : new JSONArray(), new JSONArray());
            if (!sleep) s.readMore(new JSONObject().put(x.getString("s"), one));
        } catch (Exception e) {
            return null;
        }
        List<Item> l = s.items();
        return l.size() == 1 ? l.get(0) : null;
    }

    /** Holt einen Eintrag zurück, gespeichert wird danach. Liefert, warum es nicht geht, sonst leer. */
    String revive(JSONObject x) {
        Item i = item(x);
        if (i == null) return T.t("Dieser Eintrag lässt sich nicht mehr lesen.");
        for (Item y : items()) if (y.id.equals(i.id)) return T.t("Dafür gibt es schon wieder einen Eintrag.");
        if (i instanceof SleepMath.Sleep) {
            SleepMath.Sleep n = (SleepMath.Sleep) i;
            long end = n.end == 0 ? Long.MAX_VALUE : n.end;
            for (SleepMath.Sleep y : sleeps) if (y.start < end && n.start < (y.end == 0 ? Long.MAX_VALUE : y.end)) return T.t("Für diese Zeit ist schon ein Schlaf eingetragen.");
            sleeps.add(n);
        } else if (i instanceof Event) events.add((Event) i);
        else if (i instanceof Appointment) appointments.add((Appointment) i);
        else if (i instanceof Stock) stock.add((Stock) i);
        else things.add((Thing) i);
        return "";
    }

    /** Vor dem Öffnen eines fremden Profils: Dessen Angaben zum Kind haben Vorrang. */
    void yieldProfile() {
        profileMod = -1;
        prefs.edit().putLong("profileMod", profileMod).apply();
    }

    /** Der gemeinsame Stand für die geteilte Datei, ohne Musik, Sticker und Einstellungen dieses Handys. */
    String share() {
        return share(null);
    }

    /** areas: nur der Auszug für eine Betreuung, siehe Hand. null = alles. */
    String share(java.util.Set<String> areas) {
        return share(areas, null);
    }

    /** Für die Rückgabe per QR-Code: nur, was seit since eingetragen, geändert oder gelöscht wurde. Den Rest haben die Eltern. */
    String share(java.util.Set<String> areas, long since) {
        return share(areas, null, since);
    }

    /** Ob sich das hier einlesen ließe. Ändert nichts. */
    static boolean fits(String text) {
        try {
            new Store().merge(text);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Nur diese Einträge, für den Abgleich per QR-Code. Zum Einfügen genügt das, fehlende gelten nicht als gelöscht. */
    String part(java.util.Set<String> ids) {
        return share(null, ids);
    }

    /** Der gespeicherte Text. Derselbe wie vorher heißt: seitdem hat niemand etwas geschrieben. */
    static String raw(Context c, int id) {
        return c.getSharedPreferences(Children.file("zwergentakt", id), Context.MODE_PRIVATE).getString("more", "");
    }

    /** Zeit der letzten Änderung je Eintrag, auch von Gelöschtem. */
    java.util.Map<String, Long> mods() {
        java.util.Map<String, Long> m = new java.util.HashMap<>(gone);
        for (Item i : items()) if (!i.secret) m.put(i.id, i.mod);
        return m;
    }

    /** Dasselbe aus einem geteilten Stand, in der Reihenfolge darin. */
    static java.util.Map<String, Long> mods(JSONObject shared) throws JSONException {
        java.util.Map<String, Long> m = new java.util.LinkedHashMap<>();
        for (String k : new String[] {"events", "appointments", "stock", "things"}) {
            JSONArray a = shared.optJSONArray(k);
            for (int i = 0; a != null && i < a.length(); i++) m.put(a.getJSONObject(i).getString("id"), a.getJSONObject(i).getLong("mod"));
        }
        m.putAll(new java.util.TreeMap<>(longs(shared.optJSONObject("gone"))));
        return m;
    }

    /** Fingerabdruck aller Einträge. Gleich heißt: Beide Geräte haben dasselbe. */
    String sum() {
        List<String> l = new ArrayList<>();
        for (Item i : items()) if (!i.secret) l.add(i.id + " " + i.mod);
        Collections.sort(l);
        return Pact.id(String.join("\n", l).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private String share(java.util.Set<String> areas, java.util.Set<String> ids) {
        return share(areas, ids, 0);
    }

    private String share(java.util.Set<String> areas, java.util.Set<String> ids, long since) {
        try {
            JSONArray e = new JSONArray(), p = new JSONArray(), u = new JSONArray();
            long today = java.time.LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), from = Hand.from(today);
            List<Event> eventsOut = sorted(events);
            List<Appointment> datesOut = sorted(appointments);
            List<Stock> stockOut = sorted(stock);
            List<Thing> thingsOut = sorted(things);
            datesOut.removeIf(x -> x.secret);
            thingsOut.removeIf(x -> x.secret);
            JSONArray sleepsOut = sleepsJson();
            if (areas != null) {
                eventsOut.removeIf(x -> !Hand.gives(areas, x, since > 0 ? Math.min(since, from) : from));
                datesOut.removeIf(x -> !Hand.gives(areas, x, today));
                stockOut.clear();
                thingsOut.removeIf(x -> !x.kind.equals(Thing.RETURN) && (since > 0 ? !Hand.gives(areas, x) : !Hand.gives(areas, x, from)));
                List<SleepMath.Sleep> kept = new ArrayList<>(sleeps);
                kept.removeIf(x -> !Hand.gives(areas, x, from));
                sleepsOut = sleepsJson(kept);
            }
            java.util.Map<String, Long> goneOut = new java.util.TreeMap<>(gone);
            if (since > 0) {
                eventsOut.removeIf(x -> x.mod < since);
                thingsOut.removeIf(x -> x.mod < since);
                goneOut.values().removeIf(x -> x < since);
                List<SleepMath.Sleep> kept = new ArrayList<>(sleeps);
                kept.removeIf(x -> x.mod < since || areas != null && !Hand.gives(areas, x, Math.min(since, from)));
                sleepsOut = sleepsJson(kept);
            }
            if (ids != null) {
                eventsOut.removeIf(x -> !ids.contains(x.id));
                datesOut.removeIf(x -> !ids.contains(x.id));
                stockOut.removeIf(x -> !ids.contains(x.id));
                thingsOut.removeIf(x -> !ids.contains(x.id));
                goneOut.keySet().retainAll(ids);
            }
            for (Event x : eventsOut) e.put(json(x));
            for (Appointment x : datesOut) p.put(json(x));
            java.util.Set<String> ticks = new java.util.TreeSet<>(checkups);
            ticks.addAll(checkupMods.keySet());
            if (areas != null) ticks.clear();
            for (String c : ticks) u.put(new JSONArray().put(c).put(checkups.contains(c)).put((long) checkupMods.getOrDefault(c, 0L)));
            JSONObject o = new JSONObject().put("app", APP + FAMILY).put("version", SHARED)
                    .put("sleeps", sleepsOut).put("events", e).put("appointments", p).put("checkups", u).put("stock", json(stockOut)).put("things", Thing.json(thingsOut)).put("gone", json(goneOut));
            if (hasBirthDay) {
                o.put("profile", profileJson(new JSONObject()).put("name", name).put("birthDay", settings.birthDay).put("dueDay", settings.dueDay)
                        .put("bed", settings.bed).put("morning", settings.morning).put("mod", Math.max(0, profileMod)));
            }
            return o.toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Alle Kennungen, auch die von Gelöschtem. Damit findet Baton zu einer kurzen die ganze. */
    java.util.Set<String> marks() {
        java.util.Set<String> l = new java.util.HashSet<>(gone.keySet());
        for (Item i : items()) l.add(i.id);
        return l;
    }

    /** Ob dieser Eintrag hier gelöscht wurde. */
    boolean gone(String id) {
        return gone.containsKey(id);
    }

    /** Was eine Betreuung zurückschickt: nur, was sie auch ändern darf. Die Angaben zum Kind bleiben bei den Eltern. */
    static String returned(String text, java.util.Set<String> areas) throws JSONException {
        JSONObject o = new JSONObject(text);
        o.remove("profile");
        JSONArray all = o.optJSONArray("things"), things = new JSONArray();
        for (int i = 0; all != null && i < all.length(); i++) if (Hand.takes(areas, all.getJSONObject(i).optString("kind"))) things.put(all.get(i));
        return o.put("appointments", new JSONArray()).put("checkups", new JSONArray()).put("stock", new JSONArray()).put("things", things).toString();
    }

    /** Ein geteilter Stand für sich, nur zum Ansehen. */
    static Store of(String shared) throws JSONException {
        Store s = new Store();
        if (!shared.isEmpty()) s.merge(shared);
        return s;
    }

    /** Nichts von diesem Stand geht mehr gegen den anderen verloren: was hier neuer ist oder dort fehlt. */
    String beyond(Store base) {
        java.util.Map<String, Long> theirs = base.mods();
        java.util.Map<String, Item> have = new java.util.HashMap<>();
        for (Item i : base.items()) have.put(i.id, i);
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Item i : items()) if (!i.secret && i.mod >= theirs.getOrDefault(i.id, -1L) && (!have.containsKey(i.id) || !content(have.get(i.id)).equals(content(i)))) ids.add(i.id);
        for (java.util.Map.Entry<String, Long> g : gone.entrySet()) if (have.containsKey(g.getKey()) && g.getValue() >= have.get(g.getKey()).mod) ids.add(g.getKey());
        return part(ids);
    }

    /** So weit vor darf die Uhr eines anderen Handys gehen, bevor seine Einträge nicht mehr zählen. */
    private static final long FAR = SleepMath.DAY;

    /**
     * Was eine Person mit dieser Rolle an diesem Stand ändern darf, alles andere fällt weg. Das prüft jedes Handy beim Lesen selbst und verlässt sich nicht auf die App der anderen.
     * who = ihr Name, all = null oder ein Feld, in das die Zahl der abgelehnten Änderungen kommt. Leer = nichts übrig.
     */
    String admit(String text, int role, Rights rights, String who, long now, int[] all) throws JSONException {
        Store in = of(text), rule = new Store();
        rule.role = role;
        rule.rights = rights;
        rule.me = who;
        // Zu welchem Hobby ein Termin gehört, steht hier.
        rule.things.addAll(things);
        java.util.Map<String, Item> mine = new java.util.HashMap<>();
        for (Item i : items()) mine.put(i.id, i);
        java.util.Set<String> ok = new java.util.HashSet<>();
        int no = 0;
        for (Item i : in.items()) {
            Item was = mine.get(i.id);
            if (i.id.isEmpty() || was != null && content(was).equals(content(i))) continue;
            // Gelöschtes kommt nur mit einer neueren Änderung zurück, das prüft merge.
            if (i.mod > now + FAR || was != null && (was.secret || was.getClass() != i.getClass() || was instanceof Thing && !((Thing) was).kind.equals(((Thing) i).kind)) || !rule.may(was, i)) {
                no++;
                continue;
            }
            if (was == null && role != Role.PARENT) i.by = who;
            ok.add(i.id);
        }
        for (java.util.Map.Entry<String, Long> g : in.gone.entrySet()) {
            Item was = mine.get(g.getKey());
            if (was == null || was.secret || g.getValue() < was.mod) continue;
            if (g.getValue() > now + FAR || !rule.may(was, null)) no++;
            else ok.add(g.getKey());
        }
        for (String key : new java.util.ArrayList<>(in.checkupMods.keySet())) {
            long mod = in.checkupMods.get(key);
            boolean news = mod > checkupMods.getOrDefault(key, 0L) && in.checkups.contains(key) != checkups.contains(key);
            if (news && mod <= now + FAR && rule.ticks(key)) continue;
            if (news) no++;
            in.checkupMods.remove(key);
            in.checkups.remove(key);
        }
        in.checkups.retainAll(in.checkupMods.keySet());
        if (role != Role.PARENT || in.profileMod <= profileMod || in.profileMod > now + FAR) in.hasBirthDay = false;
        if (all != null) all[0] += no;
        return ok.isEmpty() && in.checkupMods.isEmpty() && !in.hasBirthDay ? "" : in.part(ok);
    }

    /** Zu welchem Fach jeder Eintrag gehört, siehe Guard. Leer = darf jeder in der Familie lesen. */
    java.util.Map<String, String> shelves() {
        java.util.Map<String, String> m = new java.util.HashMap<>();
        for (Item i : items()) m.put(i.id, i instanceof Thing ? Guard.shelf((Thing) i) : i instanceof Event ? Guard.shelf(Rights.area((Event) i)) : i instanceof Appointment ? Guard.shelf(Rights.areas((Appointment) i, things)) : Guard.shelf(i instanceof Stock ? Rights.STOCK : Rights.SLEEP));
        return m;
    }

    /** Nimmt vom Handy, was die Rolle nicht sehen darf. Es gilt danach nicht als gelöscht, und mit mehr Rechten kommt es aus der Datei zurück. */
    boolean shed(int role, Rights rights) {
        java.util.Map<String, String> at = shelves();
        java.util.Set<String> out = new java.util.HashSet<>();
        for (Item i : items()) if (!i.secret && !Guard.sees(at.get(i.id), role, rights)) out.add(i.id);
        if (out.isEmpty()) return false;
        sleeps.removeIf(x -> out.contains(x.id));
        events.removeIf(x -> out.contains(x.id));
        appointments.removeIf(x -> out.contains(x.id));
        stock.removeIf(x -> out.contains(x.id));
        things.removeIf(x -> out.contains(x.id));
        saved.keySet().removeAll(out);
        savedMods.keySet().removeAll(out);
        return true;
    }

    /** So weit darf eine Änderungszeit in der Zukunft liegen. Sonst gewänne ein fremder Eintrag für immer. */
    static final long AHEAD = 10 * 60_000;

    /**
     * Was von der Betreuung zurückkommt, darf nur treffen, was sie ändern darf: Kennungen von Einträgen aus anderen Bereichen fallen weg, auch beim Löschen,
     * und Zeiten aus der Zukunft werden auf jetzt gesetzt.
     */
    String guarded(String text, java.util.Set<String> areas, long now) throws JSONException {
        java.util.Set<String> shut = new java.util.HashSet<>();
        for (Item i : items()) {
            boolean free = i instanceof Thing ? Hand.takes(areas, ((Thing) i).kind) : i instanceof Event ? Hand.gives(areas, (Event) i, 0) : i instanceof SleepMath.Sleep && Hand.gives(areas, (SleepMath.Sleep) i, 0);
            if (!free || i.secret) shut.add(i.id);
        }
        JSONObject o = new JSONObject(text), gone = o.optJSONObject("gone"), left = new JSONObject();
        JSONArray sleeps = o.getJSONArray("sleeps"), s = new JSONArray();
        for (int i = 0; i < sleeps.length(); i++) if (!shut.contains(sleeps.getJSONArray(i).getString(3)) && areas.contains(Hand.DIARY)) s.put(sleeps.getJSONArray(i).put(4, near(sleeps.getJSONArray(i).getLong(4), now)));
        o.put("sleeps", s);
        for (String part : new String[] {"events", "things"}) {
            JSONArray all = o.getJSONArray(part), out = new JSONArray();
            for (int i = 0; i < all.length(); i++) {
                JSONObject x = all.getJSONObject(i);
                if (shut.contains(x.getString("id")) || part.equals("events") && !areas.contains(Hand.sick(x.getInt("type")) ? Hand.DATES : Hand.DIARY) || part.equals("things") && !Hand.takes(areas, x.getString("kind"))) continue;
                out.put(x.put("mod", near(x.getLong("mod"), now)));
            }
            o.put(part, out);
        }
        for (java.util.Iterator<String> i = gone == null ? java.util.Collections.emptyIterator() : gone.keys(); i.hasNext(); ) {
            String id = i.next();
            if (!shut.contains(id)) left.put(id, near(gone.getLong(id), now));
        }
        return o.put("gone", left).toString();
    }

    static long near(long mod, long now) {
        return mod > now + AHEAD ? now : mod;
    }

    private static <T extends Item> List<T> sorted(List<T> list) {
        List<T> l = new ArrayList<>(list);
        Collections.sort(l, (a, b) -> a.id.compareTo(b.id));
        return l;
    }

    /** Führt den Stand eines anderen Handys mit diesem zusammen. Liefert, ob sich hier etwas geändert hat; bei einem Fehler bleibt alles. */
    boolean merge(String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        if (!ours(o, FAMILY)) throw new JSONException("Fremde Datei");
        if (o.getInt("version") > SHARED) throw new JSONException("Neuere Version");
        // Eine zweite Ablage liest und prüft die Daten, bevor hier etwas geändert wird.
        Store other = new Store();
        JSONObject more = new JSONObject().put("events", o.getJSONArray("events")).put("appointments", o.getJSONArray("appointments"))
                .put("stock", o.optJSONArray("stock")).put("things", o.optJSONArray("things")).put("gone", o.optJSONObject("gone"));
        other.read(o.getJSONArray("sleeps"), new JSONArray());
        other.readMore(more);
        java.util.Map<String, Object[]> u = new java.util.TreeMap<>();
        JSONArray c = o.getJSONArray("checkups");
        for (int i = 0; i < c.length(); i++) u.put(c.getJSONArray(i).getString(0), new Object[] {c.getJSONArray(i).getBoolean(1), c.getJSONArray(i).getLong(2)});
        JSONObject p = o.optJSONObject("profile");
        if (p != null) {
            other.name = p.optString("name");
            other.settings.birthDay = p.getLong("birthDay");
            other.settings.dueDay = p.optLong("dueDay", SleepMath.NO_DAY);
            other.settings.bed = p.getInt("bed");
            other.settings.morning = p.getInt("morning");
            other.hasBirthDay = true;
            other.readProfile(p);
            if (other.settings.bed < 960 || other.settings.bed > 1439 || other.settings.morning < 180 || other.settings.morning > 720
                    || SleepMath.checkDue(other.settings.birthDay, other.settings.dueDay) != null) throw new JSONException("Zeiten");
        }

        stamp();
        String before = share();
        for (java.util.Map.Entry<String, Long> g : other.gone.entrySet()) {
            gone.put(g.getKey(), Math.max(g.getValue(), gone.getOrDefault(g.getKey(), 0L)));
        }
        java.util.Map<String, String> known = new java.util.HashMap<>();
        for (Item i : items()) known.put(i.id, content(i));
        join(sleeps, other.sleeps);
        join(events, other.events);
        join(appointments, other.appointments);
        join(stock, other.stock);
        join(things, other.things);
        joinOverlaps();
        // Beim ersten Abgleich kommen Monate auf einmal, deshalb nur, was gerade erst war.
        long recent = System.currentTimeMillis() - 2 * SleepMath.DAY;
        for (SleepMath.Sleep x : sleeps) if (Math.max(x.start, x.end) > recent && !content(x).equals(known.get(x.id))) unseen.add(x.id);
        for (Event x : events) if (!Done.is(x) && x.at > recent && !content(x).equals(known.get(x.id))) unseen.add(x.id);
        for (java.util.Map.Entry<String, Object[]> e : u.entrySet()) {
            long theirs = (Long) e.getValue()[1], ours = checkupMods.getOrDefault(e.getKey(), 0L);
            boolean done = (Boolean) e.getValue()[0];
            if (theirs > ours || theirs == ours && done) {
                if (done) checkups.add(e.getKey());
                else checkups.remove(e.getKey());
                if (theirs > 0) checkupMods.put(e.getKey(), theirs);
            }
        }
        if (p != null) {
            long theirs = p.getLong("mod");
            if (!hasBirthDay || theirs > profileMod || theirs == profileMod && other.profile().compareTo(profile()) > 0) {
                name = other.name;
                settings.birthDay = other.settings.birthDay;
                settings.dueDay = other.settings.dueDay;
                settings.bed = other.settings.bed;
                settings.morning = other.settings.morning;
                hasBirthDay = true;
                readProfile(p);
                profileMod = theirs;
            }
        }
        pull();
        remember();
        boolean changed = !share().equals(before);
        // Eine leere Ablage prüft nur.
        if (changed && prefs != null) write();
        return changed;
    }

    /** Rechte einer Rolle, die eine App vor 6.0 gespeichert hat: Budgetplaner, Geschenke, Termine und Reisen bleiben, wie sie waren. */
    private static void keep(Thing was, Thing now) {
        String all = Rights.keep(was.text, now.text);
        if (all.equals(now.text)) return;
        now.text = all;
        // Damit auch die anderen Handys den vollständigen Stand nehmen.
        now.mod++;
    }

    /** Neuerer Stand je Eintrag gewinnt. Vorhandene Objekte bleiben erhalten. */
    private <T extends Item> void join(List<T> ours, List<T> theirs) {
        java.util.Map<String, Integer> at = new java.util.HashMap<>();
        for (int i = 0; i < ours.size(); i++) at.put(ours.get(i).id, i);
        for (T t : theirs) {
            Integer i = at.get(t.id);
            if (i == null) ours.add(t);
            else {
                T o = ours.get(i);
                if (o.secret) {
                    // Hier ist er privat. Wer ihn noch hat oder inzwischen geändert hat, soll ihn weglegen.
                    if (!t.secret) gone.merge(t.id, t.mod, Math::max);
                } else if (t.mod > o.mod || t.mod == o.mod && content(t).compareTo(content(o)) > 0) {
                    ours.set(i, t);
                    if (t instanceof Thing && ((Thing) t).kind.equals(Thing.RIGHTS)) keep((Thing) o, (Thing) t);
                }
            }
        }
        for (java.util.Iterator<T> i = ours.iterator(); i.hasNext(); ) {
            T t = i.next();
            Long g = gone.get(t.id);
            if (g == null || t.secret) continue;
            if (g >= t.mod) {
                // Was nur aus einer älteren Datei kam, war hier schon weg.
                if (at.containsKey(t.id) && context != null) lose(t);
                i.remove();
            }
            else gone.remove(t.id);
        }
    }

    /** Ob dieser Eintrag hier gelöscht wurde, etwa um sein Foto aufzuräumen. */
    java.util.Set<String> removed() {
        java.util.Set<String> out = new java.util.HashSet<>(gone.keySet());
        for (Item i : items()) out.remove(i.id);
        return out;
    }

    /** Haben beide denselben Schlaf eingetragen, wird daraus einer. */
    private void joinOverlaps() {
        sortSleeps();
        for (int i = 0; i + 1 < sleeps.size(); ) {
            SleepMath.Sleep a = sleeps.get(i), b = sleeps.get(i + 1);
            if (a.end != 0 && b.start >= a.end) {
                i++;
                continue;
            }
            a.end = a.end == 0 ? b.end : b.end == 0 ? a.end : Math.max(a.end, b.end);
            if (a.mood == 0) a.mood = b.mood;
            a.mod = Math.max(a.mod, b.mod) + 1;
            gone.put(b.id, a.mod);
            sleeps.remove(i + 1);
        }
    }

    private void sortSleeps() {
        Collections.sort(sleeps, (a, b) -> a.start != b.start ? Long.compare(a.start, b.start) : a.id.compareTo(b.id));
    }

    /** Nur Timer und Wiederholung, damit der Player keine neueren Einträge überschreibt. */
    void savePlayback() {
        device.edit().putInt("timer", timerMinutes).putBoolean("loop", loop).apply();
        revision++;
    }

    void save() {
        if (role != Role.PARENT) limit();
        write();
    }

    /** Nimmt zurück, was diese Rolle nicht ändern darf. An einer Stelle geprüft, damit es auch für Widget, Uhr und Sticker gilt. */
    private void limit() {
        team = -1;
        Store old = new Store();
        try {
            old.read(new JSONArray(prefs.getString("sleeps", "[]")), new JSONArray());
            old.readMore(new JSONObject(prefs.getString("more", "{}")));
            // Was im Team einer Organisation gilt, steht bei der eigenen Person. Der gespeicherte Stand zählt, nicht der gerade geänderte.
            if (Homes.org(context, id)) team = Place.rights(Person.mine(old.things, Sync.self(context)));
            boolean hit = limit(sleeps, old.sleeps) | limit(events, old.events) | limit(appointments, old.appointments) | limit(stock, old.stock) | limit(things, old.things);
            java.util.Set<String> changed = new java.util.HashSet<>(checkups);
            changed.addAll(savedCheckups);
            for (String key : changed) {
                if (checkups.contains(key) == savedCheckups.contains(key) || ticks(key)) continue;
                if (!checkups.remove(key)) checkups.add(key);
                hit = true;
            }
            if (!profile().equals(savedProfile) || !shift.whole().equals(savedShift)) {
                name = prefs.getString("name", "");
                hasBirthDay = prefs.contains("birthDay");
                settings.birthDay = prefs.getLong("birthDay", 0);
                settings.dueDay = prefs.getLong("dueDay", SleepMath.NO_DAY);
                settings.bed = prefs.getInt("bed", settings.bed);
                settings.night = prefs.getInt("night", 0);
                settings.wish = prefs.getBoolean("wish", prefs.contains("bed"));
                settings.morning = prefs.getInt("morning", settings.morning);
                sex = prefs.getInt("sex", 0);
                shift.read(prefs.getString("shift", ""));
                shift.readBack(prefs.getLong("shiftBack", SleepMath.NO_DAY));
                duty.read(prefs.getString("duty", ""));
                readSitter(new JSONArray(prefs.getString("sitter", "[]")));
                hit = true;
            }
            denied |= hit;
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    private <T extends Item> boolean limit(List<T> now, List<T> old) {
        java.util.Map<String, T> before = new java.util.LinkedHashMap<>();
        for (T x : old) before.put(x.id, x);
        boolean hit = false;
        for (java.util.ListIterator<T> i = now.listIterator(); i.hasNext(); ) {
            T x = i.next(), was = x.id.isEmpty() ? null : before.remove(x.id);
            if (was != null && content(was).equals(content(x)) || may(was, x)) continue;
            if (was == null) i.remove();
            else i.set(was);
            hit = true;
        }
        for (T gone : before.values()) {
            if (may(gone, null)) continue;
            now.add(gone);
            hit = true;
        }
        return hit;
    }

    private boolean may(Item before, Item after) {
        Item x = after == null ? before : after;
        if (x instanceof Thing && team >= 0 && ((Thing) x).kind.equals(Thing.PERSON) && Place.renames((Thing) before, (Thing) after, Sync.self(context))) return true;
        if (x instanceof Thing && team >= 0 && role == Role.CARER && Place.staff(((Thing) x).kind)) return Place.may(team, (Thing) before, (Thing) after);
        if (x instanceof Thing) return Role.may(role, rights, me, (Thing) before, (Thing) after);
        // Wer To-dos oder Aufgaben abhaken darf, schreibt sie damit auch ins Tagebuch.
        if (x instanceof Event && Done.is((Event) x)) return Role.level(role, rights, Rights.area((Event) x)) >= Rights.TICK;
        if (x instanceof Event) return edits(Rights.area((Event) x));
        if (x instanceof Appointment) return (before == null || all((Appointment) before)) && (after == null || all((Appointment) after));
        return edits(x instanceof Stock ? Rights.STOCK : Rights.SLEEP);
    }

    /** Ob dieses Handy den Termin ändern darf. */
    boolean edits(Appointment a) {
        return all(a);
    }

    private boolean all(Appointment a) {
        for (int area : Rights.areas(a, things)) if (!edits(area)) return false;
        return true;
    }

    /** Abgehaktes aus U-Untersuchungen und Impfkalender. Wer den Impfausweis führt, hakt damit auch Impfungen ab. */
    private boolean ticks(String key) {
        return Visit.checkup(key) >= 0 ? edits(Rights.CHECKUPS) : edits(Rights.VACCINES) || edits(Rights.PASS);
    }

    private boolean edits(int area) {
        return Role.level(role, rights, area) == Rights.EDIT;
    }

    /** Ob dieses Handy neue Einträge dieser Art anlegen darf. */
    boolean can(String kind) {
        return Role.level(role, rights, kind) == Rights.EDIT;
    }

    /** Dasselbe für eine Kategorie aus Rights. */
    boolean can(int area) {
        return edits(area);
    }

    /** Ob sich über einen Menüpunkt etwas eintragen lässt. */
    boolean enters(String name) {
        Rights r = Role.allowed(role, rights);
        return r == null || r.enters(name);
    }

    /** Ob dieses Handy eine Kategorie aus Rights zeigt. Feste Rollen ohne Anpassung blenden hier nur Budgetplaner und Geschenkliste aus. */
    boolean sees(int area) {
        if (Rights.secret(area)) return Role.level(role, rights, area) > Rights.HIDE;
        return rights == null || rights.levels[area] > Rights.HIDE;
    }

    /** Einträge, von denen dieses Handy auch in Sicherung und Papierkorb nichts verrät. */
    boolean hides(String kind) {
        return !kind.isEmpty() && Rights.secret(Rights.area(kind)) && !sees(Rights.area(kind));
    }

    /** Dasselbe als Liste, für den Moment, in dem die Rolle endet. */
    java.util.Set<String> hidden() {
        java.util.Set<String> l = new java.util.HashSet<>();
        for (String k : new String[] {Thing.BUDGET, Thing.COST, Thing.FIXED, Thing.GIFT}) if (hides(k)) l.add(k);
        return l;
    }

    boolean opens(int tab) {
        return tab == MainActivity.BUDGET ? sees(Rights.BUDGET) : tab == MainActivity.GIFTS ? sees(Rights.GIFTS) : rights == null || rights.opens(tab);
    }

    boolean shows(String name) {
        return name.equals(BudgetPage.NAME) ? sees(Rights.BUDGET) : name.equals(GiftPage.NAME) ? sees(Rights.GIFTS) : rights == null || rights.shows(name);
    }

    /** Was von Tagebuch, Schlaf, Vorrat und Terminen auf diesem Handy zu sehen ist. */
    List<Event> seenEvents() {
        List<Event> all = Done.shown(Edition.visible(events));
        if (rights == null) return all;
        List<Event> l = new ArrayList<>(all);
        l.removeIf(e -> !sees(Rights.area(e)));
        return l;
    }

    List<SleepMath.Sleep> seenSleeps() {
        return sees(Rights.SLEEP) ? sleeps : new ArrayList<>();
    }

    List<Stock> seenStock() {
        return sees(Rights.STOCK) ? stock : new ArrayList<>();
    }

    List<Appointment> seenAppointments() {
        if (rights == null) return appointments;
        List<Appointment> l = new ArrayList<>(appointments);
        l.removeIf(a -> {
            for (int area : Rights.areas(a, things)) if (sees(area)) return false;
            return true;
        });
        return l;
    }

    /** Speichert ohne Prüfung der Rolle, für alles, was aus der gemeinsamen Datei kommt. */
    void write() {
        stamp();
        remember();
        sortSleeps();
        Collections.sort(events, (a, b) -> Long.compare(a.at, b.at));
        Collections.sort(appointments, (a, b) -> Long.compare(a.at, b.at));
        Collections.sort(stock, (a, b) -> Long.compare(a.at, b.at));
        findSick();
        String s, v, m, t;
        try {
            s = sleepsJson().toString();
            v = videosJson().toString();
            m = moreJson().toString();
            t = tagsJson().toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        // Beim ersten Kind ist das dieselbe Datei; der gleiche Schlüssel kommt nie doppelt vor.
        if (!Homes.is(id)) device.edit().putInt("timer", timerMinutes).putInt("volume", volume).putBoolean("loop", loop).putBoolean("youTubeApp", youTubeApp).putBoolean("tubeMusic", tubeMusic).putBoolean("soundAgain", soundAgain).putString("home", String.join("\n", home)).putString("nightFields", String.join("\n", night)).putBoolean("simple", simple).putBoolean("autoMenu", autoMenu).putString("diary", String.join("\n", diary)).putString("shown", String.join("\n", shown)).putString("hidden", String.join("\n", hidden)).putBoolean("allAges", allAges).putString("track", String.join("\n", track)).putBoolean("trackKita", true).putString("need", String.join("\n", need)).putBoolean("sleepNote", sleepNote).putBoolean("watch", watch).putBoolean("phases", phases).putBoolean("deepNote", deepNote).putBoolean("asks", asks).putBoolean("doneLog", doneLog).putLong("asksOff", asksOff).putBoolean("moodAsks", moodAsks).putLong("moodOff", moodOff).putString("favorites", String.join("\n", favorites)).putInt("lastSound", lastSound)
                .putString("videos", v).putString("tags", t).putString("me", me).apply();
        SharedPreferences.Editor e = prefs.edit()
                .putString("name", name).putInt("bed", settings.bed).putBoolean("wish", settings.wish).putInt("night", settings.night).putInt("morning", settings.morning)
                .putInt("remind", remind).putInt("sleepMode", sleepMode).putInt("wakeHint", wakeHint).putBoolean("weekly", weekly).putStringSet("unseen", new java.util.HashSet<>(unseen)).putString("sleeps", s).putString("more", m)
                .putLong("nurseStart", nurseStart).putLong("nurseSince", nurseSince).putLong("nurseLeft", nurseLeft)
                .putLong("nurseRight", nurseRight).putBoolean("nurseIsRight", nurseIsRight)
                .putInt("sex", sex).putString("shift", shift.text()).putLong("shiftBack", shift.back).putString("duty", duty.text()).putString("sitter", sitterJson().toString())
                .putLong("profileMod", profileMod);
        if (hasBirthDay) e.putLong("birthDay", settings.birthDay);
        e.putLong("dueDay", settings.dueDay);
        e.apply();
        // Was die Rolle verbirgt, liegt auch nicht im Papierkorb.
        lost.removeIf(x -> x.optJSONObject("o") != null && hides(x.optJSONObject("o").optString("kind")));
        Trash.add(context, id, lost);
        lost.clear();
        if (Homes.is(id)) Homes.saved(context, this);
        seen = ++revision;
    }

    SleepMath.Sleep last() {
        return sleeps.isEmpty() ? null : sleeps.get(sleeps.size() - 1);
    }

    /** Schaltet das Eintragen ohne Angaben um. Die Knöpfe auf „Heute“ folgen den bisherigen Sternen. */
    void simple(boolean on) {
        if (on && !simple) {
            if ((home.contains("Windel nass") || home.contains("Windel voll")) && !home.contains("Windel")) home.add("Windel");
            if (!home.contains("Essen")) home.add("Essen");
        }
        simple = on;
    }

    /** Alter in Monaten, -1 ohne Geburtstag. */
    double months() {
        return hasBirthDay ? SleepMath.age(settings, System.currentTimeMillis(), ZoneId.systemDefault()) : -1;
    }

    /** Was gerade auf „Heute“ steht. */
    List<String> today() {
        return autoMenu && hasBirthDay ? Track.fill(Menus.today(Menus.stage(months())), Menus.TODAY, track, months()) : home;
    }

    /** Welche Knöpfe gerade im Tagebuch stehen. */
    List<String> diary() {
        return autoMenu && hasBirthDay ? Track.fill(Menus.diary(Menus.stage(months())), Menus.DIARY, track, months()) : diary;
    }

    /** Ab jetzt gilt die eigene Auswahl. Sie beginnt mit dem, was gerade zu sehen ist. */
    void ownMenu() {
        if (autoMenu && hasBirthDay) {
            List<String> t = today(), d = diary();
            home.clear();
            home.addAll(t);
            diary.clear();
            diary.addAll(d);
        }
        autoMenu = false;
    }

    /** Ob ein Bereich aus Track festgehalten wird. */
    boolean tracks(String area) {
        // Ein Kinderhandy erinnert nicht an Schlaf und zeigt kein Tagebuch.
        if (role == Role.CHILD) return area.equals(Track.SCHOOL);
        if (area.equals(Track.SLEEP) && !sees(Rights.SLEEP)) return false;
        return Track.on(area, track, months()) && (!area.equals(Track.SLEEP) || Track.sleeps(sleepMode, months(), sleeps.isEmpty() ? 0 : last().start, System.currentTimeMillis()));
    }

    /** Ergänzt nach einer neuen Auswahl die passenden Knöpfe, falls die Menüs selbst eingerichtet sind. */
    void fill() {
        if (autoMenu && hasBirthDay) return;
        List<String> t = Track.fill(home, Menus.TODAY, track, months()), d = Track.fill(diary, Menus.DIARY, track, months());
        if (t != home) {
            home.clear();
            home.addAll(t);
        }
        if (d != diary) {
            diary.clear();
            diary.addAll(d);
        }
    }

    /** Nimmt einen Punkt in eine Auswahl auf, auch wenn er nicht zum Alter passt. */
    void show(List<String> own, String name) {
        own.remove(name);
        own.add(name);
        if (hasBirthDay && !Menus.fits(name, months(), shown)) shown.add(name);
    }

    boolean asleep() {
        return last() != null && last().end == 0;
    }

    /** Vorhersage für einen kommenden Tag. */
    SleepMath.Forecast forecast(java.time.LocalDate day) {
        int moved = shift.offset(day.toEpochDay());
        return SleepMath.day(SleepMath.counted(sleeps), moved == 0 ? settings : settings.shifted(moved), day, System.currentTimeMillis(), ZoneId.systemDefault());
    }

    SleepMath.Forecast forecast() {
        int moved = shift.offset(java.time.LocalDate.now().toEpochDay());
        return SleepMath.forecast(SleepMath.counted(sleeps), moved == 0 ? settings : settings.shifted(moved), System.currentTimeMillis(), ZoneId.systemDefault());
    }

    /** null, wenn der Eintrag gültig ist, sonst der Grund. old wird beim Vergleich ausgelassen. */
    String check(SleepMath.Sleep old, long start, long end) {
        long now = System.currentTimeMillis();
        if (start > now || end > now) return T.t("Die Zeit liegt in der Zukunft.");
        if (end != 0 && end <= start) return T.t("Das Ende muss nach dem Beginn liegen.");
        if (SleepMath.tooShort(start, end)) return T.t("Schlaf unter 5 Minuten zählt nicht und wird nicht gespeichert.");
        if ((end == 0 ? now : end) - start > SleepMath.DAY) return T.t("Der Schlaf ist länger als 24 Stunden.");
        for (SleepMath.Sleep s : sleeps) {
            if (s == old) continue;
            long e = s.end == 0 ? Long.MAX_VALUE : s.end;
            if (start < e && (end == 0 ? Long.MAX_VALUE : end) > s.start) {
                return T.t("Überschneidet sich mit einem anderen Eintrag.");
            }
        }
        return null;
    }
}
